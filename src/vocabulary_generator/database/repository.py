"""All SQL lives here. The rest of the app only sees Card objects."""
from __future__ import annotations

import json
import sqlite3
from contextlib import contextmanager
from pathlib import Path

from ..models import Card, Quiz, now_iso
from .models import JSON_COLUMNS, SCHEMA

_COLUMNS = [f for f in Card.__dataclass_fields__ if f != "id"]


class VocabularyRepository:
    def __init__(self, db_path: Path | str):
        self.db_path = str(db_path)
        with self._conn() as c:
            c.executescript(SCHEMA)

    @contextmanager
    def _conn(self):
        conn = sqlite3.connect(self.db_path)
        conn.row_factory = sqlite3.Row
        try:
            yield conn
            conn.commit()
        finally:
            conn.close()

    # ---- serialization -------------------------------------------------
    @staticmethod
    def _to_row(card: Card) -> dict:
        d = card.to_dict()
        d.pop("id")
        for col in JSON_COLUMNS:
            d[col] = json.dumps(d[col], ensure_ascii=False)
        d["exported"] = int(d["exported"])
        return d

    @staticmethod
    def _from_row(row: sqlite3.Row) -> Card:
        d = dict(row)
        for col in JSON_COLUMNS:
            d[col] = json.loads(d[col] or ("{}" if col == "quiz" else "[]"))
        d["quiz"] = Quiz(**d["quiz"]) if d["quiz"] else Quiz()
        d["exported"] = bool(d["exported"])
        return Card(**d)

    # ---- cards ---------------------------------------------------------
    def get(self, word: str) -> Card | None:
        with self._conn() as c:
            row = c.execute("SELECT * FROM words WHERE word = ?", (word.strip(),)).fetchone()
        return self._from_row(row) if row else None

    def exists(self, word: str) -> bool:
        return self.get(word) is not None

    def save(self, card: Card) -> Card:
        """Insert or update by word. Preserves created_at on update."""
        existing = self.get(card.word)
        if existing:
            card.created_at = existing.created_at
        card.updated_at = now_iso()
        row = self._to_row(card)
        cols = ", ".join(_COLUMNS)
        params = ", ".join(f":{c}" for c in _COLUMNS)
        updates = ", ".join(f"{c}=excluded.{c}" for c in _COLUMNS if c != "created_at")
        with self._conn() as c:
            c.execute(
                f"INSERT INTO words ({cols}) VALUES ({params}) "
                f"ON CONFLICT(word) DO UPDATE SET {updates}",
                row,
            )
        saved = self.get(card.word)
        assert saved is not None
        return saved

    def delete(self, word: str) -> None:
        with self._conn() as c:
            c.execute("DELETE FROM words WHERE word = ?", (word,))

    def list(self, query: str = "", only_unexported: bool = False) -> list[Card]:
        sql, args = "SELECT * FROM words WHERE 1=1", []
        if query:
            sql += " AND (word LIKE ? OR definition LIKE ?)"
            args += [f"%{query}%", f"%{query}%"]
        if only_unexported:
            sql += " AND exported = 0"
        sql += " ORDER BY updated_at DESC"
        with self._conn() as c:
            rows = c.execute(sql, args).fetchall()
        return [self._from_row(r) for r in rows]

    # ---- exports -------------------------------------------------------
    def record_export(self, filename: str, words: list[str], include_cloze: bool) -> None:
        with self._conn() as c:
            c.execute(
                "INSERT INTO exports (filename, words, include_cloze, exported_at) VALUES (?,?,?,?)",
                (filename, json.dumps(words), int(include_cloze), now_iso()),
            )
            c.executemany("UPDATE words SET exported = 1 WHERE word = ?", [(w,) for w in words])

    def export_history(self) -> list[dict]:
        with self._conn() as c:
            rows = c.execute("SELECT * FROM exports ORDER BY id DESC").fetchall()
        return [{**dict(r), "words": json.loads(r["words"])} for r in rows]
