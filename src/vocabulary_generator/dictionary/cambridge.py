"""Cambridge Dictionary provider (dictionary.cambridge.org).

Scrapes the Cambridge Learner's Dictionary entry first, then falls back to the full
English entry, importing definitions/examples from only the primary Cambridge
dictionary section (not the American/Business/Essential duplicates on the same page),
plus per-sense CEFR/synonyms/antonyms and British/American pronunciation audio.
Results are cached so a word is only fetched once.

Note: Cambridge's terms of use restrict automated extraction/reuse of entries and
audio. Use this only for personal, non-commercial study and review their terms
(https://dictionary.cambridge.org/terms.html) before distributing derived data.
"""
from __future__ import annotations

import logging
import re
from urllib.parse import quote, urljoin

import httpx
from bs4 import BeautifulSoup

from ..cache import FileCache
from .base import DictionaryEntry, DictionaryProvider, ProviderError, Sense

log = logging.getLogger(__name__)
BASE = "https://dictionary.cambridge.org"
LANG = "learner-english"
ENTRY_URL = f"{BASE}/dictionary/{LANG}/"
SOURCE_NAME = "Cambridge Learner's Dictionary"
ENGLISH_SOURCE_NAME = "Cambridge Dictionary"
DICTIONARY_LANGS = (LANG, "english")
CEFR_LEVELS = {"A1", "A2", "B1", "B2", "C1", "C2"}
AUDIO_LICENSE = "© Cambridge University Press"

# Cambridge blocks the app's default User-Agent with HTTP 403; use a browser one.
BROWSER_UA = (
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 "
    "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
)

BLOCK_CLASSES = ("entry-body__el", "pv-block", "idiom-block", "phrase-block")
BLOCK_SELECTOR = ", ".join(f"div.{cls}" for cls in BLOCK_CLASSES)


def _owns(block, node) -> bool:
    """True when node belongs to block and not to a nested phrasal/idiom block."""
    for parent in node.parents:
        if parent is block:
            return True
        if parent.name == "div" and set(parent.get("class") or []) & set(BLOCK_CLASSES):
            return False
    return False


def slugify(word: str) -> str:
    """Cambridge URLs use hyphens: 'give up' -> 'give-up', \"can't\" -> 'can-t'."""
    return re.sub(r"[^a-z0-9]+", "-", word.lower()).strip("-")


def _clean(text: str) -> str:
    text = re.sub(r"\s+", " ", text).strip()
    return re.sub(r"\s+([,.;:!?])", r"\1", text)


def _text(node) -> str:
    return _clean(node.get_text(" ", strip=True)) if node else ""


def _audio_url(block, accent: str) -> str:
    source = block.select_one(
        f"span.{accent} source[type='audio/mpeg'], span.{accent} audio source[type='audio/mpeg']"
    )
    src = source.get("src") if source else ""
    return urljoin(BASE, src) if src else ""


def _ipa(block) -> str:
    for selector in (
        "span.uk .pron .ipa",
        "span.uk .ipa",
        ".pron .ipa",
        ".ipa",
    ):
        node = block.select_one(selector)
        if node:
            return _text(node)
    return ""


def _part_of_speech(block) -> str:
    for selector in (".pos-header .pos.dpos", ".posgram .pos", ".pos-header .pos"):
        node = block.select_one(selector)
        if node:
            return _text(node)
    return ""


def _normalize_headword(text: str) -> str:
    return re.sub(r"[^a-z0-9]+", " ", text.lower()).strip()


def _cefr_level(parent) -> str:
    if not parent:
        return ""
    node = parent.select_one(".def-info .epp-xref") or parent.select_one(".epp-xref")
    if not node:
        return ""
    level = _text(node).upper()
    return level if level in CEFR_LEVELS else ""


def _xref_words(def_block, sense_body, synonyms: bool) -> list[str]:
    def nodes_in(scope):
        if not scope:
            return []
        result = []
        for xref in scope.select(".xref"):
            title = _text(xref.select_one(".xref-title")).lower()
            matched = (
                title.startswith("synonym")
                if synonyms
                else title.startswith("opposite") or title.startswith("antonym")
            )
            if matched:
                result.append(xref)
        return result

    nodes = nodes_in(def_block) or nodes_in(sense_body)
    words: list[str] = []
    for xref in nodes:
        headwords = [_text(node) for node in xref.select("a[href] .x-h")]
        if not headwords:
            headwords = [
                re.sub(r"\([^)]*\)$", "", _text(link)).strip()
                for link in xref.select("a[href]")
            ]
        words.extend(word for word in headwords if word)
    return list(dict.fromkeys(words))[:8]


