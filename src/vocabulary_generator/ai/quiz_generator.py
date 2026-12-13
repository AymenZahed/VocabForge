"""Multiple-choice quiz generation + validation."""
from __future__ import annotations

import random

from ..models import Quiz
from .ai_service import AIError, AIService

LETTERS = "ABCD"


def generate_quiz(ai: AIService, word: str, pos: str, definition: str, force=False) -> Quiz:
    prompt = (
        f'Target word: "{word}" ({pos}). Correct meaning: {definition}\n'
        f'Write one multiple-choice question: What does "{word}" mean? Exactly 4 options; '
        "one is a short paraphrase of the correct meaning, three are clearly wrong but "
        'plausible. JSON: {"question": "...", "options": ["..","..","..",".."], '
        '"answer": "A|B|C|D"}.'
    )
    data = ai.ask_json(prompt, force)
    return validate_quiz(data)


def validate_quiz(data: dict, rng: random.Random | None = None) -> Quiz:
    options = [str(o).strip() for o in data.get("options", [])]
    answer = str(data.get("answer", "")).strip().upper()[:1]
    question = str(data.get("question", "")).strip()
    if len(options) != 4 or len(set(o.lower() for o in options)) != 4 or not all(options):
        raise AIError("Quiz needs 4 distinct non-empty options")
    if answer not in LETTERS or not question:
        raise AIError("Quiz answer/question invalid")
    correct = options[LETTERS.index(answer)]
    (rng or random).shuffle(options)  # avoid the model's positional bias
    return Quiz(question=question, options=options, answer=options.index(correct))
