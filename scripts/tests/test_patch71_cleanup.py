import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'app/src/main/kotlin/com/solthariel/pawchan'


def read(path):
    return path.read_text(encoding='utf-8')


class Patch71CleanupTest(unittest.TestCase):
    def test_exit_sections_are_built_without_a_member_reference_in_buildlist(self):
        text = read(APP / 'diagnostics/ExitReports.kt')
        self.assertNotIn('buildList', text)
        self.assertNotIn('let(::add)', text)
        self.assertIn('listOfNotNull(exitTraceSection(', text)

    def test_workspace_has_one_ready_flow_and_the_sweep_uses_it(self):
        controller = read(APP / 'workspace/WorkspaceController.kt')
        self.assertEqual(1, len(re.findall(r'val ready = mutableReady', controller)))
        self.assertNotIn('val loaded = mutableReady', controller)
        self.assertIn('workspace.ready.collectAsStateWithLifecycle', read(APP / 'navigation/DeadTabSweep.kt'))
        for path in APP.rglob('*.kt'):
            self.assertNotIn('workspace.loaded', read(path), path)

    def test_label_and_log_command_have_a_kotlin_test(self):
        test = read(ROOT / 'app/src/test/kotlin/com/solthariel/pawchan/diagnostics/CrashReportLabelTest.kt')
        for name in ('crashReportLabel', 'kindLabel', 'logcatCommand'):
            self.assertIn(name, test)


if __name__ == '__main__':
    unittest.main()
