#!/usr/bin/env python3
"""Reads the numbers that a benchmark wrote, shows them, and says whether one of them fails the run.

Each line of the files perf-*.tsv is: name, value, unit, limit, value above which it fails (Measure.java writes them).
A size fails above its limit. A time above its limit is only reported. Above twice that, the benchmark runs a second
time, and it fails when the same time is too slow again. wiki/Performance.md explains the rule.

scripts/run-tests.py does all of that. To look at the numbers of one run:

python3 scripts/measures.py <run> <file>...
"""
import json
import os
import platform
import sys
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "build" / "measures"


def read(files):
    """The measures by name. A file that is missing is an error: the benchmark did not get to its end."""
    measures = {}
    for file in files:
        for line in Path(file).read_text(encoding="utf-8").splitlines():
            fields = line.split("\t")
            if len(fields) < 2:
                continue
            name, value, unit, limit, fails_above = fields + [""] * (5 - len(fields))
            measures[name] = {
                "value": float(value),
                "unit": unit,
                "limit": float(limit) if limit else None,
                "failsAbove": float(fails_above) if fails_above else None,
            }
    return measures


def over(measures, key):
    return {name for name, measure in measures.items() if measure[key] is not None and measure["value"] > measure[key]}


def judge(first, second=None):
    """The names that fail, and the names whose time has to be measured again before anybody can tell."""
    failing = over(first, "failsAbove")
    exact = {name for name in failing if first[name]["limit"] == first[name]["failsAbove"]}
    if second is None:
        return exact, failing - exact
    again = over(second, "failsAbove")
    return exact | (failing & again) | {name for name in again if second[name]["limit"] == second[name]["failsAbove"]}, set()


def cpu():
    try:
        for line in Path("/proc/cpuinfo").read_text().splitlines():
            if line.startswith("model name"):
                return line.split(":", 1)[1].strip()
    except OSError:
        pass
    return platform.processor() or platform.machine()


def number(value):
    return "" if value is None else f"{value:.4g}" if abs(value) < 1000 else f"{value:.0f}"


def table(run, first, second, failing):
    """Markdown. The rows above their limit come first, the others are folded."""
    slow = over(first, "limit") | (over(second, "limit") if second else set())
    head = "| What | Measured | Limit | Fails above | |\n| --- | ---: | ---: | ---: | --- |\n"

    def row(name):
        measure = first[name]
        value = number(measure["value"])
        if second and name in second:
            value += f", then {number(second[name]['value'])}"
        note = "**fails**" if name in failing else "above its limit" if name in slow else ""
        return f"| {name} | {value} {measure['unit']} | {number(measure['limit'])} | {number(measure['failsAbove'])} | {note} |\n"

    text = f"#### Measures of {run}\n\n{os.cpu_count()} CPUs: {cpu()}. "
    text += f"{len(slow)} of {len(first)} numbers above their limit.\n\n"
    if slow or failing:
        text += head + "".join(row(name) for name in first if name in slow or name in failing) + "\n"
    rest = "".join(row(name) for name in first if name not in slow and name not in failing)
    return text + f"<details><summary>All the other numbers</summary>\n\n{head}{rest}\n</details>\n\n"


def file_of(run):
    return OUT / f"{run.replace(' ', '-')}.json"


def save(run, first, second, failing):
    """The better of two runs, for the trend: another program can only make one slower."""
    best = {
        name: second[name] if second and name in second and second[name]["value"] < measure["value"] else measure
        for name, measure in first.items()
    }
    OUT.mkdir(parents=True, exist_ok=True)
    file_of(run).write_text(json.dumps({
        "run": run,
        "date": datetime.now(timezone.utc).isoformat(timespec="seconds"),
        "commit": os.environ.get("GITHUB_SHA", ""),
        "ref": os.environ.get("GITHUB_REF_NAME", ""),
        "workflowRun": os.environ.get("GITHUB_RUN_ID", ""),
        "cpu": cpu(),
        "failing": sorted(failing),
        "measures": best,
    }, indent=1, ensure_ascii=False) + "\n", encoding="utf-8")


def summary(text):
    """On the page of the workflow run, and here."""
    print(text, flush=True)
    if "GITHUB_STEP_SUMMARY" in os.environ:
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as page:
            page.write(text)


def main(run, *files):
    found = read(files)
    failing, doubtful = judge(found)
    print(table(run, found, None, failing | doubtful))
    if failing | doubtful:
        sys.exit(f"Too much, or to be measured again: {', '.join(sorted(failing | doubtful))}")


if __name__ == "__main__":
    main(*sys.argv[1:])
