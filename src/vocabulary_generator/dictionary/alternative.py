"""Free Dictionary API (https://dictionaryapi.dev) -- data derived from Wiktionary (CC BY-SA)."""
from __future__ import annotations

import logging
from urllib.parse import quote

import httpx

from ..cache import FileCache
from .base import DictionaryEntry, DictionaryProvider, ProviderError, Sense

log = logging.getLogger(__name__)
API = "https://api.dictionaryapi.dev/api/v2/entries/en/"


def parse_payload(word: str, payload: list[dict]) -> DictionaryEntry | None:
    """Normalize the API JSON into a DictionaryEntry (pure function, easy to test)."""
    if not payload:
        return None
    entry = DictionaryEntry(word=word, source_name="Free Dictionary API (Wiktionary, CC BY-SA)")
    entry.source_url = f"https://en.wiktionary.org/wiki/{quote(word)}"
    for item in payload:
        entry.phonetic = entry.phonetic or item.get("phonetic", "")
        for p in item.get("phonetics", []):
            entry.phonetic = entry.phonetic or p.get("text", "")
            audio = p.get("audio") or ""
            if not audio:
                continue
            low = audio.lower()
            if ("-uk" in low or "-gb" in low) and not entry.audio_uk_url:
                entry.audio_uk_url = audio
            elif "-us" in low and not entry.audio_us_url:
                entry.audio_us_url = audio
            else:
                continue
            lic = (p.get("license") or {}).get("name", "")
            entry.audio_license = entry.audio_license or lic
        for m in item.get("meanings", []):
            for d in m.get("definitions", []):
                entry.senses.append(
                    Sense(
                        part_of_speech=m.get("partOfSpeech", ""),
                        definition=d.get("definition", ""),
                        example=d.get("example", ""),
                        synonyms=(d.get("synonyms") or m.get("synonyms") or [])[:5],
                        antonyms=(d.get("antonyms") or m.get("antonyms") or [])[:5],
                    )
                )
    return entry if entry.senses else None


class FreeDictionaryProvider(DictionaryProvider):
    name = "Free Dictionary API"

    def __init__(self, client: httpx.Client, cache: FileCache):
        self.client, self.cache = client, cache

    def lookup(self, word: str) -> DictionaryEntry | None:
        key = f"freedict:{word.lower()}"
        payload = self.cache.get(key)
        if payload is None:
            try:
                r = self.client.get(API + quote(word.lower()))
            except httpx.HTTPError as e:
                raise ProviderError(f"Network error: {e}") from e
            if r.status_code == 404:
                return None
            if r.status_code != 200:
                raise ProviderError(f"Dictionary API returned HTTP {r.status_code}")
            payload = r.json()
            self.cache.set(key, payload)
        return parse_payload(word, payload)
