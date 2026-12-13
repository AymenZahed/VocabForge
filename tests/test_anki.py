import zipfile

from vocabulary_generator.anki.deck_generator import card_to_note, export_cards
from vocabulary_generator.models import Card, Quiz


def make_card(tmp_path):
    audio = tmp_path / "behave_uk.mp3"
    audio.write_bytes(b"x")
    img = tmp_path / "behave.jpg"
    img.write_bytes(b"y")
    return Card(word="behave", phonetic="/bɪˈheɪv/", part_of_speech="verb", definition="To act.",
                examples=["Kids behave."], audio_uk=str(audio), image_path=str(img),
                image_license="CC BY", fill_blank="Kids ______ well.", fill_answer="behave",
                quiz=Quiz("Q?", ["a", "b", "c", "d"], 1))


def test_cloze_toggle_controls_card_count(tmp_path):
    c = make_card(tmp_path)
    assert len(card_to_note(c, include_cloze=True).cards) == 2
    assert len(card_to_note(c, include_cloze=False).cards) == 1


def test_export_contains_media(tmp_path):
    out = export_cards([make_card(tmp_path)], tmp_path / "o.apkg", "Test")
    names = zipfile.ZipFile(out).namelist()
    assert "collection.anki2" in names and "media" in names
    assert len([n for n in names if n.isdigit()]) == 2  # audio + image
