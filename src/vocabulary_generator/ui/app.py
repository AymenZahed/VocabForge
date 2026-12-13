"""Streamlit UI. Run: uv run vocab-gen   (or: uv run streamlit run src/vocabulary_generator/ui/app.py)"""
from __future__ import annotations

from pathlib import Path

import streamlit as st

from vocabulary_generator.ai.ai_service import AIError
from vocabulary_generator.config import Settings, setup_logging
from vocabulary_generator.models import Card, Quiz
from vocabulary_generator.pipeline import Pipeline

st.set_page_config(page_title="Vocabulary Generator", page_icon="📚", layout="wide")


@st.cache_resource
def get_pipeline() -> Pipeline:
    setup_logging()
    return Pipeline(Settings.load())


pipe = get_pipeline()
S = st.session_state
S.setdefault("card", None)
S.setdefault("entry", None)
S.setdefault("ver", 0)  # bump to force widgets to re-read values from the card
S.setdefault("warnings", [])
S.setdefault("candidates", [])
S.setdefault("pending", None)


def lines(text: str) -> list[str]:
    return [l.strip() for l in text.splitlines() if l.strip()]


def regen_button(label: str, section: str, card: Card) -> None:
    if st.button(f"🔄 Regenerate {label}", key=f"regen_{section}_{S.ver}"):
        try:
            with st.spinner(f"Generating {label}..."):
                pipe.regenerate(card, section)
            S.card, S.ver = card, S.ver + 1
            st.rerun()
        except AIError as e:
            st.error(str(e))


def card_editor(card: Card, entry=None) -> Card:
    """Renders editable widgets and returns the card updated with their values."""
    k = lambda n: f"{n}_{S.ver}"  # noqa: E731
    left, right = st.columns([3, 2])

    with left:
        st.subheader(card.word)
        c1, c2 = st.columns(2)
        card.phonetic = c1.text_input("Phonetic", card.phonetic, key=k("ph"))
        card.part_of_speech = c2.text_input("Part of speech", card.part_of_speech, key=k("pos"))
        card.definition = st.text_area("Definition", card.definition, key=k("def"))
        if entry and len(entry.senses) > 1:
            with st.expander(f"Other meanings ({len(entry.senses) - 1})"):
                for i, s in enumerate(entry.senses[1:], start=1):
                    st.write(f"**{s.part_of_speech}** — {s.definition}")
                    if st.button("Use this meaning", key=f"sense_{i}_{S.ver}"):
                        card.part_of_speech, card.definition = s.part_of_speech, s.definition
                        S.card, S.ver = card, S.ver + 1
                        st.rerun()
        if card.source_url:
            st.caption(f"Source: [{card.source_name}]({card.source_url})")

        ex = st.text_area("Example sentences (one per line)", "\n".join(card.examples), key=k("ex"))
        card.examples = lines(ex)
        regen_button("examples", "examples", card)

        c1, c2 = st.columns(2)
        card.synonyms = [s.strip() for s in c1.text_input("Synonyms (comma-separated)", ", ".join(card.synonyms), key=k("syn")).split(",") if s.strip()]
        card.antonyms = [s.strip() for s in c2.text_input("Antonyms (comma-separated)", ", ".join(card.antonyms), key=k("ant")).split(",") if s.strip()]
        card.synonym_notes = st.text_input("Synonym notes", card.synonym_notes, key=k("syn_n"))
        regen_button("synonyms/antonyms", "synonyms", card)

        st.markdown("**Fill-in-the-blank**")
        card.fill_blank = st.text_input("Sentence (use ______ for the blank)", card.fill_blank, key=k("fb"))
        card.fill_answer = st.text_input("Answer", card.fill_answer, key=k("fba"))
        regen_button("fill-in-the-blank", "fill_blank", card)

        st.markdown("**Multiple-choice quiz**")
        q = card.quiz
        question = st.text_input("Question", q.question, key=k("qq"))
        opts = [st.text_input(f"Option {'ABCD'[i]}", q.options[i] if i < len(q.options) else "", key=k(f"qo{i}")) for i in range(4)]
        ans = st.radio("Correct option", range(4), index=min(q.answer, 3), format_func=lambda i: "ABCD"[i], horizontal=True, key=k("qa"))
        card.quiz = Quiz(question, opts, ans) if any(opts) else Quiz()
        regen_button("quiz", "quiz", card)

        card.explanation = st.text_area("Contextual explanation", card.explanation, key=k("expl"))
        regen_button("explanation", "explanation", card)

    with right:
        st.markdown("**Audio**")
        for label, path in (("British", card.audio_uk), ("American", card.audio_us), ("TTS fallback", card.audio_tts)):
            if path and Path(path).exists():
                st.caption(label)
                st.audio(path)
        if not (card.audio_uk or card.audio_us or card.audio_tts):
            st.caption("No audio available.")

        st.markdown("**Image**")
        if card.image_path and Path(card.image_path).exists():
            st.image(card.image_path)
            st.caption(f"{card.image_attribution} — {card.image_license}")
            if st.button("Remove image", key=k("rmimg")):
                S.card = pipe.clear_image(card)
                S.ver += 1
                st.rerun()
        else:
            st.caption("No image (fine for abstract words).")
        query = st.text_input("Image search", card.word, key=k("imq"))
        if st.button("Search Wikimedia Commons", key=k("imgs")):
            with st.spinner("Searching..."):
                S.candidates = pipe.search_images(query)
            if not S.candidates:
                st.info("No results.")
        for i, cand in enumerate(S.candidates):
            st.image(cand.thumb_url, width=220)
            st.caption(f"{cand.license or 'license unknown'} — {cand.attribution[:60]}")
            if st.button("Use this image", key=f"use_{i}_{S.ver}"):
                try:
                    pipe.choose_image(card, cand)
                    S.card, S.candidates, S.ver = card, [], S.ver + 1
                    st.rerun()
                except Exception as e:  # network errors
                    st.error(f"Download failed: {e}")
    return card


