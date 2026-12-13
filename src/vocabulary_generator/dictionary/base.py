"""Dictionary provider abstraction."""
from __future__ import annotations

from abc import ABC, abstractmethod
from dataclasses import dataclass, field


class ProviderError(Exception):
    """Network/parse failure; the next provider may still work."""


class ProviderNotPermitted(ProviderError):
    """Provider intentionally disabled (e.g. terms of use forbid automated access)."""


@dataclass
class Sense:
    part_of_speech: str
    definition: str
    example: str = ""
    examples: list[str] = field(default_factory=list)
    cefr_level: str = ""
    synonyms: list[str] = field(default_factory=list)
    antonyms: list[str] = field(default_factory=list)


@dataclass
class DictionaryEntry:
    word: str
    phonetic: str = ""
    senses: list[Sense] = field(default_factory=list)
    audio_uk_url: str = ""
    audio_us_url: str = ""
    audio_license: str = ""
    source_name: str = ""
    source_url: str = ""


class DictionaryProvider(ABC):
    name: str = "base"

    @abstractmethod
    def lookup(self, word: str) -> DictionaryEntry | None:
        """Return an entry, None if the word is unknown, or raise ProviderError."""
