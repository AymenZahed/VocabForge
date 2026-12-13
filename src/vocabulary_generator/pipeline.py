"""Orchestrates services. The UI talks to this class only."""
from __future__ import annotations

import logging
import re
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass, field
from datetime import datetime

import httpx

from .ai import example_generator as eg
from .ai.ai_service import AIError, AIService, build_provider
from .ai.quiz_generator import generate_quiz
from .anki.deck_generator import export_cards
from .cache import FileCache
from .config import Settings
from .database.repository import VocabularyRepository
from .dictionary import (
    CambridgeProvider, DictionaryEntry, ProviderError, ProviderNotPermitted,
)
from .images.image_service import ImageCandidate, ImageService
from .models import Card
from .pronunciation.audio_service import AudioService

log = logging.getLogger(__name__)
WORD_RE = re.compile(r"^[A-Za-z][A-Za-z' -]{0,40}$")
SECTIONS = ("examples", "synonyms", "fill_blank", "quiz", "explanation")


@dataclass
class BuildResult:
    card: Card
    entry: DictionaryEntry | None = None
    warnings: list[str] = field(default_factory=list)


def normalize_word(raw: str) -> str:
    word = " ".join(raw.strip().split())
    if not WORD_RE.match(word):
        raise ValueError("Enter a single English word (letters, apostrophe, hyphen).")
    return word.lower()


class Pipeline:
    def __init__(self, settings: Settings):
        self.settings = settings
        self.client = httpx.Client(headers={"User-Agent": settings.user_agent}, timeout=20)
        cache = FileCache(settings.cache_dir)
        self.repo = VocabularyRepository(settings.db_path)
        self.providers = [CambridgeProvider(self.client, cache)]
        self.audio = AudioService(settings.audio_dir, self.client)
        self.images = ImageService(settings.images_dir, self.client, cache)
        self.ai: AIService | None = None
        if settings.ai_configured:
            llm = build_provider(
                settings.llm_provider,
                settings.llm_base_url,
                settings.llm_api_key,
                settings.llm_model,
                self.client,
            )
            self.ai = AIService(llm, cache)

    # ---- dictionary ----------------------------------------------------
    def lookup(self, word: str, warnings: list[str]) -> DictionaryEntry | None:
        for p in self.providers:
            try:
                entry = p.lookup(word)
            except ProviderNotPermitted as e:
                log.info("%s skipped: %s", p.name, e)
                continue
            except ProviderError as e:
                warnings.append(f"{p.name}: {e}")
                continue
            if entry:
                return entry
        warnings.append("No dictionary entry found. Fill in the definition manually.")
        return None

    # ---- build ---------------------------------------------------------
    def build(self, raw_word: str, generate_ai: bool = True) -> BuildResult:
        word = normalize_word(raw_word)
        res = BuildResult(card=Card(word=word))
        card = res.card
        res.entry = self.lookup(word, res.warnings)
        if res.entry:
            e = res.entry
            sense = e.senses[0]
            card.phonetic, card.part_of_speech = e.phonetic, sense.part_of_speech
            card.definition, card.source_name, card.source_url = sense.definition, e.source_name, e.source_url
            card.audio_license = e.audio_license
            if sense.example:
                card.examples = [sense.example]
        audio = self.audio.ensure_audio(word, res.entry)
        card.audio_uk, card.audio_us, card.audio_tts = audio["uk"], audio["us"], audio["tts"]
        if not any(audio.values()):
            res.warnings.append("No audio available (install `.[tts]` for the local fallback).")
        if self.ai is None:
            if generate_ai:
                res.warnings.append("AI not configured (set LLM_API_KEY in .env); AI sections skipped.")
        elif generate_ai:
            res.warnings.extend(self._generate_all(card))
        return res

    def _generate(self, word: str, pos: str, definition: str, section: str, force: bool = True):
        if self.ai is None:
            raise AIError("AI not configured")
        if section == "examples":
            return eg.generate_examples(self.ai, word, pos, definition, force=force)
        if section == "synonyms":
            return eg.generate_synonyms(self.ai, word, pos, definition, force=force)
        if section == "fill_blank":
            return eg.generate_fill_blank(self.ai, word, pos, definition, force=force)
        if section == "quiz":
            return generate_quiz(self.ai, word, pos, definition, force=force)
        if section == "explanation":
            return eg.generate_explanation(self.ai, word, pos, definition, force=force)
        raise ValueError(f"Unknown section {section}")

    @staticmethod
    def _apply(card: Card, section: str, value) -> None:
        if section == "examples":
            card.examples = value
        elif section == "synonyms":
            card.synonyms, card.antonyms, card.synonym_notes = (
                value["synonyms"], value["antonyms"], value["notes"],
            )
        elif section == "fill_blank":
            card.fill_blank, card.fill_answer = value["sentence"], value["answer"]
        elif section == "quiz":
            card.quiz = value
        elif section == "explanation":
            card.explanation = value

    def _generate_all(self, card: Card, force: bool = False) -> list[str]:
        """Generate every AI section concurrently (they are independent requests)."""
        warnings: list[str] = []
        generated = {}
        with ThreadPoolExecutor(max_workers=len(SECTIONS)) as pool:
            futures = {
                section: pool.submit(
                    self._generate, card.word, card.part_of_speech, card.definition, section, force
                )
                for section in SECTIONS
            }
        for section, future in futures.items():
            try:
                generated[section] = future.result()
            except AIError as e:
                warnings.append(f"AI {section}: {e}")
            except Exception as e:  # keep one bad section from breaking the card
                warnings.append(f"AI {section}: {e}")
        for section in SECTIONS:
            if section in generated:
                self._apply(card, section, generated[section])
        return warnings

    def regenerate(self, card: Card, section: str) -> Card:
        """Regenerate ONE section using the card's current (possibly edited) definition."""
        if self.ai is None:
            raise AIError("AI not configured")
        value = self._generate(card.word, card.part_of_speech, card.definition, section, force=True)
        self._apply(card, section, value)
        return card

    def generate_all_ai(self, card: Card) -> list[str]:
        """Generate any missing AI sections, reusing the cache when possible."""
        if self.ai is None:
            return ["AI not configured (set LLM_API_KEY in .env)."]
        return self._generate_all(card, force=False)

    # ---- images --------------------------------------------------------
    def search_images(self, query: str) -> list[ImageCandidate]:
        return self.images.search(query)

    def choose_image(self, card: Card, cand: ImageCandidate) -> Card:
        card.image_path = self.images.download(card.word, cand)
        card.image_source = cand.page_url
        card.image_license = cand.license
        card.image_attribution = cand.attribution
        return card

    @staticmethod
    def clear_image(card: Card) -> Card:
        card.image_path = card.image_source = card.image_license = card.image_attribution = ""
        return card

    # ---- persistence / export -----------------------------------------
    def save(self, card: Card) -> Card:
        return self.repo.save(card)

    def export(self, words: list[str], include_cloze: bool = True) -> str:
        cards = [c for w in words if (c := self.repo.get(w))]
        name = f"vocab_{datetime.now():%Y%m%d_%H%M%S}.apkg"
        path = export_cards(cards, self.settings.exports_dir / name, self.settings.deck_name, include_cloze)
        self.repo.record_export(name, [c.word for c in cards], include_cloze)
        return str(path)
