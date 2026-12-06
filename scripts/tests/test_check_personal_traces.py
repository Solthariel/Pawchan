"""The privacy check must catch personal traces and secrets, and stay quiet on safe examples."""
from pathlib import Path
import importlib.util
import io
import shutil
import subprocess
import tempfile
import unittest
from contextlib import redirect_stdout
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[2]
SPEC = importlib.util.spec_from_file_location("check_personal_traces", ROOT / "scripts/check_personal_traces.py")
check = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(check)

NAME = "Zelda"
WIN = "C:" + "\\" + "Users" + "\\"


class ProjectCase(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.root = Path(temporary.name)

    def write(self, relative, text="", binary=False):
        path = self.root / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(text if binary else text.encode("utf-8"))
        return path

    def scan(self, environ=None, terms=None):
        return check.scan_tree(self.root, environ or {}, terms)

    def kinds(self, findings):
        return sorted({finding.kind for finding in findings})


class FilesAndSecretsTest(ProjectCase):
    def test_clean_project_passes(self):
        self.write("app/Main.kt", "fun main() = Unit\n")
        self.assertEqual([], self.scan())

    def test_keys_apks_logs_and_env_files_are_reported(self):
        for name in ("release.jks", "signing/upload.keystore", "app/release.apk", "run.log", ".env",
                     ".env.local", "local.properties", "other.p12"):
            self.write(name, "x")
        found = {finding.where for finding in self.scan() if finding.kind == "file"}
        self.assertEqual({"release.jks", "signing/upload.keystore", "app/release.apk", "run.log", ".env",
                          ".env.local", "local.properties", "other.p12"}, found)

    def test_public_test_certificates_are_allowed(self):
        for name in check.ALLOWED_FILES:
            self.write(name, "x")
        self.assertEqual([], self.scan())

    def test_tokens_and_private_keys_in_text_are_reported(self):
        self.write("a.txt", "token = ghp_" + "aB3dE5fG7hJ9kL1mN3pQ5rS7tU9vW1xY3zA5" + "\n")
        self.write("b.txt", "-----BEGIN " + "RSA PRIVATE KEY-----\n")
        details = {finding.detail for finding in self.scan() if finding.kind == "secret"}
        self.assertEqual({"GitHub token", "private key"}, details)

    def test_obvious_test_values_are_not_secrets(self):
        self.write("a.kt", 'val token = "github_pat_' + 'instrumentation_test_value_only"\n')
        self.write("b.kt", 'val token = "ghp_' + "a" * 36 + '"\n')
        self.write("c.kt", 'val key = "AKIA' + "0" * 16 + '"\n')
        self.assertEqual([], self.scan())

    def test_build_folders_and_binary_files_are_not_read(self):
        self.write("app/build/out.txt", WIN + NAME + "\\x")
        self.write("lib/libx.so", b"\0\0" + (WIN + NAME).encode(), binary=True)
        self.assertEqual([], self.scan())


class PathsAndPeopleTest(ProjectCase):
    def test_profile_folders_of_real_people_are_reported_on_every_system(self):
        self.write("a.py", WIN + NAME + "\\Downloads\n")
        self.write("b.py", "/Users/" + NAME + "/Documents\n")
        self.write("c.py", "open('/home/" + NAME + "/src')\n")
        found = [finding for finding in self.scan() if finding.kind == "path"]
        self.assertEqual(3, len(found))
        self.assertTrue(all(NAME not in str(finding) for finding in found), "names must be masked")

    def test_neutral_examples_are_not_reported(self):
        self.write("a.py", WIN + "User\\pwc\n" + WIN + "<name>\\x\n" + "%USERPROFILE%\\Downloads\n")
        self.write("b.md", "https://example.org/icons/home/outline.svg and /home/user/build\n")
        self.write("c.py", "/home/runner/work\n")
        self.assertEqual([], self.scan())

    def test_account_and_computer_name_of_this_machine_are_searched(self):
        self.write("notes.md", "Checked on " + NAME + " computer\n")
        found = self.scan({"USERNAME": NAME})
        self.assertEqual(["me"], self.kinds(found))
        self.assertNotIn(NAME, str(found[0]))
        self.assertEqual("notes.md:1", found[0].where)

    def test_whole_words_only_and_generic_or_short_names_are_ignored(self):
        self.write("notes.md", NAME + "ville and a user named root\n")
        self.assertEqual([], self.scan({"USERNAME": NAME, "USER": "root", "COMPUTERNAME": "ab"}))

    def test_extra_terms_come_from_the_environment_and_the_command_line(self):
        self.write("a.md", "model Phone-XY and device Tablet-9\n")
        found = self.scan({"PAWCHAN_PRIVACY_TERMS": "Phone-XY; Other-1"}, ["Tablet-9"])
        self.assertEqual(2, len(found))

    def test_term_list_drops_duplicates_and_generic_words(self):
        terms = check.personal_terms({"USERNAME": NAME, "USER": NAME.upper(), "COMPUTERNAME": "Admin"})
        self.assertEqual([NAME], terms)

    def test_folder_without_git_uses_gitignore_to_tell_local_files_from_leaks(self):
        self.write(".gitignore", "# local\nlocal.properties\n*.jks\n/secrets/\n")
        self.write("local.properties", "sdk.dir=x\n")
        self.write("app/release.jks", "x")
        self.write("secrets/a.pem", "x")
        self.write("other.keystore", "x")
        found = self.scan()
        self.assertEqual({"local.properties", "app/release.jks", "secrets/a.pem"},
                         {finding.where for finding in found if finding.kind == "note"})
        self.assertEqual(["other.keystore"], [finding.where for finding in found if finding.kind == "file"])

    def test_ignored_secret_files_on_disk_are_only_a_note(self):
        self.write(".gitignore", "local.properties\n")
        self.write("local.properties", "sdk.dir=x\n")
        subprocess.run(["git", "init", "-q", str(self.root)], check=True)
        found = self.scan()
        self.assertEqual(["note"], self.kinds(found))
        output = io.StringIO()
        with redirect_stdout(output):
            self.assertEqual(0, check.main(["--root", str(self.root)]))
        self.assertIn("PRIVACY CHECK: PASS", output.getvalue())


@unittest.skipUnless(shutil.which("git"), "git is required")
class HistoryTest(ProjectCase):
    def git(self, *args, email="12345+someone@users.noreply.github.com"):
        subprocess.run(
            ["git", "-C", str(self.root), "-c", "user.name=Someone", "-c", f"user.email={email}", *args],
            check=True, capture_output=True,
        )

    def commit(self, relative, text, email="12345+someone@users.noreply.github.com"):
        self.write(relative, text)
        self.git("add", "-A")
        self.git("commit", "-q", "-m", "change", email=email)

    def setUp(self):
        super().setUp()
        subprocess.run(["git", "init", "-q", str(self.root)], check=True)

    def test_clean_history_with_noreply_author_passes(self):
        self.commit("a.txt", "hello\n")
        self.assertEqual([], check.scan_history(self.root, {}))

    def test_personal_path_removed_later_is_still_found_in_history(self):
        self.commit("a.txt", WIN + NAME + "\\x\n")
        self.commit("a.txt", "clean\n")
        self.assertEqual([], self.scan())
        found = check.scan_history(self.root, {})
        self.assertEqual(1, len([finding for finding in found if "path" in finding.detail]))
        self.assertTrue(all(NAME not in str(finding) for finding in found))

    def test_real_author_e_mail_is_reported_without_printing_it_whole(self):
        self.commit("a.txt", "hello\n", email="zelda@mail.example")
        found = check.scan_history(self.root, {})
        self.assertEqual(1, len(found))
        self.assertNotIn("zelda@", str(found[0]))
        self.assertIn("mail.example", str(found[0]))

    def test_github_own_committer_for_web_edits_is_not_a_leak(self):
        self.commit("a.txt", "hello\n", email="noreply@github.com")
        self.assertEqual([], check.scan_history(self.root, {}))

    def test_term_in_old_commit_is_found_through_the_environment_name(self):
        self.commit("a.txt", "written on " + NAME + "\n")
        self.commit("a.txt", "rewritten\n")
        found = check.scan_history(self.root, {"USERNAME": NAME})
        self.assertEqual(1, len(found))

    def test_history_findings_warn_by_default_and_fail_when_strict(self):
        self.commit("a.txt", WIN + NAME + "\\x\n")
        self.commit("a.txt", "clean now\n")
        for arguments, code in ((["--history"], 0), (["--history", "--strict-history"], 1)):
            output = io.StringIO()
            with redirect_stdout(output):
                self.assertEqual(code, check.main(["--root", str(self.root), *arguments]))
            self.assertIn("[history]", output.getvalue())
            self.assertIn("PRIVACY CHECK: " + ("PASS" if code == 0 else "FAIL"), output.getvalue())

    def test_history_option_without_git_folder_is_skipped_not_failed(self):
        shutil.rmtree(self.root / ".git")
        output = io.StringIO()
        with redirect_stdout(output):
            self.assertEqual(0, check.main(["--root", str(self.root), "--history"]))
        self.assertIn("history: skipped", output.getvalue())


class ProjectFolderTest(ProjectCase):
    def test_script_copied_anywhere_does_not_flag_itself(self):
        shutil.copy(ROOT / "scripts/check_personal_traces.py", self.root / "check_personal_traces.py")
        self.assertEqual([], self.scan())

    def test_project_folder_is_found_from_a_subfolder_and_not_from_a_download_folder(self):
        self.write("settings.gradle.kts", "")
        self.write("app/src/Main.kt", "")
        outside = self.root / "app" / "src"
        with patch.object(check, "__file__", str(outside / "check_personal_traces.py")), \
                patch.object(check.Path, "cwd", return_value=outside):
            self.assertEqual(self.root.resolve(), check.find_project_root().resolve())
        other = Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, other, True)
        with patch.object(check, "__file__", str(other / "check_personal_traces.py")), \
                patch.object(check.Path, "cwd", return_value=other):
            self.assertIsNone(check.find_project_root())

    def test_run_outside_a_project_explains_instead_of_scanning_the_folder(self):
        output = io.StringIO()
        with patch.object(check, "find_project_root", return_value=None), redirect_stdout(output):
            self.assertEqual(2, check.main([]))
        self.assertIn("settings.gradle.kts", output.getvalue())


class RealProjectTest(unittest.TestCase):
    def test_the_project_itself_has_no_secrets_or_personal_paths(self):
        findings = [finding for finding in check.scan_tree(ROOT, {}) if finding.kind != "note"]
        self.assertEqual([], [str(finding) for finding in findings])


if __name__ == "__main__":
    unittest.main()
