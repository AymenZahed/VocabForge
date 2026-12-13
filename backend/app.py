"""Optional HTTP bridge between the Android app and the existing Python pipeline.

Run from the repository root:
    pip install -e ".[api]"
    uvicorn backend.app:app --host 0.0.0.0 --port 8000
"""
from __future__ import annotations

import os
import shutil
import sys
import tempfile
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "src"
if str(SRC) not in sys.path:
    sys.path.insert(0, str(SRC))

from fastapi import BackgroundTasks, FastAPI, HTTPException, Query
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import FileResponse
from fastapi.staticfiles import StaticFiles
from pydantic import BaseModel, Field

from vocabulary_generator.config import Settings, setup_logging
from vocabulary_generator.anki.deck_generator import export_cards
from vocabulary_generator.models import Card
from vocabulary_generator.pipeline import Pipeline, normalize_word

settings = Settings.load()
settings.ensure_dirs()
setup_logging()
pipeline = Pipeline(settings)

app = FastAPI(
    title="VocabForge backend",
    version="0.1.0",
    description="Thin optional API over the existing vocabulary pipeline.",
)
cors_origins = [
    origin.strip()
    for origin in os.getenv(
        "VOCABFORGE_CORS_ORIGINS",
        "http://localhost:3000,http://127.0.0.1:3000",
    ).split(",")
    if origin.strip()
]
app.add_middleware(
    CORSMiddleware,
    allow_origins=cors_origins,
    allow_methods=["GET", "POST", "DELETE"],
    allow_headers=["Content-Type", "Accept"],
)
app.mount("/media/audio", StaticFiles(directory=settings.audio_dir), name="audio")
app.mount("/media/images", StaticFiles(directory=settings.images_dir), name="images")


class LookupRequest(BaseModel):
    word: str = Field(min_length=1, max_length=60)
    generate_ai: bool = False
    include_image: bool = True


class AnkiWord(BaseModel):
    word: str = Field(min_length=1, max_length=120)
    phonetic: str = ""
    part_of_speech: str = ""
    definition: str = ""
    translation: str = ""
    examples: list[str] = Field(default_factory=list)
    synonyms: list[str] = Field(default_factory=list)
    antonyms: list[str] = Field(default_factory=list)
    collocations: list[str] = Field(default_factory=list)
    word_forms: list[str] = Field(default_factory=list)
    register_name: str = Field(default="", alias="register")
    cefr_level: str = ""
    source_name: str = ""
    source_url: str = ""


class AnkiExportRequest(BaseModel):
    words: list[AnkiWord] = Field(min_length=1, max_length=10_000)
    deck_name: str = Field(default="VocabForge", min_length=1, max_length=80)


def media_url(path: str, kind: str) -> str:
    if not path:
        return ""
    return f"/media/{kind}/{Path(path).name}"


def serialize_card(card: Any, warnings: list[str]) -> dict[str, Any]:
    return {
        "word": card.word,
        "phonetic": card.phonetic,
        "part_of_speech": card.part_of_speech,
        "definition": card.definition,
        "examples": card.examples,
        "synonyms": card.synonyms,
        "antonyms": card.antonyms,
        "explanation": card.explanation,
        "fill_blank": card.fill_blank,
        "fill_answer": card.fill_answer,
        "source_name": card.source_name,
        "source_url": card.source_url,
        "media": {
            "audio_uk": media_url(card.audio_uk, "audio"),
            "audio_us": media_url(card.audio_us, "audio"),
            "audio_tts": media_url(card.audio_tts, "audio"),
            "image": media_url(card.image_path, "images"),
        },
        "image_source": card.image_source,
        "image_license": card.image_license,
        "image_attribution": card.image_attribution,
        "warnings": warnings,
    }


