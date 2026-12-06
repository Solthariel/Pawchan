#!/usr/bin/env python3
"""One-click release: check the sources, put them into a dedicated Git clone, commit and request the publication.

The publication itself stays the project's own command (update/publishing/tools/publication_command.py): it asks
for YES, prepares the six release files, pushes to master and GitHub Actions builds and signs the APK.
This helper only prepares what that command needs: a clean master clone that holds exactly the verified sources.
"""
import argparse
import hashlib
import json
import os
import shutil
import stat
import subprocess
import sys
import webbrowser
from pathlib import Path

PROJECT = Path(__file__).resolve().parents[1]
REMOTE = "https://github.com/Solthariel/Pawchan.git"
NAME = "Solthariel"
EMAIL = "339961350+Solthariel@users.noreply.github.com"
MANIFEST = "release/verified-sources.txt"
NOTES = "release/release-notes.txt"
TARGET = "release/release.json"
SKIP_DIRS = {".git", "build", ".gradle", ".kotlin", ".idea", ".cxx", "__pycache__", "check-reports", "release", "node_modules"}
SKIP_FILES = {"local.properties"}
KIT_FILES = ("Release-Pawchan.bat", "scripts/release_kit.py", "scripts/tests/test_release_kit.py")
# The publishing bot writes the update feed after every release; the clone's copy is the only valid one.
PROTECTED = ("update/feed/",)
OLD_NOTES_CODE = 52
PYTHON_SUITES = ("scripts/tests", "update/publishing/tests", "update/publishing/tools/tests")
PYTHON_SCRIPTS = ("scripts/check_personal_traces.py", "scripts/check_test_freshness.py")
ACTIONS_URL = "https://github.com/Solthariel/Pawchan/actions"
RELEASES_URL = "https://github.com/Solthariel/Pawchan/releases"


class Stop(Exception):
    """A reason to stop before anything irreversible happens."""


def say(text=""):
    print(text, flush=True)


def sha256(path):
    digest = hashlib.sha256()
    with open(path, "rb") as handle:
        for block in iter(lambda: handle.read(1 << 20), b""):
            digest.update(block)
    return digest.hexdigest()


def scan(root):
    """Relative POSIX paths of the files that belong to the project sources."""
    root = Path(root)
    found = []
    for directory, names, files in os.walk(root):
        names[:] = sorted(n for n in names if n not in SKIP_DIRS)
        for name in sorted(files):
            if name in SKIP_FILES or name.endswith(".pyc"):
                continue
            found.append((Path(directory) / name).relative_to(root).as_posix())
    return sorted(found)


def make_manifest(root):
    lines = [f"{sha256(Path(root) / rel)}  {rel}" for rel in scan(root) if rel not in KIT_FILES]
    return "\n".join(lines) + "\n"


def read_manifest(text):
    entries = {}
    for line in text.splitlines():
        if line.strip():
            digest, _, rel = line.partition("  ")
            entries[rel] = digest
    return entries


def verify(root, entries):
    """(missing, changed, extra): the folder must hold exactly the sources that passed Full-Check."""
    root = Path(root)
    missing = sorted(rel for rel in entries if not (root / rel).is_file())
    changed = sorted(rel for rel in entries if rel not in missing and sha256(root / rel) != entries[rel])
    known = set(entries) | set(KIT_FILES)
    extra = [rel for rel in scan(root) if rel not in known]
    return missing, changed, extra


def environment():
    value = os.environ.copy()
    value.update(GIT_AUTHOR_NAME=NAME, GIT_COMMITTER_NAME=NAME, GIT_AUTHOR_EMAIL=EMAIL, GIT_COMMITTER_EMAIL=EMAIL)
    value["PYTHONDONTWRITEBYTECODE"] = "1"
    for key in ("GIT_DIR", "GIT_WORK_TREE", "GIT_INDEX_FILE", "GIT_COMMON_DIR"):
        value.pop(key, None)
    return value


def check_environment():
    """Environment for the Python checks: no release identity, so tests that make their own commits stay honest."""
    value = os.environ.copy()
    value["PYTHONDONTWRITEBYTECODE"] = "1"
    for key in list(value):
        if key.startswith("GIT_"):
            value.pop(key)
    return value


