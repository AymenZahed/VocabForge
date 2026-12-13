"""Downloads licensed audio, falls back to local TTS. Never re-downloads existing files."""
from __future__ import annotations

import logging
import re
from pathlib import Path

import httpx

from ..dictionary.base import DictionaryEntry
from .tts_service import TTSService

log = logging.getLogger(__name__)


def _slug(word: str) -> str:
    return re.sub(r"[^a-z0-9]+", "_", word.lower()).strip("_")


class AudioService:
    def __init__(self, audio_dir: Path, client: httpx.Client, tts: TTSService | None = None):
        self.audio_dir, self.client, self.tts = audio_dir, client, tts or TTSService()
        self.audio_dir.mkdir(parents=True, exist_ok=True)

    def download(self, word: str, url: str, accent: str) -> str:
        if not url:
            return ""
        ext = Path(url.split("?")[0]).suffix or ".mp3"
        dest = self.audio_dir / f"{_slug(word)}_{accent}{ext}"
        if dest.exists() and dest.stat().st_size > 0:
            return str(dest)
        headers = {}
        if "cambridge.org" in url:
            # Cambridge's media CDN returns 403 for non-browser User-Agents.
            headers = {
                "User-Agent": (
                    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 "
                    "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
                ),
                "Referer": "https://dictionary.cambridge.org/",
            }
        try:
            r = self.client.get(url, follow_redirects=True, headers=headers)
            r.raise_for_status()
        except httpx.HTTPError as e:
            log.warning("Audio download failed (%s): %s", accent, e)
            return ""
        dest.write_bytes(r.content)
        return str(dest)

    def tts_fallback(self, word: str) -> str:
        dest = self.audio_dir / f"{_slug(word)}_tts.wav"
        if dest.exists() and dest.stat().st_size > 0:
            return str(dest)
        return str(dest) if self.tts.synthesize(word, dest) else ""

    def commons_audio_urls(self, word: str) -> dict[str, str]:
        """Look up freely licensed UK/US recordings on Wikimedia Commons."""
        titles = "|".join(f"File:En-{a}-{word}.ogg" for a in ("uk", "us"))
        try:
            r = self.client.get(
                "https://commons.wikimedia.org/w/api.php",
                params={
                    "action": "query",
                    "format": "json",
                    "titles": titles,
                    "prop": "imageinfo",
                    "iiprop": "url",
                },
            )
            r.raise_for_status()
        except httpx.HTTPError as e:
            log.warning("Commons audio lookup failed: %s", e)
            return {}
        out: dict[str, str] = {}
        for page in r.json().get("query", {}).get("pages", {}).values():
            info = page.get("imageinfo")
            title = page.get("title", "").lower()
            if not info:
                continue
            accent = "uk" if "en-uk-" in title else "us" if "en-us-" in title else ""
            if accent:
                out[accent] = info[0]["url"]
        return out

    def ensure_audio(self, word: str, entry: DictionaryEntry | None) -> dict[str, str]:
        """Returns {'uk','us','tts'} paths ('' when unavailable)."""
        uk_url = entry.audio_uk_url if entry else ""
        us_url = entry.audio_us_url if entry else ""
        uk = self.download(word, uk_url, "uk")
        us = self.download(word, us_url, "us")
        if not (uk and us):
            extra = self.commons_audio_urls(word)
            uk = uk or self.download(word, extra.get("uk", ""), "uk")
            us = us or self.download(word, extra.get("us", ""), "us")
        tts = "" if (uk or us) else self.tts_fallback(word)
        return {"uk": uk, "us": us, "tts": tts}
