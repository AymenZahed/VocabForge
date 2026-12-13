"""Domain models shared by every layer."""
from __future__ import annotations

from dataclasses import asdict, dataclass, field
from datetime import datetime, timezone


def now_iso() -> str:
    return datetime.now(timezone.utc).isoformat(timespec="seconds")


@dataclass
class Quiz:
    question: str = ""
    options: list[str] = field(default_factory=list)  # exactly 4 when valid
    answer: int = 0  # index into options

    @property
    def is_valid(self) -> bool:
        return bool(self.question) and len(self.options) == 4 and 0 <= self.answer < 4


@dataclass
class Card:
    word: str
    id: int | None = None
    phonetic: str = ""
    part_of_speech: str = ""
    definition: str = ""
    source_name: str = ""
    source_url: str = ""
    audio_uk: str = ""
    audio_us: str = ""
    audio_tts: str = ""
    audio_license: str = ""
    examples: list[str] = field(default_factory=list)
    synonyms: list[str] = field(default_factory=list)
    antonyms: list[str] = field(default_factory=list)
    synonym_notes: str = ""
    image_path: str = ""
    image_source: str = ""
    image_license: str = ""
    image_attribution: str = ""
    fill_blank: str = ""
    fill_answer: str = ""
    quiz: Quiz = field(default_factory=Quiz)
    explanation: str = ""
    created_at: str = field(default_factory=now_iso)
    updated_at: str = field(default_factory=now_iso)
    exported: bool = False

    def to_dict(self) -> dict:
        return asdict(self)

    @classmethod
    def from_dict(cls, d: dict) -> "Card":
        d = dict(d)
        q = d.get("quiz") or {}
        d["quiz"] = q if isinstance(q, Quiz) else Quiz(**q)
        return cls(**d)
