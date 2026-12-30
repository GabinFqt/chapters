#!/usr/bin/env python3
"""Runs groups of the test runs of scripts/test-runs.txt: everything is built once, then each run starts.

python3 scripts/run-tests.py fast mods          two groups, one run after the other
python3 scripts/run-tests.py clientE2eEmi       a single run, by its name
python3 scripts/run-tests.py --minecraft 26.1 fast    only one of the folders of versions/. Without it: all of them
python3 scripts/run-tests.py --at-once 4 client client-viewers
python3 scripts/run-tests.py --list

Each run starts in an empty game folder. One that fails does not stop the others. Each one leaves its log and its report
in build/test-runs/<group>/<minecraft>/<run>/, and a line in the table at the end, which GitHub shows on the page of the workflow run.
"""
import argparse
import os
import re
import shutil
import signal
import socket
import subprocess
import sys
import threading
import time
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass, field
from pathlib import Path
from xml.etree import ElementTree

import measures

ROOT = Path(__file__).resolve().parent.parent
RUNS = ROOT / "scripts" / "test-runs.txt"
OUT = ROOT / "build" / "test-runs"
# Several times what the slowest one needs: a client that waits forever must leave time for the others.
TIMEOUT_SECONDS = 8 * 60

ON_GITHUB = "GITHUB_ACTIONS" in os.environ
children = set()
# For the summary: the tables of the benchmarks, and how long each Gradle took to build the runs.
numbers = []
preparations = []
printing = threading.Lock()


@dataclass
class Run:
    name: str
    folder: str
    tests: str
    group: str
    minecraft: str
    # What Gradle needs to build it with other versions.
    options: tuple = ()
    problems: list = field(default_factory=list)
    detail: str = ""
    seconds: float = 0

    @property
    def is_client(self):
        return self.tests == "report"

    @property
    def is_timed(self):
        return self.group == "perf"

    @property
    def out(self):
        return OUT / self.group / self.minecraft / self.name

    @property
    def project(self):
        """The folder of the Gradle project that builds this version."""
        return ROOT / "versions" / self.minecraft

    @property
    def title(self):
        return f"{self.name} {self.minecraft}"

    @property
    def launchers(self):
        names = {"build": [], "dedicated": ["dedicatedE2eServer", "clientE2eDedicated"]}.get(self.name, [self.name])
        return [f":{self.minecraft}:create{name[0].upper()}{name[1:]}LaunchScript" for name in names]


def versions():
    return sorted(folder.name for folder in (ROOT / "versions").iterdir() if (folder / "gradle.properties").is_file())


def read_runs():
    runs = []
    for line in RUNS.read_text(encoding="utf-8").splitlines():
        if not line.strip() or line.startswith("#"):
            continue
        name, folder, tests, group, lowest, neo, only = line.split()
        for minecraft in versions() if only == "*" else [only]:
            runs.append(Run(name, folder, tests, group, minecraft))
            if lowest != "-":
                options = ("-Plowest",) if neo == "-" else ("-Plowest", f"-Pneo={neo}")
                runs.append(Run(name, folder, tests, lowest, minecraft, options))
    return runs


def say(text):
    with printing:
        print(text, flush=True)


def execute(command, log, environment=None, timeout=TIMEOUT_SECONDS):
    """The exit code, or None when it took too long. A run and all that it started end together."""
    with open(log, "ab") as output:
        child = subprocess.Popen(command, cwd=ROOT, stdout=output, stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL,
                                 env={**os.environ, **(environment or {})}, start_new_session=True)
        children.add(child)
        try:
            return child.wait(timeout)
        except subprocess.TimeoutExpired:
            stop(child)
            return None
        finally:
            children.discard(child)


def stop(child):
    for kind in (signal.SIGTERM, signal.SIGKILL):
        try:
            os.killpg(child.pid, kind)
            child.wait(15)
        except (ProcessLookupError, subprocess.TimeoutExpired):
            continue


def with_screen(command):
    if "DISPLAY" not in os.environ and shutil.which("xvfb-run"):
        return ["xvfb-run", "-a", "--server-args=-screen 0 1280x720x24", *command]
    return command


