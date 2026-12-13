"""Wikimedia Commons image search with licence + attribution metadata."""
from __future__ import annotations

import html
import logging
import re
from dataclasses import dataclass
from pathlib import Path

import httpx

from ..cache import FileCache

log = logging.getLogger(__name__)
API = "https://commons.wikimedia.org/w/api.php"
_OK_EXT = (".jpg", ".jpeg", ".png", ".gif", ".webp")


@dataclass
class ImageCandidate:
    title: str
    thumb_url: str
    page_url: str
    license: str
    attribution: str


def _strip_html(s: str) -> str:
    return html.unescape(re.sub(r"<[^>]+>", "", s or "")).strip()


class ImageService:
    def __init__(self, images_dir: Path, client: httpx.Client, cache: FileCache):
        self.images_dir, self.client, self.cache = images_dir, client, cache
        self.images_dir.mkdir(parents=True, exist_ok=True)

    def search(self, query: str, limit: int = 8) -> list[ImageCandidate]:
        key = f"commons:{query.lower()}:{limit}"
        data = self.cache.get(key)
        if data is None:
            params = {
                "action": "query", "format": "json", "generator": "search",
                "gsrnamespace": 6, "gsrlimit": limit, "gsrsearch": f"filetype:bitmap {query}",
                "prop": "imageinfo", "iiprop": "url|extmetadata", "iiurlwidth": 500,
            }
            try:
                r = self.client.get(API, params=params)
                r.raise_for_status()
            except httpx.HTTPError as e:
                log.warning("Commons search failed: %s", e)
                return []
            data = r.json()
            self.cache.set(key, data)
        out: list[ImageCandidate] = []
        for page in (data.get("query", {}).get("pages", {}) or {}).values():
            info = (page.get("imageinfo") or [{}])[0]
            thumb = info.get("thumburl") or info.get("url") or ""
            if not thumb.lower().split("?")[0].endswith(_OK_EXT):
                continue
            meta = info.get("extmetadata", {})
            out.append(
                ImageCandidate(
                    title=page.get("title", "").removeprefix("File:"),
                    thumb_url=thumb,
                    page_url=info.get("descriptionurl", ""),
                    license=_strip_html(meta.get("LicenseShortName", {}).get("value", "")),
                    attribution=_strip_html(meta.get("Artist", {}).get("value", "")),
                )
            )
        return out

    def download(self, word: str, cand: ImageCandidate) -> str:
        ext = Path(cand.thumb_url.split("?")[0]).suffix.lower() or ".jpg"
        slug = re.sub(r"[^a-z0-9]+", "_", word.lower()).strip("_")
        dest = self.images_dir / f"{slug}{ext}"
        r = self.client.get(cand.thumb_url, follow_redirects=True)
        r.raise_for_status()
        dest.write_bytes(r.content)
        return str(dest)
