import pytest

fastapi = pytest.importorskip("fastapi")
TestClient = pytest.importorskip("fastapi.testclient").TestClient

from backend.app import app, serialize_lookup
from types import SimpleNamespace

from vocabulary_generator.dictionary.base import DictionaryEntry, Sense
from vocabulary_generator.models import Card

client = TestClient(app)


def test_anki_export_returns_apkg():
    response = client.post(
        "/api/v1/export/anki",
        json={
            "deck_name": "Test Deck",
            "words": [
                {
                    "word": "abundant",
                    "part_of_speech": "adjective",
                    "definition": "existing in large quantities",
                    "examples": ["Water is abundant here."],
                    "synonyms": ["plentiful"],
                },
                {
                    "word": "scarce",
                    "definition": "not enough to meet demand",
                    "translation": "rare",
                },
            ],
        },
    )
    assert response.status_code == 200
    assert response.content.startswith(b"PK")
    assert response.headers["content-type"] == "application/octet-stream"


def test_anki_export_rejects_empty_words():
    response = client.post("/api/v1/export/anki", json={"words": []})
    assert response.status_code == 422


def test_serialize_lookup_returns_all_meanings():
    entry = DictionaryEntry(
        word="coach",
        source_name="Cambridge Dictionary",
        source_url="https://example.test/coach",
        senses=[
            Sense(
                "noun",
                "a bus for long journeys",
                example="a coach trip",
                examples=["a coach trip", "a coach station"],
                cefr_level="A2",
                synonyms=["bus"],
                antonyms=["car"],
            ),
            Sense("verb", "to train someone", cefr_level="B1"),
        ],
    )
    card = Card(
        word="coach",
        definition="a bus for long journeys",
        examples=["a coach trip", "a coach station"],
        synonyms=["bus"],
        antonyms=["car"],
    )
    result = SimpleNamespace(card=card, entry=entry, warnings=[])

    data = serialize_lookup(result)

    assert len(data["meanings"]) == 2
    assert data["meanings"][0]["examples"] == ["a coach trip", "a coach station"]
    assert data["meanings"][0]["cefr_level"] == "A2"
    assert data["meanings"][0]["synonyms"] == ["bus"]
    assert data["meanings"][0]["antonyms"] == ["car"]
    assert data["meanings"][1]["definition"] == "to train someone"
    assert data["meanings"][1]["cefr_level"] == "B1"
    assert data["definition"] == "a bus for long journeys"
