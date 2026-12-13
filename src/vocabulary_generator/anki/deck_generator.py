"""Build .apkg packages with genanki."""
from __future__ import annotations

import hashlib
from html import escape
from pathlib import Path

import genanki

from ..models import Card
from . import templates as T

# Fixed IDs so re-importing updates existing notes instead of duplicating them.
MODEL_ID = 1607392319
DECK_ID = 2059400110


def build_model() -> genanki.Model:
    return genanki.Model(
        MODEL_ID,
        T.MODEL_NAME,
        fields=[{"name": f} for f in T.FIELDS],
        templates=[
            {"name": "Word -> Meaning", "qfmt": T.CARD1_FRONT, "afmt": T.CARD1_BACK},
            {"name": "Fill in the blank", "qfmt": T.CARD2_FRONT, "afmt": T.CARD2_BACK},
        ],
        css=T.CSS,
    )


def _sound(path: str) -> str:
    return f"[sound:{Path(path).name}]" if path and Path(path).exists() else ""


def _quiz_html(card: Card) -> str:
    q = card.quiz
    if not q.is_valid:
        return ""
    items = "".join(
        f"<li>{'<b>' if i == q.answer else ''}{escape(o)}{'</b>' if i == q.answer else ''}</li>"
        for i, o in enumerate(q.options)
    )
    return f"<p>{escape(q.question)}</p><ol type='A'>{items}</ol>"


def _credit(card: Card) -> str:
    if not card.image_path:
        return ""
    parts = [card.image_attribution, card.image_license, card.image_source]
    return escape(" | ".join(p for p in parts if p))


def card_to_note(card: Card, include_cloze: bool = True) -> genanki.Note:
    image = Path(card.image_path)
    fields = {
        "Word": escape(card.word),
        "Phonetic": escape(card.phonetic),
        "PartOfSpeech": escape(card.part_of_speech),
        "Definition": escape(card.definition),
        "Example": escape(card.examples[0]) if card.examples else "",
        "AudioUK": _sound(card.audio_uk),
        "AudioUS": _sound(card.audio_us),
        "AudioTTS": _sound(card.audio_tts),
        "Image": f'<img src="{escape(image.name)}">' if card.image_path and image.exists() else "",
        "ImageCredit": _credit(card) if image.exists() else "",
        "Synonyms": escape(", ".join(card.synonyms)),
        "Antonyms": escape(", ".join(card.antonyms)),
        "Explanation": escape(card.explanation),
        "Quiz": _quiz_html(card),
        "ClozeSentence": escape(card.fill_blank) if include_cloze and card.fill_blank else "",
        "ClozeAnswer": escape(card.fill_answer or card.word) if include_cloze and card.fill_blank else "",
    }
    guid = hashlib.sha1(f"vocab:{card.word.lower()}".encode()).hexdigest()[:16]
    return genanki.Note(
        model=build_model(),
        fields=[fields[f] for f in T.FIELDS],
        guid=guid,
        tags=["vocabulary-generator"],
    )


def media_for(card: Card) -> list[str]:
    paths = [card.audio_uk, card.audio_us, card.audio_tts, card.image_path]
    return [p for p in paths if p and Path(p).exists()]


def export_cards(cards: list[Card], out_path: Path, deck_name: str, include_cloze: bool = True) -> Path:
    if not cards:
        raise ValueError("No cards to export")
    deck = genanki.Deck(DECK_ID, deck_name)
    media: list[str] = []
    for c in cards:
        deck.add_note(card_to_note(c, include_cloze))
        media += media_for(c)
    pkg = genanki.Package(deck)
    pkg.media_files = sorted(set(media))
    out_path.parent.mkdir(parents=True, exist_ok=True)
    pkg.write_to_file(str(out_path))
    return out_path
