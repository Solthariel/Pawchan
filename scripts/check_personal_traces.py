"""Finds personal traces and secrets before the project is zipped, pushed or published.

What it looks for:
  files    keys, keystores, APK/AAB, logs, local.properties and .env files that must not ship;
  secrets  private keys and well-known token formats inside text files;
  paths    profile folders of a real person (C:\\Users\\<name>, /Users/<name>, /home/<name>);
  me       the account and computer name of the machine that runs the check, plus the terms from
           PAWCHAN_PRIVACY_TERMS (comma separated, for example a phone model) and --term.
With --history the same rules are applied to every line ever added in Git, and every author or
committer e-mail that is not a GitHub noreply address is reported. Old history cannot be fixed by
editing files, so these findings are warnings; --strict-history makes them fail the check.

Matches are masked in the output (first letter and stars), so the log can be shared safely.
Exit code: 0 clean, 1 something found.
"""
from __future__ import annotations

import argparse
import fnmatch
import os
import re
import subprocess
import sys
from pathlib import Path
from typing import NamedTuple

SKIP_DIRS = {".git", "build", ".gradle", ".kotlin", ".idea", "__pycache__", ".cxx", "node_modules", "check-reports"}
SELF_NAMES = {"check_personal_traces.py", "test_check_personal_traces.py"}
FORBIDDEN_SUFFIXES = {".jks", ".keystore", ".pfx", ".pem", ".p12", ".apk", ".aab", ".hprof", ".log"}
FORBIDDEN_NAMES = {"local.properties", "key.properties", "keystore.properties"}
# Public synthetic TLS fixtures used by :data:network:test (see .gitignore).
ALLOWED_FILES = {
    "data/network/src/test/resources/proxy-test.p12",
    "data/network/src/test/resources/proxy-host-test.p12",
    "data/network/src/test/resources/proxy-wrong-host-test.p12",
}
PROFILE_NAMES_OK = {
    "user", "users", "public", "default", "example", "name", "username", "you", "yourname",
    "runner", "ubuntu", "build", "buildbot", "vsts",
}
GENERIC_TERMS = {
    "user", "admin", "administrator", "root", "runner", "ubuntu", "default", "public", "test",
    "android", "build", "dev", "work", "home", "pawchan", "solthariel", "localhost", "guest",
    "system", "github", "actions",
}
NOREPLY = ("@users.noreply.github.com",)
GITHUB_OWN = {"noreply@github.com"}  # committer GitHub itself writes for web edits and merges
BINARY_PROBE = 8192

SECRET_PATTERNS = {
    "private key": re.compile(r"-----BEGIN [A-Z ]*PRIVATE KEY-----"),
    "AWS key": re.compile(r"AKIA[0-9A-Z]{16}"),
    "GitHub token": re.compile(r"\b(?:ghp|gho|ghs|ghu)_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{30,}"),
    "Slack token": re.compile(r"xox[baprs]-[A-Za-z0-9-]{10,}"),
    "Google API key": re.compile(r"AIza[0-9A-Za-z_-]{30,}"),
    "API secret key": re.compile(r"\bsk-[A-Za-z0-9]{32,}"),
    "JWT": re.compile(r"eyJ[A-Za-z0-9_-]{20,}\.[A-Za-z0-9_-]{20,}\.[A-Za-z0-9_-]{10,}"),
}
PLACEHOLDER = re.compile(r"test|fake|dummy|example|sample|placeholder|value_only|redacted|xxxx|0000", re.I)
MIN_DISTINCT = 8  # a real token is random; "aaaa..." or "0123" repeats are placeholders
PATH_PATTERNS = {
    "Windows profile": re.compile(r"(?<![A-Za-z0-9_])[A-Za-z]:[\\/]+Users[\\/]+([^\\/\s\"'<>%$:*?|]+)", re.I),
    "macOS profile": re.compile(r"(?<![\w.:/-])/" + "Users" + r"/([^/\s\"'<>]+)"),
    "Linux profile": re.compile(r"(?<![\w.:/-])/" + "home" + r"/([^/\s\"'<>]+)"),
}


class Finding(NamedTuple):
    kind: str
    where: str
    detail: str

    def __str__(self) -> str:
        return f"[{self.kind}] {self.where}: {self.detail}"


def mask(text: str) -> str:
    return text[:1] + "*" * max(len(text) - 1, 2)


