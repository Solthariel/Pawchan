"""Packs every report of a Full-Check run into one zip inside the project: <project>/check-reports/.

The zip holds Gradle test, lint, Detekt and device-test reports of all modules, the console log when one
was recorded, and summary.txt with the result and the failed tests. Only the newest runs are kept.
"""

import argparse
import datetime
import pathlib
import sys
import xml.etree.ElementTree as ET
import zipfile

OUTPUT_DIR = "check-reports"
REPORT_DIRS = (
    ("build", "reports"),
    ("build", "test-results"),
    ("build", "outputs", "androidTest-results"),
)
SKIP_DIRS = {".git", ".gradle", ".kotlin", ".idea", ".cxx", "node_modules", "__pycache__", OUTPUT_DIR}
MAX_FILE_BYTES = 20 * 1024 * 1024
DEFAULT_KEEP = 10


def report_roots(root):
    """Every module's build/reports, build/test-results and androidTest-results directory."""
    found = []
    stack = [root]
    while stack:
        folder = stack.pop()
        for child in sorted(folder.iterdir()):
            if not child.is_dir() or child.name in SKIP_DIRS:
                continue
            if child.name == "build":
                found.extend(
                    child.joinpath(*parts[1:]) for parts in REPORT_DIRS if child.joinpath(*parts[1:]).is_dir()
                )
                continue
            if child.name == "src":
                continue
            stack.append(child)
    return sorted(found)


def failed_tests(root, roots):
    """'module/path: Class > test: first line' for every failed or broken JUnit test case."""
    lines = []
    for folder in roots:
        for xml in sorted(folder.rglob("*.xml")):
            try:
                tree = ET.parse(xml)
            except (ET.ParseError, OSError):
                continue
            for case in tree.iter("testcase"):
                problem = case.find("failure")
                if problem is None:
                    problem = case.find("error")
                if problem is None:
                    continue
                text = (problem.get("message") or problem.text or "").strip().splitlines()
                first = text[0] if text else problem.tag
                module = xml.relative_to(root).as_posix().split("/build/")[0]
                lines.append(f"{module}: {case.get('classname', '?')} > {case.get('name', '?')}: {first}")
    return sorted(set(lines))


def pack(root, status, step="", log=None, keep=DEFAULT_KEEP, now=None):
    root = pathlib.Path(root).resolve()
    out_dir = root / OUTPUT_DIR
    out_dir.mkdir(exist_ok=True)
    stamp = (now or datetime.datetime.now()).strftime("%Y-%m-%d_%H-%M-%S")
    target = out_dir / f"Full-Check_{stamp}_{status}.zip"
    roots = report_roots(root)
    failures = failed_tests(root, roots)
    summary = [f"Full-Check: {status}", f"time: {stamp}"]
    if step:
        summary.append(f"failed step: {step}")
    summary.append(f"failed tests: {len(failures)}")
    summary.extend(f"  {line}" for line in failures)
    with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as archive:
        archive.writestr("summary.txt", "\n".join(summary) + "\n")
        if log is not None and pathlib.Path(log).is_file():
            archive.write(log, "console.log")
        for folder in roots:
            for file in sorted(folder.rglob("*")):
                if file.is_file() and file.stat().st_size <= MAX_FILE_BYTES:
                    archive.write(file, file.relative_to(root).as_posix())
    old = sorted(out_dir.glob("Full-Check_*.zip"))
    for stale in old[: max(0, len(old) - keep)]:
        stale.unlink()
    return target


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", default=pathlib.Path(__file__).resolve().parents[1])
    parser.add_argument("--status", default="FAIL", choices=("PASS", "FAIL"))
    parser.add_argument("--step", default="")
    parser.add_argument("--log")
    parser.add_argument("--keep", type=int, default=DEFAULT_KEEP)
    args = parser.parse_args(argv)
    target = pack(args.root, args.status, args.step, args.log, args.keep)
    print(f"CHECK REPORTS: {target}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