def serialize_lookup(result: Any) -> dict[str, Any]:
    card = result.card
    entry = result.entry
    data = serialize_card(card, result.warnings)
    source_name = entry.source_name if entry else card.source_name
    source_url = entry.source_url if entry else card.source_url
    meanings: list[dict[str, Any]] = []
    if entry:
        for index, sense in enumerate(entry.senses):
            examples = list(sense.examples or ([sense.example] if sense.example else []))
            synonyms = list(sense.synonyms)
            antonyms = list(sense.antonyms)
            if index == 0:
                if card.examples:
                    examples = list(card.examples)
                if card.synonyms:
                    synonyms = list(card.synonyms)
                if card.antonyms:
                    antonyms = list(card.antonyms)
            meanings.append(
                {
                    "part_of_speech": sense.part_of_speech,
                    "definition": sense.definition,
                    "examples": examples,
                    "cefr_level": sense.cefr_level,
                    "synonyms": synonyms,
                    "antonyms": antonyms,
                    "collocations": [],
                    "word_forms": [],
                    "register": "",
                    "definition_language": "en",
                    "source_name": source_name,
                    "source_url": source_url,
                }
            )
    if not meanings:
        meanings.append(
            {
                "part_of_speech": card.part_of_speech,
                "definition": card.definition,
                "examples": card.examples,
                "cefr_level": "",
                "synonyms": card.synonyms,
                "antonyms": card.antonyms,
                "collocations": [],
                "word_forms": [],
                "register": "",
                "definition_language": "en",
                "source_name": card.source_name,
                "source_url": card.source_url,
            }
        )
    data["meanings"] = meanings
    return data


@app.get("/health")
def health() -> dict[str, Any]:
    return {
        "status": "ok",
        "ai_configured": pipeline.ai is not None,
        "data_dir": str(settings.data_dir),
    }


@app.post("/api/v1/lookup")
def lookup(request: LookupRequest) -> dict[str, Any]:
    try:
        normalize_word(request.word)
    except ValueError as error:
        raise HTTPException(status_code=400, detail=str(error)) from error
    try:
        result = pipeline.build(request.word, generate_ai=request.generate_ai)
    except ValueError as error:
        raise HTTPException(status_code=400, detail=str(error)) from error
    except Exception as error:  # surface a useful message to the phone
        raise HTTPException(status_code=502, detail=f"Lookup failed: {error}") from error

    card = result.card
    if request.include_image and not card.image_path:
        try:
            candidates = pipeline.search_images(card.word)
            if candidates:
                pipeline.choose_image(card, candidates[0])
        except Exception as error:
            result.warnings.append(f"Image search: {error}")
    pipeline.save(card)
    return serialize_lookup(result)


@app.post("/api/v1/export/anki")
def export_anki(request: AnkiExportRequest, background: BackgroundTasks) -> FileResponse:
    cards: list[Card] = []
    for item in request.words:
        definition = item.definition
        if item.translation:
            definition = f"{definition}\n{item.translation}".strip()
        if item.register_name:
            definition = f"{definition} [{item.register_name}]".strip()
        cards.append(
            Card(
                word=item.word,
                phonetic=item.phonetic,
                part_of_speech=item.part_of_speech,
                definition=definition,
                examples=item.examples,
                synonyms=item.synonyms,
                antonyms=item.antonyms + item.collocations + item.word_forms,
                source_name=item.source_name,
                source_url=item.source_url,
            )
        )
    workdir = Path(tempfile.mkdtemp(prefix="vocabforge-anki-"))
    output = workdir / "vocabforge.apkg"
    try:
        export_cards(cards, output, request.deck_name)
    except ValueError as error:
        shutil.rmtree(workdir, ignore_errors=True)
        raise HTTPException(status_code=400, detail=str(error)) from error
    except Exception as error:
        shutil.rmtree(workdir, ignore_errors=True)
        raise HTTPException(status_code=500, detail=f"Anki export failed: {error}") from error
    background.add_task(shutil.rmtree, workdir, ignore_errors=True)
    return FileResponse(
        output,
        media_type="application/octet-stream",
        filename="vocabforge.apkg",
    )


@app.get("/api/v1/words")
def words(query: str = Query(default="", max_length=80)) -> dict[str, Any]:
    cards = pipeline.repo.list(query)
    return {
        "count": len(cards),
        "words": [
            {
                "word": card.word,
                "phonetic": card.phonetic,
                "part_of_speech": card.part_of_speech,
                "definition": card.definition,
                "examples": card.examples,
                "media": {
                    "audio_uk": media_url(card.audio_uk, "audio"),
                    "audio_us": media_url(card.audio_us, "audio"),
                    "image": media_url(card.image_path, "images"),
                },
                "image_license": card.image_license,
                "image_attribution": card.image_attribution,
            }
            for card in cards
        ],
    }


@app.delete("/api/v1/words/{word}")
def delete_word(word: str) -> dict[str, str]:
    pipeline.repo.delete(word)
    return {"deleted": word}