def start(run, environment):
    """Runs it once and says what is wrong with it."""
    log = run.out / "console.log"
    if run.name == "build":
        (run.project / "build/perf/perf-unit.tsv").unlink(missing_ok=True)
        # The two other jars that a release publishes too, so that it takes all three from here.
        tasks = [f":{run.minecraft}:{task}" for task in ("build", "mainSourcesJar", "apiJavadocJar")]
        code = execute(["./gradlew", "spotlessCheck", *tasks, "--no-daemon"], log, timeout=15 * 60)
        results = [ElementTree.parse(file).getroot() for file in (run.project / "build/test-results/test").glob("*.xml")]
        run.detail = f"{sum(int(result.get('tests')) for result in results)} unit tests"
        return [] if code == 0 else ["the build failed" if code else "it took too long"]

    folder = run.project / run.folder
    # Empty, as on GitHub: an old report must not pass for the new one, and some tests start without the client's cache.
    shutil.rmtree(folder, ignore_errors=True)
    folder.mkdir()
    command = ["./scripts/dedicated-e2e.sh"] if run.name == "dedicated" \
        else ["bash", run.project / f"build/moddev/run{run.name[0].upper()}{run.name[1:]}.sh"]
    environment = {**environment, "CHAPTERS_MINECRAFT": run.minecraft}
    code = execute(with_screen(command) if run.is_client else command, log, environment)
    problems = [] if code == 0 else [f"exit code {code}" if code is not None else "it took too long"]
    if run.is_client:
        report = folder / "e2e-report.md"
        text = report.read_text(encoding="utf-8") if report.exists() else ""
        rows = re.findall(r"^\| (\S+) \| (PASS|FAIL) \| (.*) \|$", text, re.M)
        run.detail = f"{len(rows)} checks"
        if "Result: PASS" not in text:
            problems += [f"{name}: {why}" for name, result, why in rows if result == "FAIL"] or ["no report that says PASS"]
    else:
        run.detail = f"{run.tests} GameTests"
        check = subprocess.run(["./scripts/require-gametests.sh", folder / "logs/latest.log", run.tests],
                               cwd=ROOT, capture_output=True, text=True)
        if check.returncode:
            problems.append(check.stdout.strip() or check.stderr.strip())
    return problems


def compare(run, environment):
    """The numbers with their limits. The benchmark runs again when a time is so high that it has to be confirmed."""
    def read():
        return measures.read(sorted((run.project / run.folder).glob("perf-*.tsv")))

    first, second = read(), None
    if not any(measure["limit"] for measure in first.values()):
        return ["it wrote no number with a limit"]
    failing, doubtful = measures.judge(first)
    if doubtful:
        say(f"  {run.title}: measured again, because of {', '.join(sorted(doubtful))}")
        problems = start(run, environment)
        if problems:
            return problems
        second = read()
        failing, _ = measures.judge(first, second)
    slow = measures.over(second or first, "limit")
    run.detail += f", {len(slow)} of {len(first)} numbers above their limit" + (", measured twice" if second else "")
    numbers.append(measures.table(run.title, first, second, failing))
    measures.save(run.title, first, second, failing)
    return [f"too much: {name}" for name in sorted(failing)]


def keep(run):
    """Its logs and its report, for the artifact."""
    if run.name == "build":
        if (run.project / "build/reports/tests").exists():
            shutil.copytree(run.project / "build/reports/tests", run.out / "tests", dirs_exist_ok=True)
        return
    folder = run.project / run.folder
    files = [folder / "e2e-report.md", *folder.glob("perf-*.tsv"), *folder.glob("crash-reports/*"), *folder.glob("logs/*")]
    if run.name == "dedicated":
        files += (run.project / "run-e2e-dedicated-server").glob("*.log")
    for file in files:
        if file.is_file():
            shutil.copy(file, run.out)


def perform(run, environment):
    say(f"> {run.title} ({run.group})")
    begun = time.monotonic()
    try:
        run.problems = start(run, environment)
        if run.is_timed and not run.problems:
            run.problems = compare(run, environment)
        elif run.name == "build" and (run.project / "build/perf/perf-unit.tsv").exists():
            # PerformanceTest has already measured again what was too slow, and failed if it still was.
            unit = measures.read([run.project / "build/perf/perf-unit.tsv"])
            failing = measures.over(unit, "failsAbove")
            numbers.append(measures.table(f"unit {run.minecraft}", unit, None, failing))
            measures.save(f"unit {run.minecraft}", unit, None, failing)
    except Exception as error:
        run.problems.append(f"{type(error).__name__}: {error}")
    run.seconds = time.monotonic() - begun
    keep(run)
    say(f"  {run.title}: {'FAIL' if run.problems else 'ok'} in {run.seconds:.0f} s, {run.detail}")
    if run.problems:
        tail(run.out / "console.log", f"{run.title}: {'; '.join(run.problems)}")


def tail(log, title):
    lines = log.read_text(encoding="utf-8", errors="replace").splitlines()[-120:] if log.exists() else []
    if ON_GITHUB:
        say("\n".join([f"::error::{title[:500]}", f"::group::The end of {log.relative_to(ROOT)}", *lines, "::endgroup::"]))
    else:
        say("\n".join([title, *lines[-40:], f"The whole log is {log}"]))