# ----------------------------------------------------------------------------
page = st.sidebar.radio("Page", ["Generate", "Library", "Export history", "Settings"])

if page == "Generate":
    st.title("📚 Vocabulary Generator")
    word = st.text_input("English word", placeholder="behave")
    auto_ai = st.checkbox(
        "Also generate AI content now (slower)",
        value=False,
        help="Leave off for instant dictionary + audio. Use the 'Generate all AI content' button after reviewing the card.",
    )
    if st.button("Generate", type="primary") and word:
        try:
            w = word.strip().lower()
            existing = pipe.repo.get(w)
            if existing:
                S.pending = w
            else:
                msg = "Generating AI content..." if auto_ai else "Collecting dictionary data and audio..."
                with st.spinner(msg):
                    res = pipe.build(word, generate_ai=auto_ai)
                S.card, S.entry, S.warnings, S.candidates, S.ver, S.pending = res.card, res.entry, res.warnings, [], S.ver + 1, None
        except ValueError as e:
            st.error(str(e))

    if S.pending:
        st.warning(f"“{S.pending}” is already in your library.")
        c1, c2 = st.columns(2)
        if c1.button("Reuse saved card"):
            S.card, S.entry, S.warnings, S.ver = pipe.repo.get(S.pending), None, [], S.ver + 1
            S.pending = None
            st.rerun()
        if c2.button("Regenerate from scratch"):
            with st.spinner("Regenerating..."):
                res = pipe.build(S.pending, generate_ai=auto_ai)
            S.card, S.entry, S.warnings, S.candidates, S.ver, S.pending = res.card, res.entry, res.warnings, [], S.ver + 1, None
            st.rerun()

    for w in S.warnings:
        st.warning(w)

    if S.card:
        st.divider()
        S.card = card_editor(S.card, S.entry)
        if st.button("Generate all AI content"):
            with st.spinner("Generating AI content (cached results are instant)..."):
                S.warnings = pipe.generate_all_ai(S.card)
            S.ver += 1
            st.rerun()
        st.divider()
        include_cloze = st.checkbox("Include fill-in-the-blank card", value=True)
        b1, b2 = st.columns(2)
        if b1.button("💾 Save card"):
            S.card = pipe.save(S.card)
            st.success("Saved.")
        if b2.button("📤 Save & export to Anki"):
            S.card = pipe.save(S.card)
            path = pipe.export([S.card.word], include_cloze)
            st.success(f"Exported: {path}")
            st.download_button("Download .apkg", Path(path).read_bytes(), file_name=Path(path).name)

elif page == "Library":
    st.title("Library")
    c1, c2 = st.columns([3, 1])
    q = c1.text_input("Search", "")
    only_new = c2.checkbox("Only not exported")
    cards = pipe.repo.list(q, only_new)
    st.caption(f"{len(cards)} word(s)")
    selected = []
    for c in cards:
        cols = st.columns([0.5, 2, 5, 1, 1])
        if cols[0].checkbox("", key=f"sel_{c.word}", label_visibility="collapsed"):
            selected.append(c.word)
        cols[1].write(f"**{c.word}** {c.phonetic}")
        cols[2].write(c.definition)
        cols[3].write("✅" if c.exported else "🆕")
        if cols[4].button("Edit", key=f"edit_{c.word}"):
            S.card, S.entry, S.warnings, S.ver = c, None, [], S.ver + 1
            st.info(f"Loaded “{c.word}”. Switch to the Generate page to edit and save.")
        if cols[4].button("Delete", key=f"del_{c.word}"):
            pipe.repo.delete(c.word)
            st.rerun()
    st.divider()
    include_cloze = st.checkbox("Include fill-in-the-blank cards", value=True)
    if st.button("Export selected to Anki", disabled=not selected):
        path = pipe.export(selected, include_cloze)
        st.success(f"Exported {len(selected)} word(s): {path}")
        st.download_button("Download .apkg", Path(path).read_bytes(), file_name=Path(path).name)

elif page == "Export history":
    st.title("Export history")
    for h in pipe.repo.export_history():
        with st.expander(f"{h['exported_at']} — {h['filename']} ({len(h['words'])} words)"):
            st.write(", ".join(h["words"]))
            f = pipe.settings.exports_dir / h["filename"]
            if f.exists():
                st.download_button("Download", f.read_bytes(), file_name=f.name, key=f"dl_{h['id']}")

else:
    st.title("Settings")
    s = pipe.settings
    st.write(f"**Data directory:** `{s.data_dir}`")
    st.write(f"**Deck name:** {s.deck_name}")
    st.write(f"**LLM:** {'configured — ' + s.llm_model if s.ai_configured else 'not configured'}")
    st.write(f"**Dictionary providers:** {', '.join(p.name for p in pipe.providers)}")
    st.caption("Edit the `.env` file and restart the app to change settings.")
