"""Examples, synonyms/antonyms, fill-in-the-blank, contextual explanation (with validation)."""
from __future__ import annotations

import re

from .ai_service import AIError, AIService

BLANK = "______"


def word_in_text(word: str, text: str) -> bool:
    """Loose check that an inflected form of `word` appears (behave -> behaves/behaving)."""
    stem = word.lower()
    stem = stem[: max(3, len(stem) - 2)] if len(stem) > 4 else stem
    return stem in text.lower()


def _clean_list(items, limit: int) -> list[str]:
    return [str(i).strip() for i in (items or []) if str(i).strip()][:limit]


def make_blank(sentence: str, word: str) -> str:
    """Replace the target word (or an inflection) with a blank; '' if not found."""
    pattern = re.compile(rf"\b{re.escape(word)}\w*", re.IGNORECASE)
    return pattern.sub(BLANK, sentence, count=1) if pattern.search(sentence) else ""


def generate_examples(ai: AIService, word: str, pos: str, definition: str, force=False) -> list[str]:
    prompt = (
        f'Target word: "{word}" ({pos}). Meaning: {definition}\n'
        'Write exactly 3 example sentences using the word correctly, as JSON: '
        '{"examples": [simple, intermediate, natural everyday]}. '
        "Each must contain the word (any inflection) and suit an A2-B2 learner."
    )
    data = ai.ask_json(prompt, force)
    examples = _clean_list(data.get("examples"), 3)
    good = [e for e in examples if word_in_text(word, e)]
    if not good:
        raise AIError("No valid example sentences returned")
    return good


def generate_synonyms(ai: AIService, word: str, pos: str, definition: str, force=False) -> dict:
    prompt = (
        f'Target word: "{word}" ({pos}). Meaning: {definition}\n'
        'Return JSON: {"synonyms": [2-5 items], "antonyms": [0-3 items], '
        '"notes": "one short sentence on important differences, or empty"}. '
        "Return empty lists if there are no good ones."
    )
    data = ai.ask_json(prompt, force)
    return {
        "synonyms": _clean_list(data.get("synonyms"), 5),
        "antonyms": _clean_list(data.get("antonyms"), 3),
        "notes": str(data.get("notes") or "").strip(),
    }


def generate_fill_blank(ai: AIService, word: str, pos: str, definition: str, force=False) -> dict:
    prompt = (
        f'Target word: "{word}" ({pos}). Meaning: {definition}\n'
        f'Write one sentence with the word replaced by {BLANK}. Return JSON: '
        '{"sentence": "...", "answer": "the exact word form that fits"}.'
    )
    data = ai.ask_json(prompt, force)
    sentence, answer = str(data.get("sentence", "")).strip(), str(data.get("answer", "")).strip()
    if BLANK not in sentence or not answer:
        raise AIError("Invalid fill-in-the-blank returned")
    return {"sentence": sentence, "answer": answer}


def generate_explanation(ai: AIService, word: str, pos: str, definition: str, force=False) -> str:
    prompt = (
        f'Target word: "{word}" ({pos}). Meaning: {definition}\n'
        'In 1-2 simple sentences, explain how this word is used in everyday English '
        '(register, typical contexts, common patterns). JSON: {"explanation": "..."}'
    )
    text = str(ai.ask_json(prompt, force).get("explanation", "")).strip()
    if not text:
        raise AIError("Empty explanation returned")
    return text