def git(clone, *args, check=True):
    result = subprocess.run(
        ("git", "-c", "core.quotepath=off", *args), cwd=clone, env=environment(), check=False,
        stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace",
    )
    if check and result.returncode != 0:
        raise Stop(f"git {' '.join(args)} failed:\n{result.stdout.strip()}")
    return result.stdout.strip()


def tracked_files(clone):
    return [p for p in git(clone, "ls-files", "-z").split("\0") if p]


def prepare_clone(clone):
    clone = Path(clone)
    if not (clone / ".git").exists():
        if clone.exists() and any(clone.iterdir()):
            raise Stop(f"{clone} exists and is not a Git clone. Delete it or set PAWCHAN_RELEASE_DIR to another folder.")
        say(f"Клонирую репозиторий в {clone} (один раз, потом переиспользуется)...")
        clone.parent.mkdir(parents=True, exist_ok=True)
        done = subprocess.run(("git", "-c", "core.autocrlf=false", "-c", "core.longpaths=true", "clone", REMOTE, str(clone)), env=environment())
        if done.returncode != 0:
            raise Stop("git clone failed. Check the internet connection and the GitHub login.")
    for key, value in (("core.autocrlf", "false"), ("core.longpaths", "true"), ("core.safecrlf", "false")):
        git(clone, "config", key, value)
    url = git(clone, "remote", "get-url", "origin").removesuffix(".git").rstrip("/")
    if url != REMOTE.removesuffix(".git"):
        raise Stop(f"Unexpected origin {url}; refusing to continue.")
    git(clone, "fetch", "origin", "master")
    git(clone, "reset", "--hard")
    git(clone, "checkout", "-f", "-B", "master", "origin/master")
    git(clone, "clean", "-fd")


def latest_version(clone):
    versions = json.loads((Path(clone) / "update/publishing/versions.json").read_text(encoding="utf-8"))["versions"]
    return versions[-1]["name"], versions[-1]["code"]


def clear_readonly(path):
    os.chmod(path, os.stat(path).st_mode | stat.S_IWRITE)


def sync(project, clone, files):
    """Make the clone hold exactly `files` (plus the bot-owned feed). Returns (copied, removed)."""
    project, clone = Path(project), Path(clone)
    wanted = set(files)
    removed = 0
    for rel in tracked_files(clone):
        if rel not in wanted and not rel.startswith(PROTECTED):
            target = clone / rel
            if target.exists():
                clear_readonly(target)
                target.unlink()
            removed += 1
    copied = 0
    for rel in files:
        if rel.startswith(PROTECTED):
            continue
        source, target = project / rel, clone / rel
        if target.is_file() and target.stat().st_size == source.stat().st_size and sha256(target) == sha256(source):
            continue
        target.parent.mkdir(parents=True, exist_ok=True)
        if target.exists():
            clear_readonly(target)
        shutil.copyfile(source, target)
        copied += 1
    return copied, removed


def refresh_old_notes(project, clone):
    """Take the corrected text of one old release (written in the feed by an earlier patch) into the clone's feed.

    The feed itself belongs to the bot; only the notes of release OLD_NOTES_CODE are replaced, and only when the
    file format is the bot's own. Returns True when something changed. Never stops the release.
    """
    project, clone = Path(project), Path(clone)
    text_name = f"update/feed/changelogs/{OLD_NOTES_CODE}.txt"
    history_name = "update/feed/history-v1.json"
    changed = False
    try:
        source_text = (project / text_name).read_text(encoding="utf-8")
        target_text = clone / text_name
        if target_text.is_file() and target_text.read_text(encoding="utf-8") != source_text:
            target_text.write_text(source_text, encoding="utf-8", newline="\n")
            changed = True
        source = json.loads((project / history_name).read_text(encoding="utf-8"))
        wanted = next(r["notes"] for r in source["releases"] if r["code"] == OLD_NOTES_CODE)
        path = clone / history_name
        raw = path.read_text(encoding="utf-8")
        data = json.loads(raw)
        if json.dumps(data, ensure_ascii=False, indent=2) + "\n" != raw:
            say("Лента обновлений записана в неожиданном формате: правку старого текста пропускаю.")
            return changed
        entry = next(r for r in data["releases"] if r["code"] == OLD_NOTES_CODE)
        if entry["notes"] != wanted:
            entry["notes"] = wanted
            path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")
            changed = True
    except (OSError, ValueError, KeyError, StopIteration):
        say("Правку старого текста в ленте пропускаю: нужных записей нет.")
    return changed


