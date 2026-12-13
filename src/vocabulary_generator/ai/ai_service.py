"""LLM provider interface + JSON-safe, cached generation."""
from __future__ import annotations

import hashlib
import json
import logging
import random
import re
import time
from abc import ABC, abstractmethod

import httpx

from ..cache import FileCache

# Transient server/rate-limit statuses worth retrying with backoff.
RETRYABLE_STATUS = {408, 409, 429, 500, 502, 503, 504}


def _post_with_retry(
    client: httpx.Client,
    url: str,
    *,
    attempts: int = 4,
    base_delay: float = 0.8,
    max_delay: float = 4.0,
    **kwargs,
) -> httpx.Response:
    """POST, retrying transient network errors and 5xx/429 responses."""
    for attempt in range(1, attempts + 1):
        try:
            r = client.post(url, **kwargs)
        except httpx.TransportError as e:
            if attempt == attempts:
                raise
            delay = min(base_delay * 2 ** (attempt - 1), max_delay)
            log.warning("%s (retry %d/%d in %.1fs)", e, attempt, attempts - 1, delay)
            time.sleep(delay)
            continue

        if r.status_code in RETRYABLE_STATUS and attempt < attempts:
            retry_after = r.headers.get("Retry-After", "")
            try:
                delay = float(retry_after)
            except ValueError:
                delay = base_delay * 2 ** (attempt - 1)
            # Never let the server's Retry-After stall the UI for long; a short
            # jittered retry is enough for the transient 503 spikes Gemini sends.
            delay = min(delay, max_delay) * (0.75 + random.random() * 0.5)
            log.warning(
                "LLM returned HTTP %d (retry %d/%d in %.1fs)",
                r.status_code, attempt, attempts - 1, delay,
            )
            time.sleep(delay)
            continue

        r.raise_for_status()
        return r
    raise AssertionError("unreachable")

log = logging.getLogger(__name__)

SYSTEM_PROMPT = (
    "You are an assistant for English learners (levels A2-B2). Reply with a single JSON "
    "object only: no markdown, no commentary. Use natural, correct English and simple "
    "vocabulary. Never write or imitate dictionary definitions and never attribute text "
    "to any dictionary."
)


class AIError(Exception):
    pass


class LLMProvider(ABC):
    @abstractmethod
    def complete(self, system: str, user: str) -> str: ...


class OpenAICompatibleProvider(LLMProvider):
    """Works with OpenAI, Groq, OpenRouter, Ollama, LM Studio (any /chat/completions API)."""

    def __init__(self, base_url: str, api_key: str, model: str, client: httpx.Client):
        self.base_url, self.api_key, self.model, self.client = base_url, api_key, model, client

    def complete(self, system: str, user: str) -> str:
        try:
            r = _post_with_retry(
                self.client,
                f"{self.base_url}/chat/completions",
                headers={"Authorization": f"Bearer {self.api_key}"},
                json={
                    "model": self.model,
                    "temperature": 0.7,
                    "messages": [
                        {"role": "system", "content": system},
                        {"role": "user", "content": user},
                    ],
                },
                timeout=60,
            )
            r.raise_for_status()
            return r.json()["choices"][0]["message"]["content"]
        except (httpx.HTTPError, KeyError, IndexError, ValueError) as e:
            raise AIError(f"LLM request failed: {e}") from e


class GeminiInteractionsProvider(LLMProvider):
    """Google Gemini via the Interactions API (POST /v1beta/interactions).

    Authenticate with `x-goog-api-key` (not a Bearer token) and read the text from
    the `model_output` step. The Interactions API is the endpoint Google now
    recommends for new keys; older OpenAI-compatible model IDs return 404.
    """

    def __init__(self, api_key: str, model: str, client: httpx.Client, base_url: str = ""):
        self.api_key, self.model, self.client = api_key, model, client
        base_url = base_url or "https://generativelanguage.googleapis.com/v1beta"
        # Accept either .../v1beta or .../v1beta/openai and normalise to .../v1beta.
        self.base_url = base_url.removesuffix("/openai").rstrip("/")

    def complete(self, system: str, user: str) -> str:
        try:
            r = _post_with_retry(
                self.client,
                f"{self.base_url}/interactions",
                headers={"x-goog-api-key": self.api_key},
                json={"model": self.model, "input": f"{system}\n\n{user}"},
                timeout=90,
            )
            r.raise_for_status()
            data = r.json()
        except (httpx.HTTPError, ValueError) as e:
            raise AIError(f"Gemini request failed: {e}") from e

        for step in reversed(data.get("steps", [])):
            if step.get("type") == "model_output":
                text = "".join(
                    block.get("text", "")
                    for block in step.get("content", [])
                    if block.get("type") == "text"
                ).strip()
                if text:
                    return text
        raise AIError("Gemini returned no text output")


def build_provider(
    provider: str, base_url: str, api_key: str, model: str, client: httpx.Client
) -> LLMProvider:
    """Pick the right backend. `auto` detects Gemini from the URL/model name."""
    provider = (provider or "auto").strip().lower()
    # An explicit /openai base URL means the user configured the OpenAI-compatible
    # Gemini endpoint; use it instead of rewriting the path to the Interactions API.
    if provider in ("auto", "gemini") and base_url.rstrip("/").endswith("/openai"):
        provider = "openai"
    elif provider == "auto":
        is_gemini = "generativelanguage.googleapis.com" in base_url or model.lower().startswith("gemini")
        provider = "gemini" if is_gemini else "openai"
    if provider == "gemini":
        return GeminiInteractionsProvider(api_key, model, client, base_url)
    if provider in ("openai", "openai-compatible"):
        return OpenAICompatibleProvider(base_url, api_key, model, client)
    raise AIError(f"Unknown LLM_PROVIDER: {provider!r} (use auto, gemini or openai)")


def parse_json(text: str) -> dict:
    text = re.sub(r"^```(?:json)?|```$", "", text.strip(), flags=re.MULTILINE).strip()
    start, end = text.find("{"), text.rfind("}")
    if start == -1 or end == -1:
        raise AIError("Model did not return JSON")
    try:
        return json.loads(text[start : end + 1])
    except json.JSONDecodeError as e:
        raise AIError(f"Invalid JSON from model: {e}") from e


class AIService:
    def __init__(self, provider: LLMProvider, cache: FileCache):
        self.provider, self.cache = provider, cache

    def ask_json(self, prompt: str, force: bool = False) -> dict:
        key = "ai:" + hashlib.sha256(prompt.encode()).hexdigest()
        if not force:
            cached = self.cache.get(key)
            if cached is not None:
                return cached
        data = parse_json(self.provider.complete(SYSTEM_PROMPT, prompt))
        self.cache.set(key, data)
        return data
