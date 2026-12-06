"""Full-Check packs the reports of every run into <project>/check-reports, whatever the result."""

import datetime
import pathlib
import sys
import tempfile
import unittest
import zipfile

ROOT = pathlib.Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts"))

import pack_check_reports as packer  # noqa: E402

FAILED_XML = """<testsuite><testcase classname="a.MirrorTest" name="recovers">
<failure message="java.lang.AssertionError: expected 5">trace</failure></testcase>
<testcase classname="a.MirrorTest" name="passes"/></testsuite>"""


class PackCheckReportsTest(unittest.TestCase):
    def project(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        root = pathlib.Path(folder.name)
        (root / "settings.gradle.kts").write_text("")
        results = root / "data/network/build/test-results/test"
        results.mkdir(parents=True)
        (results / "TEST-a.xml").write_text(FAILED_XML)
        lint = root / "app/build/reports"
        lint.mkdir(parents=True)
        (lint / "lint-results-debug.txt").write_text("0 errors")
        device = root / "app/build/outputs/androidTest-results/connected/debug"
        device.mkdir(parents=True)
        (device / "TEST-phone.xml").write_text("<testsuite/>")
        (root / "app/build/intermediates").mkdir(parents=True)
        (root / "app/build/intermediates/huge.bin").write_text("not a report")
        return root

    def test_a_failed_run_packs_every_report_with_a_summary_of_failed_tests(self):
        root = self.project()
        log = root / "console.txt"
        log.write_text("BUILD FAILED")
        target = packer.pack(root, "FAIL", "local check", log)
        self.assertEqual(root / "check-reports", target.parent)
        self.assertTrue(target.name.startswith("Full-Check_") and target.name.endswith("_FAIL.zip"))
        with zipfile.ZipFile(target) as archive:
            names = set(archive.namelist())
            summary = archive.read("summary.txt").decode()
            self.assertEqual("BUILD FAILED", archive.read("console.log").decode())
        self.assertIn("data/network/build/test-results/test/TEST-a.xml", names)
        self.assertIn("app/build/reports/lint-results-debug.txt", names)
        self.assertIn("app/build/outputs/androidTest-results/connected/debug/TEST-phone.xml", names)
        self.assertNotIn("app/build/intermediates/huge.bin", names)
        self.assertIn("failed step: local check", summary)
        self.assertIn("failed tests: 1", summary)
        self.assertIn("data/network: a.MirrorTest > recovers: java.lang.AssertionError: expected 5", summary)

    def test_only_the_newest_runs_are_kept_and_old_zips_are_not_packed_again(self):
        root = self.project()
        start = datetime.datetime(2026, 12, 6, 16, 0, 0)
        for minute in range(4):
            packer.pack(root, "PASS", keep=3, now=start + datetime.timedelta(minutes=minute))
        kept = sorted(p.name for p in (root / "check-reports").glob("*.zip"))
        self.assertEqual(3, len(kept))
        self.assertTrue(kept[0].startswith("Full-Check_2026-12-06_16-01-00"))
        with zipfile.ZipFile(root / "check-reports" / kept[-1]) as archive:
            self.assertFalse(any(name.startswith("check-reports/") for name in archive.namelist()))

    def test_full_check_packs_reports_after_every_run_on_both_platforms(self):
        ps1 = (ROOT / "scripts/full-check.ps1").read_text(encoding="utf-8")
        finally_block = ps1[ps1.rindex("} finally {"):]
        self.assertIn("pack_check_reports.py", finally_block)
        # Windows PowerShell drops empty arguments, so values go as --name=value.
        self.assertIn('"--step=$step"', finally_block)
        sh = (ROOT / "scripts/full-check.sh").read_text(encoding="utf-8")
        self.assertIn("trap pack_reports EXIT", sh)

    def test_the_reports_folder_stays_out_of_git_the_clean_zip_and_the_privacy_scan(self):
        self.assertIn("check-reports/", (ROOT / ".gitignore").read_text(encoding="utf-8").splitlines())
        self.assertIn("--exclude=check-reports", (ROOT / "Clean-And-Zip.bat").read_bytes().decode("utf-8"))
        sys.path.insert(0, str(ROOT / "scripts"))
        import check_personal_traces

        self.assertIn("check-reports", check_personal_traces.SKIP_DIRS)


if __name__ == "__main__":
    unittest.main()