def personal_terms(environ: dict[str, str], extra: list[str] | None = None) -> list[str]:
    raw = [environ.get(key, "") for key in ("USERNAME", "USER", "LOGNAME", "COMPUTERNAME", "HOSTNAME")]
    for source in [environ.get("PAWCHAN_PRIVACY_TERMS", "")] + list(extra or []):
        raw.extend(re.split(r"[;,]", source))
    terms: list[str] = []
    for item in raw:
        term = item.strip()
        if len(term) >= 3 and term.lower() not in GENERIC_TERMS and term.lower() not in {t.lower() for t in terms}:
            terms.append(term)
    return terms


def term_regexes(terms: list[str]) -> list[tuple[str, re.Pattern[str]]]:
    return [
        (term, re.compile(r"(?<![A-Za-z0-9_])" + re.escape(term) + r"(?![A-Za-z0-9_])", re.I))
        for term in terms
    ]


def placeholder(token: str) -> bool:
    """Test values like github_pat_instrumentation_test_value_only are not secrets."""
    return bool(PLACEHOLDER.search(token)) or len(set(token)) < MIN_DISTINCT


def scan_line(line: str, where: str, patterns: list[tuple[str, re.Pattern[str]]]) -> list[Finding]:
    found: list[Finding] = []
    for label, pattern in SECRET_PATTERNS.items():
        for match in pattern.finditer(line):
            if label == "private key" or not placeholder(match.group(0)):
                found.append(Finding("secret", where, label))
                break
    for label, pattern in PATH_PATTERNS.items():
        for match in pattern.finditer(line):
            if match.group(1).lower() not in PROFILE_NAMES_OK:
                found.append(Finding("path", where, f"{label} of {mask(match.group(1))}"))
    for term, pattern in patterns:
        if pattern.search(line):
            found.append(Finding("me", where, f"mentions {mask(term)}"))
    return found


def disk_files(root: Path) -> list[Path]:
    found: list[Path] = []
    for folder, dirs, files in os.walk(root):
        dirs[:] = [name for name in dirs if name not in SKIP_DIRS]
        found.extend(Path(folder) / name for name in files)
    return sorted(found)


def project_files(root: Path) -> list[Path]:
    git = subprocess.run(
        ["git", "-C", str(root), "ls-files", "-z", "--cached", "--others", "--exclude-standard"],
        capture_output=True,
        check=False,
    )
    if git.returncode == 0 and git.stdout:
        names = [name for name in git.stdout.decode("utf-8", "replace").split("\0") if name]
        return sorted(root / name for name in names if (root / name).is_file())
    return disk_files(root)


def forbidden_file(relative: str) -> str | None:
    if relative in ALLOWED_FILES:
        return None
    name = relative.rsplit("/", 1)[-1]
    lower = name.lower()
    if lower in FORBIDDEN_NAMES or lower == ".env" or lower.startswith(".env."):
        return "must not be in the project"
    if any(lower.endswith(suffix) for suffix in FORBIDDEN_SUFFIXES):
        return "file type that must not ship"
    return None


def ignore_patterns(root: Path) -> list[str]:
    ignore = root / ".gitignore"
    if not ignore.is_file():
        return []
    lines = [line.strip() for line in ignore.read_text(encoding="utf-8", errors="replace").splitlines()]
    return [line for line in lines if line and not line.startswith(("#", "!"))]


def gitignored(relative: str, patterns: list[str]) -> bool:
    for pattern in patterns:
        anchored = pattern.startswith("/")
        core = pattern.strip("/")
        if anchored or "/" in core:
            if fnmatch.fnmatch(relative, core) or relative.startswith(core + "/"):
                return True
        elif any(fnmatch.fnmatch(part, core) for part in relative.split("/")):
            return True
    return False


IGNORED_NOTE = "ignored by Git, but a manual zip of the folder would include it"


def scan_tree(root: Path, environ: dict[str, str], extra_terms: list[str] | None = None) -> list[Finding]:
    patterns = term_regexes(personal_terms(environ, extra_terms))
    findings: list[Finding] = []
    listed = project_files(root)
    patterns_ignored = ignore_patterns(root)
    for path in listed:
        relative = path.relative_to(root).as_posix()
        if SKIP_DIRS.intersection(relative.split("/")[:-1]):
            continue
        problem = forbidden_file(relative)
        if problem:
            if gitignored(relative, patterns_ignored):
                findings.append(Finding("note", relative, IGNORED_NOTE))
            else:
                findings.append(Finding("file", relative, problem))
            continue
        if path.name in SELF_NAMES:
            continue
        data = path.read_bytes()
        if b"\0" in data[:BINARY_PROBE]:
            continue
        for number, line in enumerate(data.decode("utf-8", "replace").splitlines(), 1):
            findings.extend(scan_line(line, f"{relative}:{number}", patterns))
    known = set(listed)
    for path in disk_files(root):
        relative = path.relative_to(root).as_posix()
        if path not in known and forbidden_file(relative):
            findings.append(Finding("note", relative, IGNORED_NOTE))
    return findings


