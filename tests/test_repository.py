from vocabulary_generator.database.repository import VocabularyRepository
from vocabulary_generator.models import Card, Quiz


def make(word="behave"):
    return Card(word=word, definition="to act in a particular way", examples=["a", "b"],
                synonyms=["act"], quiz=Quiz("Q?", ["1", "2", "3", "4"], 2))


def test_roundtrip_and_duplicate(tmp_path):
    repo = VocabularyRepository(tmp_path / "t.db")
    saved = repo.save(make())
    assert saved.id and saved.quiz.answer == 2 and saved.examples == ["a", "b"]
    assert repo.exists("BEHAVE")  # case-insensitive
    again = make()
    again.definition = "changed"
    repo.save(again)
    assert len(repo.list()) == 1 and repo.get("behave").definition == "changed"


def test_search_and_export_flag(tmp_path):
    repo = VocabularyRepository(tmp_path / "t.db")
    repo.save(make("behave"))
    repo.save(make("apple"))
    assert [c.word for c in repo.list("app")] == ["apple"]
    repo.record_export("x.apkg", ["behave"], True)
    assert repo.get("behave").exported and not repo.get("apple").exported
    assert repo.export_history()[0]["words"] == ["behave"]
