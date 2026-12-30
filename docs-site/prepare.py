#!/usr/bin/env python3
"""Turns wiki/ into the pages that MkDocs reads, in build/docs-site.

The wiki stays the only source: GitHub reads [[Page]] and Page#section, MkDocs wants files. The JSON schema and the
Javadoc of the API are copied next to the pages, so that they have an address on the site.
"""
import re
import shutil
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
WIKI = ROOT / "wiki"
JAVADOC = ROOT / "versions" / "1.21.1" / "build" / "docs" / "api"
OUT = ROOT / "build" / "docs-site"
# Left behind for old links to the wiki. It has nothing to read.
SKIPPED = {"JEI-and-limitations"}


def file_of(page):
    if page not in PAGES:
        sys.exit(f"A page links to {page}, which is not in wiki/")
    return "index.md" if page == "Home" else f"{page}.md"


def convert(text):
    text = re.sub(r"\[\[([^\]|]+)\]\]", lambda m: f"[{PAGES.get(m[1], m[1])}]({file_of(m[1])})", text)

    def link(match):
        page, section = match[1], match[2] or ""
        return f"]({file_of(page)}{section})" if page in PAGES else match[0]

    return re.sub(r"\]\(([A-Za-z-]+)(#[^)]*)?\)", link, text)


def outside_code(text, change):
    """Code keeps its text: a [[ in a script is not a link."""
    parts = re.split(r"(^```.*?^```$)", text, flags=re.M | re.S)
    return "".join(part if part.startswith("```") else change(part) for part in parts)


PAGES = {}
for source in sorted(WIKI.glob("*.md")):
    if source.stem not in SKIPPED:
        title = re.search(r"^# (.+)$", source.read_text(encoding="utf-8"), re.M)
        PAGES[source.stem] = title[1] if title else source.stem

if not JAVADOC.is_dir():
    sys.exit("Run ./gradlew :1.21.1:apiJavadoc first")
shutil.rmtree(OUT, ignore_errors=True)
OUT.mkdir(parents=True)
for page in PAGES:
    text = (WIKI / f"{page}.md").read_text(encoding="utf-8")
    (OUT / file_of(page)).write_text(outside_code(text, convert), encoding="utf-8")
shutil.copytree(ROOT / "schema", OUT / "schema")
shutil.copytree(JAVADOC, OUT / "api")
# Licences of the scripts that Javadoc brings. MkDocs would make pages of them.
for licence in (OUT / "api").rglob("*.md"):
    licence.rename(licence.with_suffix(".txt"))
shutil.copy(ROOT / "src/main/resources/chapters_logo.png", OUT / "logo.png")
print(f"{len(PAGES)} pages in {OUT}")