def prepare(runs, options, environment):
    """Builds what the runs load and writes their launch scripts, in one Gradle for all of them."""
    tasks = [task for run in runs for task in run.launchers]
    if not tasks:
        return True
    minecraft = runs[0].minecraft
    log = OUT / f"prepare-{minecraft}{''.join(options)}.log"
    log.unlink(missing_ok=True)
    say(f"> prepare {minecraft} {' '.join(options)}")
    begun = time.monotonic()
    code = execute(["./gradlew", *tasks, *options, "--no-daemon"], log, environment, timeout=15 * 60)
    preparations.append((f"{minecraft}, {' '.join(options) or 'usual versions'}", time.monotonic() - begun))
    say(f"  prepared in {preparations[-1][1]:.0f} s" if code == 0 else "  the preparation FAILED")
    if code != 0:
        tail(log, "The game of these runs could not be built")
        for run in runs:
            if run.launchers:
                run.problems.append("not started: the build failed")
    return code == 0


def free_port():
    with socket.socket() as probe:
        probe.bind(("127.0.0.1", 0))
        return str(probe.getsockname()[1])


def run_all(runs, at_once):
    for minecraft, options in dict.fromkeys((run.minecraft, run.options) for run in runs):
        batch = [run for run in runs if (run.minecraft, run.options) == (minecraft, options)]
        # Written into the launch scripts, so it is chosen before them. The variable tells dedicated-e2e.sh that they exist.
        environment = {"CHAPTERS_E2E_PORT": free_port(), "CHAPTERS_E2E_PREPARED": "true"}
        for run in batch:
            if run.name == "build":
                perform(run, environment)
        batch = [run for run in batch if run.name != "build"]
        if not prepare(batch, options, environment):
            continue
        for run in batch:
            if not run.is_client and not run.is_timed:
                perform(run, environment)
        with ThreadPoolExecutor(at_once) as pool:
            list(pool.map(lambda run: perform(run, environment),
                          [run for run in batch if run.is_client and not run.is_timed]))
        # Alone on the machine, or their times say nothing.
        for run in batch:
            if run.is_timed:
                perform(run, environment)


def table(runs):
    text = "### Test runs\n\n| Run | Minecraft | Group | Result | Time | Detail |\n| --- | --- | --- | --- | ---: | --- |\n"
    for run in runs:
        detail = "; ".join(run.problems).replace("|", "/").replace("\n", " ")[:600] if run.problems else run.detail
        text += f"| {run.name} | {run.minecraft} | {run.group} | {'❌ failed' if run.problems else '✅ passed'} | {run.seconds:.0f} s | {detail} |\n"
    return text + "".join(f"\nPrepared ({name}) in {seconds:.0f} s.\n" for name, seconds in preparations) + "\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("names", nargs="*", metavar="group or run")
    parser.add_argument("--minecraft", choices=versions(), help="only this version")
    parser.add_argument("--at-once", type=int, default=1, help="how many clients may run at the same time")
    parser.add_argument("--list", action="store_true", help="only show the runs of the groups")
    arguments = parser.parse_args()
    every = read_runs()
    groups = {run.group for run in every}
    unknown = [name for name in arguments.names if name not in groups | {run.name for run in every}]
    if unknown or not (arguments.names or arguments.list):
        parser.error(f"unknown: {', '.join(unknown)}" if unknown else f"name a group: {', '.join(sorted(groups))}")
    # A run named alone is the one with the usual versions.
    runs = [run for run in every if arguments.minecraft in (None, run.minecraft)]
    runs = [run for run in runs if not arguments.names or run.group in arguments.names
            or run.name in arguments.names and not run.options]
    if arguments.list:
        for run in runs:
            print(f"{run.group:<16}{run.minecraft:<8}{run.name:<27}{run.tests:<8}{' '.join(run.options)}")
        return
    if not runs:
        parser.error(f"no such run for Minecraft {arguments.minecraft}")
    # Only what these runs write: another version may be running next to this one.
    for run in runs:
        shutil.rmtree(run.out, ignore_errors=True)
        run.out.mkdir(parents=True)
        measures.file_of(run.title).unlink(missing_ok=True)
    measures.file_of(f"unit {runs[0].minecraft}").unlink(missing_ok=True)
    try:
        run_all(runs, arguments.at_once)
    except KeyboardInterrupt:
        for child in list(children):
            stop(child)
        raise
    measures.summary(table(runs) + "".join(numbers))
    if any(run.problems for run in runs):
        sys.exit(1)


if __name__ == "__main__":
    main()
