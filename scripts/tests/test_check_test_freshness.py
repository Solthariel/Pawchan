import importlib.util
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[1] / "check_test_freshness.py"
spec = importlib.util.spec_from_file_location("check_test_freshness", SCRIPT)
freshness = importlib.util.module_from_spec(spec)
spec.loader.exec_module(freshness)


def write(root: Path, relative: str, text: str) -> None:
    path = root / relative
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8")


class StaleImportTests(unittest.TestCase):
    def project(self, main: str, test: str) -> Path:
        root = Path(tempfile.mkdtemp())
        self.addCleanup(lambda: __import__("shutil").rmtree(root, ignore_errors=True))
        write(root, "app/src/main/kotlin/a/Main.kt", main)
        write(root, "app/src/test/kotlin/a/MainTest.kt", test)
        return root

    def test_an_import_of_a_removed_class_is_reported(self):
        root = self.project("package x\nclass Present\n", "import com.solthariel.pawchan.x.Removed\n")
        problems = freshness.stale_imports(root)
        self.assertEqual(1, len(problems))
        self.assertIn("Removed no longer exists", problems[0])

    def test_existing_classes_functions_and_fun_interfaces_are_accepted(self):
        main = "package x\nclass Present\nfun helper() = Unit\nfun interface Sink { fun put() }\nobject Box { val item = 1 }\n"
        test = (
            "import com.solthariel.pawchan.x.Present\n"
            "import com.solthariel.pawchan.x.helper\n"
            "import com.solthariel.pawchan.x.Sink\n"
            "import com.solthariel.pawchan.x.Box.item\n"
        )
        self.assertEqual([], freshness.stale_imports(self.project(main, test)))

    def test_foreign_wildcard_and_generated_imports_are_ignored(self):
        test = (
            "import org.junit.Test\n"
            "import com.solthariel.pawchan.x.*\n"
            "import com.solthariel.pawchan.R\n"
            "import com.solthariel.pawchan.BuildConfig\n"
        )
        self.assertEqual([], freshness.stale_imports(self.project("package x\n", test)))

    def test_production_files_are_never_checked_for_stale_imports(self):
        root = self.project("import com.solthariel.pawchan.x.Gone\n", "")
        self.assertEqual([], freshness.stale_imports(root))

    def test_the_real_project_has_no_stale_test_imports(self):
        self.assertEqual([], freshness.stale_imports(SCRIPT.parents[1]))


class ChangeTests(unittest.TestCase):
    def test_production_change_without_a_test_is_flagged(self):
        files = ["app/src/main/kotlin/a/Main.kt", "README.md"]
        self.assertEqual(["app/src/main/kotlin/a/Main.kt"], freshness.untested_changes(files))

    def test_production_change_with_a_test_is_fine(self):
        files = ["app/src/main/kotlin/a/Main.kt", "app/src/test/kotlin/a/MainTest.kt"]
        self.assertEqual([], freshness.untested_changes(files))

    def test_a_device_test_counts_as_a_test(self):
        files = ["app/src/main/kotlin/a/Main.kt", "app/src/androidTest/kotlin/a/MainUiTest.kt"]
        self.assertEqual([], freshness.untested_changes(files))

    def test_documentation_only_changes_need_no_test(self):
        self.assertEqual([], freshness.untested_changes(["docs/README.md"]))


if __name__ == "__main__":
    unittest.main()
