"""The one-click release helper must never publish sources that differ from the verified ones."""
import json
import re
import shutil
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts"))
import release_kit as kit  # noqa: E402


def write(root, rel, text="x\n"):
    path = Path(root) / rel
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8", newline="\n")
    return path


def new_repo(root, files):
    root = Path(root)
    root.mkdir(parents=True, exist_ok=True)
    kit.git(root, "init", "-q", "-b", "master")
    kit.git(root, "config", "core.autocrlf", "false")
    for rel, text in files.items():
        write(root, rel, text)
    kit.git(root, "add", "-A")
    kit.git(root, "commit", "-q", "-m", "base")
    return root


@unittest.skipUnless(shutil.which("git"), "git is required")
class ReleaseKitTest(unittest.TestCase):
    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp(prefix="pawchan-kit-"))
        self.addCleanup(shutil.rmtree, self.tmp, True)

    def test_commit_identity_equals_the_publication_command(self):
        source = (ROOT / "update/publishing/tools/publication_command.py").read_text(encoding="utf-8")
        self.assertIn(f"NAME = '{kit.NAME}'", source)
        self.assertIn(f"EMAIL = '{kit.EMAIL}'", source)

    def test_scan_skips_build_output_reports_and_local_files(self):
        for rel in ("a.kt", "src/b.kt", "build/out.apk", "app/build/x", ".gradle/y", "check-reports/z.zip",
                    "release/release-notes.txt", "local.properties", "scripts/__pycache__/m.pyc", ".git/config"):
            write(self.tmp, rel)
        self.assertEqual(["a.kt", "src/b.kt"], kit.scan(self.tmp))

    def test_verify_finds_missing_changed_and_extra_files_and_ignores_the_kit_files(self):
        write(self.tmp, "a.kt", "one\n")
        write(self.tmp, "b/c.kt", "two\n")
        entries = kit.read_manifest(kit.make_manifest(self.tmp))
        self.assertEqual(([], [], []), kit.verify(self.tmp, entries))
        write(self.tmp, "a.kt", "changed\n")
        (self.tmp / "b/c.kt").unlink()
        write(self.tmp, "new.kt")
        for rel in kit.KIT_FILES:
            write(self.tmp, rel)
        self.assertEqual((["b/c.kt"], ["a.kt"], ["new.kt"]), kit.verify(self.tmp, entries))

    def test_the_manifest_never_lists_the_kit_files(self):
        for rel in (*kit.KIT_FILES, "a.kt"):
            write(self.tmp, rel)
        self.assertEqual(["a.kt"], sorted(kit.read_manifest(kit.make_manifest(self.tmp))))

    def test_sync_removes_stale_tracked_files_keeps_the_bot_feed_and_copies_changes(self):
        clone = new_repo(self.tmp / "clone", {
            "keep.kt": "old\n", "stale.kt": "gone\n", "same.kt": "same\n",
            "update/feed/history-v1.json": "{}\n",
        })
        project = self.tmp / "project"
        write(project, "keep.kt", "new\n")
        write(project, "same.kt", "same\n")
        write(project, "added/new.kt", "fresh\n")
        copied, removed = kit.sync(project, clone, ["keep.kt", "same.kt", "added/new.kt"])
        self.assertEqual((2, 1), (copied, removed))
        self.assertEqual("new\n", (clone / "keep.kt").read_text(encoding="utf-8"))
        self.assertFalse((clone / "stale.kt").exists())
        self.assertTrue((clone / "update/feed/history-v1.json").exists())
        self.assertEqual("fresh\n", (clone / "added/new.kt").read_text(encoding="utf-8"))

    def test_the_file_list_never_holds_the_bot_feed(self):
        files = kit.release_files(["a.kt", "update/feed/history-v1.json", "update/feed/changelogs/1.txt"])
        self.assertIn("a.kt", files)
        for rel in kit.KIT_FILES:
            self.assertIn(rel, files)
        self.assertEqual([], [f for f in files if f.startswith(kit.PROTECTED)])

    def test_sync_never_overwrites_the_bot_feed_even_when_the_list_names_it(self):
        clone = new_repo(self.tmp / "clone", {"update/feed/history-v1.json": "bot\n", "a.kt": "old\n"})
        project = self.tmp / "project"
        write(project, "update/feed/history-v1.json", "archive\n")
        write(project, "a.kt", "new\n")
        kit.sync(project, clone, ["a.kt", "update/feed/history-v1.json"])
        self.assertEqual("bot\n", (clone / "update/feed/history-v1.json").read_text(encoding="utf-8"))
        self.assertEqual("new\n", (clone / "a.kt").read_text(encoding="utf-8"))

    def test_a_changed_feed_stops_the_release_except_for_the_corrected_old_text(self):
        clone = new_repo(self.tmp / "clone", {
            "update/feed/history-v1.json": "{}\n", "update/feed/data-v1.json": "{}\n",
            f"update/feed/changelogs/{kit.OLD_NOTES_CODE}.txt": "old\n",
        })
        kit.git(clone, "update-ref", "refs/remotes/origin/master", "HEAD")
        kit.check_feed_untouched(clone)
        write(clone, "update/feed/history-v1.json", '{"a": 1}\n')
        write(clone, f"update/feed/changelogs/{kit.OLD_NOTES_CODE}.txt", "fixed\n")
        kit.check_feed_untouched(clone)
        write(clone, "update/feed/data-v1.json", '{"b": 2}\n')
        with self.assertRaises(kit.Stop) as stop:
            kit.check_feed_untouched(clone)
        self.assertIn("update/feed/data-v1.json", str(stop.exception))

    def test_a_whole_run_leaves_the_feed_of_github_as_it_is(self):
        bot_feed = {"update/feed/history-v1.json": "bot 56\n", "update/feed/data-v1.json": "bot data 56\n"}
        versions = json.dumps({"versions": [{"code": 56, "name": "0.1.55", "date": "04.12.2026"}]})
        origin_files = {"a.kt": "old\n", "update/publishing/versions.json": versions, **bot_feed}
        seed = new_repo(self.tmp / "seed", origin_files)
        origin = self.tmp / "origin.git"
        kit.git(self.tmp, "clone", "-q", "--bare", str(seed), str(origin))
        project = self.tmp / "project"
        for rel, text in {"a.kt": "new\n", "update/publishing/versions.json": versions,
                          "update/feed/history-v1.json": "archive 55\n", "update/feed/data-v1.json": "archive data 55\n"}.items():
            write(project, rel, text)
        manifest = kit.make_manifest(project)
        write(project, kit.MANIFEST, manifest)
        write(project, kit.NOTES, "notes\n")
        write(project, kit.TARGET, json.dumps({"version": "0.1.56", "code": 57, "base": "0.1.55", "commit": "Release"}))
        for rel in kit.KIT_FILES:
            write(project, rel)
        originals = (kit.REMOTE, kit.run_checks, kit.validate_notes)
        kit.REMOTE = origin.as_posix()
        kit.run_checks = lambda clone: None
        kit.validate_notes = lambda project, text: None
        self.addCleanup(lambda: [setattr(kit, n, v) for n, v in zip(("REMOTE", "run_checks", "validate_notes"), originals)])
        clone = self.tmp / "clone"
        self.assertEqual(0, kit.run(project, clone, publish_it=False))
        for rel, text in bot_feed.items():
            self.assertEqual(text, (clone / rel).read_text(encoding="utf-8"))
        changed = set(kit.git(clone, "diff", "--name-only", "origin/master", "HEAD").splitlines())
        self.assertIn("a.kt", changed)
        self.assertEqual([], [f for f in changed if f.startswith(kit.PROTECTED)])

    def test_commit_uses_the_release_author_and_skips_an_empty_commit(self):
        clone = new_repo(self.tmp / "clone", {"a.kt": "one\n"})
        write(clone, "a.kt", "two\n")
        self.assertTrue(kit.commit_sources(clone, ["a.kt"], "Change a"))
        self.assertEqual(f"{kit.NAME} <{kit.EMAIL}>", kit.git(clone, "show", "-s", "--format=%an <%ae>"))
        self.assertEqual(f"{kit.NAME} <{kit.EMAIL}>", kit.git(clone, "show", "-s", "--format=%cn <%ce>"))
        self.assertFalse(kit.commit_sources(clone, ["a.kt"], "Nothing"))

    def test_a_needed_file_that_git_ignores_stops_the_release(self):
        clone = new_repo(self.tmp / "clone", {".gitignore": "secret.kt\n", "a.kt": "one\n"})
        write(clone, "secret.kt", "needed\n")
        with self.assertRaises(kit.Stop) as stopped:
            kit.commit_sources(clone, ["a.kt", "secret.kt"], "Change")
        self.assertIn("secret.kt", str(stopped.exception))

    def test_only_the_notes_of_the_corrected_old_release_are_taken_into_the_feed(self):
        code = kit.OLD_NOTES_CODE
        def history(notes):
            return json.dumps({"schema": 1, "releases": [{"code": 60, "notes": "latest"}, {"code": code, "notes": notes}]},
                              ensure_ascii=False, indent=2) + "\n"
        project, clone = self.tmp / "project", self.tmp / "clone"
        write(project, f"update/feed/changelogs/{code}.txt", "fixed\n")
        write(project, "update/feed/history-v1.json", history("fixed"))
        write(clone, f"update/feed/changelogs/{code}.txt", "old\n")
        write(clone, "update/feed/history-v1.json", history("old").replace("latest", "bot-owned"))
        self.assertTrue(kit.refresh_old_notes(project, clone))
        data = json.loads((clone / "update/feed/history-v1.json").read_text(encoding="utf-8"))
        self.assertEqual(["bot-owned", "fixed"], [r["notes"] for r in data["releases"]])
        self.assertEqual("fixed\n", (clone / f"update/feed/changelogs/{code}.txt").read_text(encoding="utf-8"))
        self.assertFalse(kit.refresh_old_notes(project, clone))

    def test_a_feed_in_an_unexpected_format_is_left_alone(self):
        code = kit.OLD_NOTES_CODE
        project, clone = self.tmp / "project", self.tmp / "clone"
        write(project, f"update/feed/changelogs/{code}.txt", "same\n")
        write(project, "update/feed/history-v1.json",
              json.dumps({"schema": 1, "releases": [{"code": code, "notes": "fixed"}]}) + "\n")
        raw = json.dumps({"schema": 1, "releases": [{"code": code, "notes": "old"}]}) + "\n"
        write(clone, f"update/feed/changelogs/{code}.txt", "same\n")
        write(clone, "update/feed/history-v1.json", raw)
        kit.refresh_old_notes(project, clone)
        self.assertEqual(raw, (clone / "update/feed/history-v1.json").read_text(encoding="utf-8"))

    def test_request_pushed_needs_the_new_version_on_master_at_our_commit(self):
        versions = lambda name: json.dumps({"versions": [{"code": 1, "name": name}]}) + "\n"
        origin = self.tmp / "origin.git"
        kit.git(self.tmp, "init", "-q", "--bare", "-b", "master", str(origin))
        clone = new_repo(self.tmp / "clone", {"update/publishing/versions.json": versions("0.1.0")})
        kit.git(clone, "remote", "add", "origin", str(origin))
        kit.git(clone, "push", "-q", "origin", "master")
        target = {"version": "0.1.1"}
        self.assertFalse(kit.request_pushed(clone, target))
        write(clone, "update/publishing/versions.json", versions("0.1.1"))
        kit.commit_sources(clone, ["update/publishing/versions.json"], "Prepare")
        self.assertFalse(kit.request_pushed(clone, target), "committed but not pushed")
        kit.git(clone, "push", "-q", "origin", "master")
        self.assertTrue(kit.request_pushed(clone, target))

    def test_python_checks_run_without_the_release_identity(self):
        import os
        previous = os.environ.get("GIT_AUTHOR_EMAIL")
        os.environ["GIT_AUTHOR_EMAIL"] = "someone@example.org"
        try:
            self.assertFalse([key for key in kit.check_environment() if key.startswith("GIT_")])
            self.assertEqual(kit.EMAIL, kit.environment()["GIT_AUTHOR_EMAIL"])
        finally:
            if previous is None:
                os.environ.pop("GIT_AUTHOR_EMAIL")
            else:
                os.environ["GIT_AUTHOR_EMAIL"] = previous

    def test_the_notes_checker_of_the_project_is_used(self):
        good = "Изменения\n\n- Добавлено.\n"
        self.assertEqual(good, kit.validate_notes(ROOT, good))
        with self.assertRaises(kit.Stop):
            kit.validate_notes(ROOT, "Версия 0.1.56\nпросто текст без списка")

    def test_launcher_is_a_crlf_batch_file_that_runs_the_helper(self):
        raw = (ROOT / "Release-Pawchan.bat").read_bytes()
        self.assertNotIn(b"\n", raw.replace(b"\r\n", b""))
        self.assertRegex(raw.decode("ascii"), re.compile(r"python -B scripts\\release_kit\.py"))
        self.assertIn("chcp 65001", raw.decode("ascii"))

    def test_the_helper_never_force_pushes_or_rewrites_history(self):
        source = (ROOT / "scripts/release_kit.py").read_text(encoding="utf-8")
        for forbidden in ("--force", "push -f", "--amend", "filter-branch", "git\", \"push"):
            self.assertNotIn(forbidden, source)

    def test_the_run_takes_its_file_list_from_the_feed_free_helper(self):
        source = (ROOT / "scripts/release_kit.py").read_text(encoding="utf-8")
        self.assertIn("files = release_files(entries)", source)
        self.assertIn("check_feed_untouched(clone)", source)
        self.assertIn('"core.autocrlf=false"', source.split("def prepare_clone")[1].split("def latest_version")[0])


if __name__ == "__main__":
    unittest.main()
