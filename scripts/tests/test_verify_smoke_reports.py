"""Full-device reports must be fresh, complete and consistent, not merely green Gradle."""
from pathlib import Path
import os
import sys
import tempfile
import unittest
import xml.etree.ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import verify_smoke_reports as verify


class SmokeReportTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.marker = self.root / 'start'
        self.marker.touch()
        for module in verify.MODULES:
            self.write_report(module)

    def write_report(self, module, status=None, device='phone', count=1):
        folder = self.root / module / 'build/outputs/androidTest-results/connected/debug'
        folder.mkdir(parents=True, exist_ok=True)
        root = ET.Element('testsuites', tests=str(count), failures='1' if status == 'failure' else '0',
                          errors='1' if status == 'error' else '0', skipped='1' if status == 'skipped' else '0')
        suite = ET.SubElement(root, 'testsuite', dict(root.attrib), name='example.Test')
        props = ET.SubElement(suite, 'properties')
        ET.SubElement(props, 'property', name='device', value=device)
        for number in range(count):
            case = ET.SubElement(suite, 'testcase', classname='example.Test', name=f'test{number}')
            if status and number == 0:
                ET.SubElement(case, status).text = 'AssumptionViolatedException' if status == 'failure' else 'reason'
        path = folder / 'TEST-phone.xml'
        ET.ElementTree(root).write(path, encoding='utf-8', xml_declaration=True)
        os.utime(path, ns=(self.marker.stat().st_mtime_ns + 1000000000,) * 2)
        return path

    def issues(self):
        return verify.check_all(self.root, self.marker.stat().st_mtime_ns)[1]

    def test_all_modules_with_fresh_success_and_consistent_device_pass(self):
        results, issues = verify.check_all(self.root, self.marker.stat().st_mtime_ns)
        self.assertEqual([], issues)
        self.assertEqual(len(verify.MODULES), len(results))

    def test_assumption_marked_failure_is_not_treated_as_success(self):
        self.write_report('app', 'failure')
        self.assertTrue(any('failure' in issue.lower() for issue in self.issues()))

    def test_failed_and_skipped_tests_block_pass(self):
        for status in ('failure', 'error', 'skipped'):
            with self.subTest(status=status):
                self.write_report('app', status)
                self.assertTrue(self.issues())

    def test_missing_empty_stale_and_broken_reports_block_pass(self):
        p = self.write_report('app')
        p.unlink()
        self.assertTrue(self.issues())
        p = self.write_report('app', count=0)
        self.assertTrue(self.issues())
        p = self.write_report('app')
        os.utime(p, ns=(self.marker.stat().st_mtime_ns - 1000000000,) * 2)
        self.assertTrue(self.issues())
        p.write_text('<broken', encoding='utf-8')
        os.utime(p, ns=(self.marker.stat().st_mtime_ns + 1000000000,) * 2)
        self.assertTrue(self.issues())

    def test_different_device_is_not_counted_as_same_run(self):
        self.write_report('app', device='other')
        self.assertTrue(any('device' in issue.lower() for issue in self.issues()))

    def test_inconsistent_xml_counts_block_pass(self):
        p = self.write_report('app')
        root = ET.parse(p).getroot()
        root.set('failures', '1')
        ET.ElementTree(root).write(p, encoding='utf-8', xml_declaration=True)
        os.utime(p, ns=(self.marker.stat().st_mtime_ns + 1000000000,) * 2)
        self.assertTrue(self.issues())


    def test_failure_report_names_the_failing_test_and_first_line(self):
        self.write_report('app', 'failure')
        issues = self.issues()
        self.assertTrue(any('example.Test#test0: failure (AssumptionViolatedException)' in i for i in issues), issues)


if __name__ == '__main__':
    unittest.main()
