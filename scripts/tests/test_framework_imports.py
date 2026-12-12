import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
SKIP = {"build", ".git", ".gradle", "check-reports"}
# Names that are easy to use without the import when a dialog is edited without a compiler at hand.
NAMES = (
    "TextAlign", "TextOverflow", "FontWeight", "FontStyle", "TextDecoration", "Arrangement", "Alignment",
    "RoundedCornerShape", "CircleShape", "MaterialTheme", "ContentScale", "KeyboardOptions", "ImeAction",
    "CompositionLocalProvider", "LaunchedEffect", "DisposableEffect", "SpanStyle", "AnnotatedString",
)


def strip(source):
    source = re.sub(r"/\*.*?\*/", "", source, flags=re.S)
    source = re.sub(r"//[^\n]*", "", source)
    return re.sub(r'"(\\.|[^"\\\n])*"', '""', source)


class FrameworkImportsTest(unittest.TestCase):
    def test_framework_names_used_without_a_qualifier_are_imported(self):
        """'Unresolved reference TextAlign' stopped a build once: the import was dropped when a title was edited."""
        missing = []
        for path in ROOT.rglob("*.kt"):
            relative = path.relative_to(ROOT)
            if not SKIP.isdisjoint(relative.parts):
                continue
            source = path.read_text(encoding="utf-8")
            code = strip(source)
            imports = set(re.findall(r"^import\s+[\w.]+\.(\w+)\s*$", source, re.M))
            aliases = set(re.findall(r"^import\s+[\w.]+\s+as\s+(\w+)\s*$", source, re.M))
            stars = re.search(r"^import\s+[\w.]+\.\*\s*$", source, re.M)
            body = re.sub(r"^import .*$", "", code, flags=re.M)
            for name in NAMES:
                declared = re.search(rf"\b(class|object|interface|typealias)\s+{name}\b", body)
                if re.search(rf"(?<![\w.]){name}\b", body) and name not in imports | aliases and not (declared or stars):
                    missing.append(f"{relative.as_posix()}: {name}")
        self.assertEqual([], missing)

    def test_state_delegates_import_get_and_set_value(self):
        """`val x by remember { }` does not compile without androidx.compose.runtime.getValue (setValue for var)."""
        missing = []
        for path in ROOT.rglob("*.kt"):
            relative = path.relative_to(ROOT)
            if not SKIP.isdisjoint(relative.parts):
                continue
            source = path.read_text(encoding="utf-8")
            body = re.sub(r"^import .*$", "", strip(source), flags=re.M)
            imports = set(re.findall(r"^import\s+[\w.]+\.(\w+)\s*$", source, re.M))
            if re.search(r"^import\s+[\w.]+\.\*\s*$", source, re.M):
                continue
            state = r"(remember|rememberSaveable|mutableStateOf|produceState|derivedStateOf|collectAs\w+|animate\w+AsState)"
            if re.search(rf"\b(val|var)\s+\w+\s+by\s+{state}\b", body) and "getValue" not in imports:
                missing.append(f"{relative.as_posix()}: getValue")
            if re.search(rf"\bvar\s+\w+\s+by\s+{state}\b", body) and "setValue" not in imports:
                missing.append(f"{relative.as_posix()}: setValue")
        self.assertEqual([], sorted(set(missing)))

    def test_the_rename_dialog_imports_text_align(self):
        source = (
            ROOT / "feature/composer/src/main/kotlin/com/solthariel/pawchan/composer/AttachmentRenameDialog.kt"
        ).read_text(encoding="utf-8")
        self.assertIn("import androidx.compose.ui.text.style.TextAlign", source)


if __name__ == "__main__":
    unittest.main()