def git_lines(root: Path, *args: str):
    with subprocess.Popen(
        ["git", "-C", str(root), *args],
        stdout=subprocess.PIPE,
        stderr=subprocess.DEVNULL,
    ) as process:
        assert process.stdout is not None
        for raw in process.stdout:
            yield raw.decode("utf-8", "replace").rstrip("\n")


def scan_history(root: Path, environ: dict[str, str], extra_terms: list[str] | None = None) -> list[Finding]:
    patterns = term_regexes(personal_terms(environ, extra_terms))
    findings: list[Finding] = []
    identities = set(git_lines(root, "log", "--all", "--format=%an <%ae>%n%cn <%ce>"))
    for identity in sorted(identities):
        email = identity[identity.rfind("<") + 1 : identity.rfind(">")].lower()
        bot = email.endswith("[bot]@users.noreply.github.com")
        if email and not email.endswith(NOREPLY) and email not in GITHUB_OWN and not bot:
            findings.append(Finding("history", "commit author", f"e-mail {mask(email.split('@')[0])}@{email.split('@')[-1]}"))
        for term, pattern in patterns:
            if pattern.search(identity):
                findings.append(Finding("history", "commit author", f"name contains {mask(term)}"))
    commit, path, seen = "", "", set()
    for line in git_lines(root, "log", "--all", "-p", "-U0", "--no-color", "--diff-filter=AM", "--format=commit %h"):
        if line.startswith("commit "):
            commit = line[7:]
        elif line.startswith("+++ b/"):
            path = line[6:]
        elif line.startswith("+") and not line.startswith("+++") and path.rsplit("/", 1)[-1] not in SELF_NAMES:
            for found in scan_line(line[1:], f"{commit} {path}", patterns):
                key = (found.kind, path, found.detail)
                if key not in seen:
                    seen.add(key)
                    findings.append(Finding("history", found.where, f"{found.kind}: {found.detail}"))
    return findings


def find_project_root() -> Path | None:
    """The nearest folder with settings.gradle.kts, looking up from the current folder, then from this file."""
    for start in (Path.cwd(), Path(__file__).resolve().parent):
        for folder in (start, *start.parents):
            if (folder / "settings.gradle.kts").is_file():
                return folder
    return None


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--root", type=Path, help="project folder; by default the one with settings.gradle.kts")
    parser.add_argument("--history", action="store_true", help="also scan every line added in Git history")
    parser.add_argument("--strict-history", action="store_true", help="history findings fail the check")
    parser.add_argument("--term", action="append", default=[], help="extra word that must not appear")
    args = parser.parse_args(argv)
    for stream in (sys.stdout, sys.stderr):
        if hasattr(stream, "reconfigure"):
            stream.reconfigure(encoding="utf-8", errors="replace")
    root = args.root or find_project_root()
    if root is None:
        print("There is no settings.gradle.kts here or above. Open the project folder first, or pass --root <folder>.")
        return 2
    print(f"project folder: {root}")
    environ = dict(os.environ)
    findings = scan_tree(root, environ, args.term)
    if args.history:
        if (root / ".git").exists():
            findings += scan_history(root, environ, args.term)
        else:
            print("history: skipped, there is no .git folder here. Run this in your repository clone.")
    for finding in findings:
        print(finding)
    warnings = {"note"} if args.strict_history else {"note", "history"}
    failures = [finding for finding in findings if finding.kind not in warnings]
    names = len(personal_terms(environ, args.term))
    print(f"checked with {names} personal term(s) from this computer and PAWCHAN_PRIVACY_TERMS")
    old = sum(1 for finding in findings if finding.kind == "history")
    if old and not failures:
        print(f"history: {old} warning(s). Old commits still contain it; see docs/DEVELOPMENT.md on how to clean it.")
    print("PRIVACY CHECK: " + ("FAIL" if failures else "PASS"))
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
