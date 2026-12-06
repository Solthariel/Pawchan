#!/usr/bin/env python3
"""Checks that tests still match the code they test.

1. Stale imports (fails): a test imports a project class, function or constant that no longer exists
   in any source set. Such a test was not updated after a rename or a removal.
2. Changes without tests (warning, or a failure with --strict-changes): inside a Git repository,
   production code under src/main changed but no test file did.

Usage: python scripts/check_test_freshness.py [--root DIR] [--strict-changes]
"""
from __future__ import annotations

import argparse
import re
import subprocess
import sys
from pathlib import Path

PROJECT_PACKAGE = "com.solthariel.pawchan"
SKIPPED_PARTS = ("/build/", "/.gradle/", "/.kotlin/", "/.git/")
GENERATED_NAMES = {"R", "BuildConfig"}
DECLARATION = re.compile(
    r"\b(?:class|object|interface|typealias|fun|val|var)\s+(?:<[^>\n]*>\s*)?(?:[\w.<>?, ]+\.)?(\w+)"
)
IMPORT = re.compile(r"^import\s+([\w.]+)(?:\s+as\s+\w+)?\s*$", re.MULTILINE)


def kotlin_files(root: Path):
    for path in root.rglob("*.kt"):
        text = path.as_posix()
        if not any(part in text for part in SKIPPED_PARTS):
            yield path


def is_test_source(path: Path) -> bool:
    text = path.as_posix()
    return "/src/test/" in text or "/src/androidTest/" in text


def declared_names(root: Path) -> set[str]:
    names: set[str] = set()
    for path in kotlin_files(root):
        text = path.read_text(encoding="utf-8", errors="replace").replace("fun interface", "interface")
        names.update(DECLARATION.findall(text))
    return names


def imported_name(target: str) -> str | None:
    """The first segment that names a declaration: a capitalised class or the last function segment."""
    if not target.startswith(PROJECT_PACKAGE + "."):
        return None
    segments = target.split(".")[2:]
    for segment in segments:
        if segment[:1].isupper():
            return segment
    return segments[-1] if segments else None


def stale_imports(root: Path) -> list[str]:
    names = declared_names(root)
    problems: list[str] = []
    for path in kotlin_files(root):
        if not is_test_source(path):
            continue
        text = path.read_text(encoding="utf-8", errors="replace")
        for match in IMPORT.finditer(text):
            name = imported_name(match.group(1))
            if name is None or name in GENERATED_NAMES or name in names:
                continue
            line = text.count("\n", 0, match.start()) + 1
            problems.append(f"{path.relative_to(root).as_posix()}:{line}: {match.group(1)} no longer exists")
    return problems


def changed_files(root: Path) -> list[str] | None:
    try:
        result = subprocess.run(
            ["git", "status", "--porcelain"], cwd=root, capture_output=True, text=True, timeout=30, check=False
        )
    except (OSError, subprocess.SubprocessError):
        return None
    if result.returncode != 0:
        return None
    return [line[3:].strip() for line in result.stdout.splitlines() if len(line) > 3]


def untested_changes(files: list[str]) -> list[str]:
    main = [f for f in files if "/src/main/" in f and f.endswith(".kt")]
    tests = [f for f in files if ("/src/test/" in f or "/src/androidTest/" in f) and f.endswith(".kt")]
    return main if main and not tests else []


def main(argv: list[str]) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--strict-changes", action="store_true")
    args = parser.parse_args(argv)
    root = args.root.resolve()
    problems = stale_imports(root)
    for problem in problems:
        print("[stale test]", problem)
    files = changed_files(root)
    untested = untested_changes(files) if files is not None else []
    for name in untested:
        print("[no test changed]", name)
    if files is None:
        print("changes: skipped, no Git repository here")
    failed = bool(problems) or (bool(untested) and args.strict_changes)
    print("TEST FRESHNESS: " + ("FAIL" if failed else "PASS"))
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
