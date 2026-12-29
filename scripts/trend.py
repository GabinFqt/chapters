#!/usr/bin/env python3
"""Adds the numbers of one workflow run to the trend, and shows which ones moved.

python3 scripts/trend.py <folder with the JSON of measures.py> <trend file>

The trend has one JSON line for each benchmark of each night. Numbers are compared as a part of their limit, because the
limit of a time follows the speed of the machine, and no two nights get the same one.
"""
import json
import sys
from pathlib import Path
from statistics import median

import measures

NIGHTS = 14
KEPT_LINES = 2000
# The machines of GitHub differ by about that much from one night to the next, also after the correction.
MOVED = 1.3


def part(measure):
    return measure["value"] / measure["limit"] if measure["limit"] else None


def main(folder, trend):
    trend = Path(trend)
    lines = trend.read_text(encoding="utf-8").splitlines() if trend.exists() else []
    before = [json.loads(line) for line in lines]
    new = [json.loads(file.read_text(encoding="utf-8")) for file in sorted(Path(folder).glob("*.json"))]
    if not new:
        sys.exit(f"No measures in {folder}")
    moved, steady = [], []
    for run in new:
        history = [old["measures"] for old in before if old["run"] == run["run"]][-NIGHTS:]
        for name, measure in run["measures"].items():
            now = part(measure)
            if now is None:
                continue
            past = [part(old[name]) for old in history if name in old and part(old[name]) is not None]
            usual = median(past) if past else None
            row = f"| {run['run']} | {name} | {measures.number(measure['value'])} {measure['unit']} | {now:.0%} " \
                  f"| {'' if usual is None else f'{usual:.0%}'} |\n"
            (moved if now > 1 or usual and now > MOVED * usual else steady).append(row)
    head = f"| Run | What | Measured | Part of its limit | Median of the last {NIGHTS} |\n| --- | --- | ---: | ---: | ---: |\n"
    text = f"### Trend of the benchmarks\n\n{len(before)} lines before this run. "
    text += f"{len(moved)} numbers are above their limit, or {MOVED} times above their usual value.\n\n"
    text += (head + "".join(moved) + "\n") if moved else ""
    text += f"<details><summary>The {len(steady)} others</summary>\n\n{head}{''.join(steady)}\n</details>\n"
    measures.summary(text)
    trend.parent.mkdir(parents=True, exist_ok=True)
    kept = (lines + [json.dumps(run, ensure_ascii=False) for run in new])[-KEPT_LINES:]
    trend.write_text("\n".join(kept) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main(*sys.argv[1:])
