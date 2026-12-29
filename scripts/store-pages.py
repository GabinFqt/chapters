#!/usr/bin/env python3
"""Puts the summary and the description of DESCRIPTION.md on the Modrinth page.

    python3 scripts/store-pages.py            shows what would be sent
    python3 scripts/store-pages.py --send     sends it (needs MODRINTH_TOKEN)

CurseForge has no way to do this from a script: its section of DESCRIPTION.md is pasted by hand.
"""
import json
import os
import re
import sys
import urllib.request

PROJECT = "kBw6VkrT"
SOURCE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "DESCRIPTION.md")


def parts(text):
    summary = re.search(r"\*\*Summary \(both sites, (\d+) characters\):\*\* (.+)", text)
    if not summary:
        sys.exit("DESCRIPTION.md: the summary line was not found")
    said, line = int(summary.group(1)), summary.group(2).strip()
    if len(line) != said:
        sys.exit(f"DESCRIPTION.md: the summary has {len(line)} characters, the line says {said}")
    if len(line) > 256:
        sys.exit(f"DESCRIPTION.md: the summary has {len(line)} characters, Modrinth takes 256")
    body = re.search(r"^## Modrinth\n(.+?)\n---\n", text, re.S | re.M)
    if not body:
        sys.exit("DESCRIPTION.md: the Modrinth section was not found")
    return line, body.group(1).strip() + "\n"


def main():
    with open(SOURCE, encoding="utf-8") as file:
        summary, body = parts(file.read())
    if "--send" not in sys.argv:
        print(f"Summary ({len(summary)} characters): {summary}\n")
        print(body)
        return
    token = os.environ.get("MODRINTH_TOKEN")
    if not token:
        sys.exit("MODRINTH_TOKEN is not set")
    request = urllib.request.Request(
        f"https://api.modrinth.com/v2/project/{PROJECT}",
        data=json.dumps({"description": summary, "body": body}).encode("utf-8"),
        method="PATCH",
        headers={
            "Authorization": token,
            "Content-Type": "application/json",
            "User-Agent": "chapters-store-pages",
        },
    )
    try:
        with urllib.request.urlopen(request, timeout=60) as answer:
            print(f"Modrinth answered {answer.status}: summary of {len(summary)} characters, "
                  f"description of {len(body)} characters")
    except urllib.error.HTTPError as error:
        sys.exit(f"Modrinth refused ({error.code}): {error.read().decode('utf-8', 'replace')[:500]}")


if __name__ == "__main__":
    main()
