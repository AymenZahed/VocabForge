import threading

import pytest

from vocabulary_generator.ai.ai_service import AIService, LLMProvider
from vocabulary_generator.cache import FileCache
from vocabulary_generator.config import Settings
from vocabulary_generator.dictionary.base import DictionaryEntry, DictionaryProvider, Sense
from vocabulary_generator.pipeline import Pipeline


class FakeDictionary(DictionaryProvider):
    name = "fake"

    def lookup(self, word):
        return DictionaryEntry(
            word=word, phonetic="bɪˈheɪv",
            senses=[Sense(part_of_speech="verb", definition="to act in a particular way",
                          example="She behaved well.")],
            audio_uk_url="", source_name="fake", source_url="",
        )


class FakeAudio:
    def ensure_audio(self, word, entry):
        return {"uk": "", "us": "", "tts": ""}


class FakeLLM(LLMProvider):
    def __init__(self):
        self.calls = 0
        self.lock = threading.Lock()

    def complete(self, system, user):
        with self.lock:
            self.calls += 1
        if "example sentences" in user:
            return '{"examples": ["He behaves well."]}'
        if "synonyms" in user:
            return '{"synonyms": ["act"], "antonyms": [], "notes": ""}'
        if "replaced by" in user:
            return '{"sentence": "He ______ well.", "answer": "behaves"}'
        if "multiple-choice" in user:
            return '{"question": "Q", "options": ["a", "b", "c", "d"], "answer": "A"}'
        if "explain" in user:
            return '{"explanation": "Used for conduct."}'
        raise AssertionError(f"unexpected prompt: {user}")


def make_pipeline(tmp_path):
    s = Settings(
        data_dir=tmp_path, llm_base_url="", llm_api_key="", llm_model="",
        llm_provider="auto", user_agent="test", deck_name="test",
    )
    s.ensure_dirs()
    p = Pipeline(s)
    p.providers = [FakeDictionary()]
    p.audio = FakeAudio()
    llm = FakeLLM()
    p.ai = AIService(llm, FileCache(s.cache_dir))
    return p, llm


def test_fast_build_skips_ai(tmp_path):
    p, llm = make_pipeline(tmp_path)
    res = p.build("behave", generate_ai=False)
    assert res.card.definition == "to act in a particular way"
    assert res.card.examples == ["She behaved well."]
    assert res.card.quiz.is_valid is False
    assert llm.calls == 0
    assert not any(w.startswith("AI") for w in res.warnings)


def test_build_generates_all_ai_in_parallel_and_caches(tmp_path):
    p, llm = make_pipeline(tmp_path)
    res = p.build("behave", generate_ai=True)
    card = res.card
    assert card.examples == ["He behaves well."]
    assert card.synonyms == ["act"]
    assert card.fill_blank == "He ______ well."
    assert card.quiz.is_valid
    assert card.explanation == "Used for conduct."
    calls_after_build = llm.calls
    assert calls_after_build == 5
    p.generate_all_ai(card)
    assert llm.calls == calls_after_build  # served from cache
