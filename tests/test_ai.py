import random

import httpx
import pytest

from vocabulary_generator.ai.ai_service import (
    AIError, AIService, LLMProvider, _post_with_retry, parse_json,
)
from vocabulary_generator.ai.example_generator import generate_examples, make_blank, word_in_text
from vocabulary_generator.ai.quiz_generator import validate_quiz
from vocabulary_generator.cache import FileCache


class Fake(LLMProvider):
    def __init__(self, reply): self.reply, self.calls = reply, 0
    def complete(self, system, user): self.calls += 1; return self.reply


def test_parse_json_fenced():
    assert parse_json('```json\n{"a": 1}\n```') == {"a": 1}
    with pytest.raises(AIError):
        parse_json("nope")


def test_quiz_shuffle_keeps_answer():
    q = validate_quiz({"question": "Q", "options": ["a", "b", "c", "d"], "answer": "B"}, random.Random(1))
    assert q.options[q.answer] == "b"


@pytest.mark.parametrize("bad", [
    {"question": "Q", "options": ["a", "a", "c", "d"], "answer": "A"},
    {"question": "Q", "options": ["a", "b", "c"], "answer": "A"},
    {"question": "Q", "options": ["a", "b", "c", "d"], "answer": "Z"},
])
def test_quiz_invalid(bad):
    with pytest.raises(AIError):
        validate_quiz(bad)


def test_examples_filtered_and_cached(tmp_path):
    fake = Fake('{"examples": ["He behaves well.", "Unrelated sentence."]}')
    ai = AIService(fake, FileCache(tmp_path))
    assert generate_examples(ai, "behave", "verb", "d") == ["He behaves well."]
    generate_examples(ai, "behave", "verb", "d")
    assert fake.calls == 1  # second call served from cache


def test_helpers():
    assert word_in_text("behave", "She is behaving badly")
    assert make_blank("Kids should behave politely.", "behave") == "Kids should ______ politely."


def test_retry_on_transient_503(monkeypatch):
    calls = {"n": 0}

    def handler(request):
        calls["n"] += 1
        if calls["n"] < 3:
            return httpx.Response(503, text="Service Unavailable")
        return httpx.Response(200, json={"ok": True})

    monkeypatch.setattr("vocabulary_generator.ai.ai_service.time.sleep", lambda _: None)
    client = httpx.Client(transport=httpx.MockTransport(handler))
    r = _post_with_retry(client, "https://example.test/interactions")
    assert r.status_code == 200 and calls["n"] == 3


def test_retry_gives_up_after_attempts(monkeypatch):
    calls = {"n": 0}

    def handler(request):
        calls["n"] += 1
        return httpx.Response(503, text="Service Unavailable")

    monkeypatch.setattr("vocabulary_generator.ai.ai_service.time.sleep", lambda _: None)
    client = httpx.Client(transport=httpx.MockTransport(handler))
    with pytest.raises(httpx.HTTPStatusError):
        _post_with_retry(client, "https://example.test/interactions", attempts=3)
    assert calls["n"] == 3


def test_auto_routes_openai_base_url_to_openai_provider():
    from vocabulary_generator.ai.ai_service import (
        GeminiInteractionsProvider, OpenAICompatibleProvider, build_provider,
    )
    client = httpx.Client()
    openai = build_provider(
        "auto", "https://generativelanguage.googleapis.com/v1beta/openai",
        "k", "gemini-3.5-flash-lite", client,
    )
    gemini = build_provider(
        "auto", "https://generativelanguage.googleapis.com/v1beta",
        "k", "gemini-3.5-flash-lite", client,
    )
    explicit_gemini_openai = build_provider(
        "gemini", "https://generativelanguage.googleapis.com/v1beta/openai",
        "k", "gemini-3.5-flash-lite", client,
    )
    assert isinstance(openai, OpenAICompatibleProvider)
    assert isinstance(gemini, GeminiInteractionsProvider)
    assert isinstance(explicit_gemini_openai, OpenAICompatibleProvider)