def run_checks(clone):
    env = check_environment()
    for suite in PYTHON_SUITES:
        done = subprocess.run((sys.executable, "-B", "-m", "unittest", "discover", "-s", suite), cwd=clone, env=env,
                              stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace")
        if done.returncode != 0:
            raise Stop(f"Python tests failed in {suite}:\n{done.stdout[-3000:]}")
        say(f"  {suite}: OK")
    for script in PYTHON_SCRIPTS:
        done = subprocess.run((sys.executable, "-B", script), cwd=clone, env=env,
                              stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace")
        if done.returncode != 0:
            raise Stop(f"{script} failed:\n{done.stdout[-3000:]}")
        say(f"  {script}: OK")


def commit_sources(clone, files, title):
    git(clone, "add", "-A")
    missing = sorted(set(files) - set(tracked_files(clone)))
    if missing:
        raise Stop("Git ignores files the project needs (check .gitignore):\n" + "\n".join(missing[:20]))
    if not git(clone, "diff", "--cached", "--name-only"):
        return False
    git(clone, "commit", "-m", title)
    expected = f"{NAME} <{EMAIL}>"
    for fmt in ("%an <%ae>", "%cn <%ce>"):
        if git(clone, "show", "-s", "--format=" + fmt) != expected:
            raise Stop("Unexpected commit author; nothing was pushed.")
    return True


def validate_notes(project, notes_text):
    sys.path.insert(0, str(Path(project) / "update/publishing/tools"))
    try:
        from release_notes_format import explicit_sections, validate_notes as check
    except ImportError as error:
        raise Stop(f"Cannot load the notes checker: {error}") from error
    finally:
        sys.path.pop(0)
    try:
        return check(explicit_sections(notes_text.strip()))
    except ValueError as error:
        raise Stop(f"release/release-notes.txt is not valid: {error}") from error


def publish(clone, notes_path):
    command = (sys.executable, "-B", "update/publishing/tools/publication_command.py", "--change", "patch", "--notes", str(notes_path))
    return subprocess.call(command, cwd=clone, env=environment())


def request_pushed(clone, target):
    """The release request is public only when master on GitHub is exactly our commit with the new version."""
    if latest_version(clone)[0] != target["version"]:
        return False
    remote = git(clone, "ls-remote", "origin", "refs/heads/master").split()
    return bool(remote) and remote[0] == git(clone, "rev-parse", "HEAD")


def release_files(entries):
    """Files that go into the clone: the verified sources and the kit, never the bot-owned update feed."""
    return sorted(f for f in set(entries) | set(KIT_FILES) if not f.startswith(PROTECTED))


def check_feed_untouched(clone):
    """The feed on GitHub belongs to the bot. Only the one corrected old text may differ from origin/master."""
    changed = {p for p in git(clone, "diff", "--name-only", "origin/master", "--", *PROTECTED).splitlines() if p}
    allowed = {f"update/feed/changelogs/{OLD_NOTES_CODE}.txt", "update/feed/history-v1.json"}
    if changed - allowed:
        raise Stop("Лента обновлений на GitHub принадлежит боту, а набор её изменил:\n"
                   + "\n".join(sorted(changed - allowed)[:10]))


def run(project, clone, publish_it=True):
    project = Path(project)
    target = json.loads((project / TARGET).read_text(encoding="utf-8"))
    say(f"Выпуск Pawchan {target['version']} (versionCode {target['code']})")
    say("1/6 Проверяю, что папка совпадает с исходниками, прошедшими Full-Check...")
    entries = read_manifest((project / MANIFEST).read_text(encoding="utf-8"))
    missing, changed, extra = verify(project, entries)
    if missing or changed:
        raise Stop("Папка отличается от проверенной версии. Распакуй архив заново в чистую папку.\n"
                   + "\n".join([f"  нет файла: {m}" for m in missing[:10]] + [f"  изменён: {c}" for c in changed[:10]]))
    if extra:
        say(f"  Лишних файлов вне проверенного набора: {len(extra)}. В выпуск они не попадут.")
    notes_text = (project / NOTES).read_text(encoding="utf-8")
    validate_notes(project, notes_text)
    say(f"  OK: {len(entries)} файлов совпали. Описание выпуска корректно.")
    say(f"2/6 Готовлю чистую рабочую копию GitHub: {clone}")
    prepare_clone(clone)
    now = latest_version(clone)
    if now[0] == target["version"]:
        raise Stop(f"Версия {target['version']} уже отправлена в GitHub. Смотри {ACTIONS_URL}")
    if now[0] != target["base"]:
        raise Stop(f"На GitHub последняя версия {now[0]}, а набор рассчитан на {target['base']} -> {target['version']}.")
    files = release_files(entries)
    say("3/6 Копирую проверенные исходники в рабочую копию...")
    copied, removed = sync(project, clone, files)
    refresh_old_notes(project, clone)
    check_feed_untouched(clone)
    say(f"  Скопировано файлов: {copied}, удалено: {removed}.")
    say("4/6 Прогоняю проверки Python в рабочей копии...")
    run_checks(clone)
    say("5/6 Сохраняю исходники коммитом...")
    made = commit_sources(clone, files, target["commit"])
    say("  Коммит создан." if made else "  Исходники уже на GitHub, отдельный коммит не нужен.")
    if not publish_it:
        say("Остановился перед отправкой (--no-publish).")
        return 0
    say("6/6 Отправляю запрос на выпуск. Ниже будет версия и вопрос YES: ответь YES и нажми Enter.")
    say("")
    if publish(clone, (project / NOTES).resolve()) != 0:
        raise Stop("Выпуск остановлен командой публикации. Прочитай сообщение выше; ничего не публиковалось.")
    if not request_pushed(clone, target):
        raise Stop("Запрос не отправлен (ответ был не YES или отправка не дошла до GitHub). Можно запустить файл снова.")
    say("")
    say("Запрос отправлен. GitHub соберёт и подпишет APK, это занимает около получаса.")
    say(f"Ход сборки: {ACTIONS_URL}")
    say(f"Готовый релиз появится здесь: {RELEASES_URL}")
    try:
        webbrowser.open(ACTIONS_URL)
    except Exception:  # a missing browser must not turn a pushed release into an error
        pass
    return 0


def main():
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--make-manifest", action="store_true", help="write release/verified-sources.txt for this folder")
    parser.add_argument("--verify-only", action="store_true", help="only compare the folder with the manifest")
    parser.add_argument("--no-publish", action="store_true", help="stop before the publication command")
    args = parser.parse_args()
    if args.make_manifest:
        (PROJECT / MANIFEST).parent.mkdir(exist_ok=True)
        (PROJECT / MANIFEST).write_text(make_manifest(PROJECT), encoding="utf-8", newline="\n")
        say(f"Записал {MANIFEST}")
        return 0
    clone = Path(os.environ.get("PAWCHAN_RELEASE_DIR") or Path.home() / "Pawchan-release")
    try:
        if args.verify_only:
            entries = read_manifest((PROJECT / MANIFEST).read_text(encoding="utf-8"))
            missing, changed, extra = verify(PROJECT, entries)
            say(f"missing={len(missing)} changed={len(changed)} extra={len(extra)}")
            return 1 if missing or changed else 0
        return run(PROJECT, clone, publish_it=not args.no_publish)
    except Stop as stop:
        say("")
        say("ОСТАНОВЛЕНО: " + str(stop))
        return 1
    except KeyboardInterrupt:
        say("\nОтменено.")
        return 1


if __name__ == "__main__":
    sys.exit(main())