def _senses(block) -> list[Sense]:
    pos = _part_of_speech(block)
    senses: list[Sense] = []
    for def_block in block.select("div.def.ddef_d"):
        if not _owns(block, def_block):
            continue
        definition = _text(def_block).rstrip(":").strip()
        if not definition:
            continue
        parent = def_block.find_parent("div", class_="def-block") or def_block.parent
        examples: list[str] = []
        cefr = ""
        synonyms: list[str] = []
        antonyms: list[str] = []
        if parent:
            examples = [
                _text(node)
                for node in parent.select(".def-body .eg, .daccord .eg")
                if _text(node)
            ]
            examples = list(dict.fromkeys(examples))
            cefr = _cefr_level(parent)
            sense_body = parent.find_parent("div", class_="sense-body")
            lexical_scope = (
                sense_body
                if sense_body and sense_body.select_one("div.def-block") is parent
                else None
            )
            synonyms = _xref_words(parent, lexical_scope, True)
            antonyms = _xref_words(parent, lexical_scope, False)
        senses.append(
            Sense(
                part_of_speech=pos,
                definition=definition,
                example=examples[0] if examples else "",
                examples=examples,
                cefr_level=cefr,
                synonyms=synonyms,
                antonyms=antonyms,
            )
        )
    return senses


def dictionary_url(language: str) -> str:
    return f"{BASE}/dictionary/{language}/"


def parse_html(
    word: str,
    html: str,
    language: str = LANG,
) -> DictionaryEntry | None:
    """Normalize a Cambridge learner or full English entry into a DictionaryEntry."""
    soup = BeautifulSoup(html, "html.parser")
    primary_dictionary = soup.select_one("div.dictionary[data-id]")
    blocks = (primary_dictionary or soup).select(BLOCK_SELECTOR)
    if not blocks:
        return None

    target = _normalize_headword(word)
    matching = [
        b for b in blocks if _normalize_headword(_text(b.select_one(".headword"))) == target
    ]
    if matching:
        selected = matching
    elif " " in target:
        return None
    else:
        selected = blocks[:1]

    senses: list[Sense] = []
    for block in selected:
        senses.extend(_senses(block))
    unique_senses: list[Sense] = []
    seen: set[tuple[str, str]] = set()
    for sense in senses:
        key = (sense.part_of_speech, sense.definition)
        if key in seen:
            continue
        seen.add(key)
        unique_senses.append(sense)
    if not unique_senses:
        return None

    first = selected[0]
    return DictionaryEntry(
        word=word,
        phonetic=_ipa(first),
        senses=unique_senses,
        audio_uk_url=_audio_url(first, "uk"),
        audio_us_url=_audio_url(first, "us"),
        audio_license=AUDIO_LICENSE,
        source_name=SOURCE_NAME if language == LANG else ENGLISH_SOURCE_NAME,
        source_url=f"{dictionary_url(language)}{quote(slugify(word))}",
    )


class CambridgeProvider(DictionaryProvider):
    name = SOURCE_NAME

    def __init__(self, client: httpx.Client, cache: FileCache):
        self.client, self.cache = client, cache

    def lookup(self, word: str) -> DictionaryEntry | None:
        slug = slugify(word)
        last_error: ProviderError | None = None
        for language in DICTIONARY_LANGS:
            key = f"cambridge:{language}:{slug}"
            html = self.cache.get(key)
            if html is None:
                url = dictionary_url(language) + quote(slug)
                try:
                    r = self.client.get(
                        url,
                        follow_redirects=True,
                        headers={"User-Agent": BROWSER_UA, "Accept-Language": "en-GB,en;q=0.9"},
                    )
                except httpx.HTTPError as e:
                    last_error = ProviderError(f"Network error: {e}")
                    continue
                if r.status_code == 404:
                    continue
                if r.status_code != 200:
                    last_error = ProviderError(f"Cambridge returned HTTP {r.status_code}")
                    continue
                html = r.text
                entry = parse_html(word, html, language)
                if entry is None:
                    continue
                self.cache.set(key, html)
                return entry
            entry = parse_html(word, html, language)
            if entry is not None:
                return entry
        if last_error is not None:
            raise last_error
        return None
