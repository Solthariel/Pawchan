"""Kotlin treats a warning as an error here, so deprecated Android and Compose APIs must not reach the build."""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BUILD_DIRS = {"build", ".gradle", ".kotlin"}
TEST_DIRS = {"test", "androidTest"}
# Deprecated in the SDK the project compiles against: overriding them needs @Deprecated on the override.
DEPRECATED_CALLBACKS = ("onLowMemory",)
# Deprecated or removed APIs the project already avoids, with what to use instead. Applies to tests too.
DEPRECATED_API = {
    r"\bTRIM_MEMORY_[A-Z_]+": "compare the level against its numeric value (see memoryToKeep)",
    r"(?<![\w.])Divider\(": "HorizontalDivider",
    r"Icons\.(?:Filled|Default|Outlined|Rounded|Sharp|TwoTone)\."
    r"(?:ArrowBack|ArrowForward|KeyboardArrowLeft|KeyboardArrowRight|Send|List|Help|ExitToApp|Message|Sort|Reply)\b":
        "Icons.AutoMirrored",
    r"\brememberRipple\(": "ripple()",
    r"\bLocalClipboardManager\b": "LocalClipboard",
    r"(?<![\w.])ClickableText\(": "Text with LinkAnnotation",
    r"import androidx\.compose\.ui\.test\.junit4\.create(?:Android)?ComposeRule\b": "the .v2 package",
    r"\bonBackPressed\b": "BackHandler / OnBackPressedCallback",
    r"\bstartActivityForResult\b": "ActivityResultContracts",
    r"\bsystemUiVisibility\b|SYSTEM_UI_FLAG_": "WindowInsetsController / enableEdgeToEdge",
    r"resources\.getColor\(|\.getDrawable\(R\.": "ResourcesCompat or the Compose theme",
    r"\bAsyncTask\b": "coroutines",
    r"\bHandler\(\)": "Handler(Looper.getMainLooper())",
    r"(?<![\w.])Locale\([\"A-Za-z]": "Locale.forLanguageTag",
    r"\.(?:toLowerCase|toUpperCase|capitalize|decapitalize)\(\)": "lowercase() / uppercase() / replaceFirstChar",
    r"\bgetRunningTasks\b": "nothing: the API is gone",
    r"\bGlobalScope\b": "a lifecycle or application scope (AGENTS.md)",
}


def sources(*, include_tests):
    for path in ROOT.rglob("*.kt"):
        parts = set(path.relative_to(ROOT).parts)
        if BUILD_DIRS & parts or (not include_tests and TEST_DIRS & parts):
            continue
        yield path


def code_lines(path):
    for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        if not line.strip().startswith(("//", "*", "/*")):
            yield number, line


class DeprecatedApiTests(unittest.TestCase):
    def test_overrides_of_deprecated_callbacks_are_annotated(self):
        bad = []
        for path in sources(include_tests=False):
            lines = path.read_text(encoding="utf-8").splitlines()
            for number, line in enumerate(lines):
                if any(re.search(rf"override\s+fun\s+{name}\b", line) for name in DEPRECATED_CALLBACKS):
                    if not (number and lines[number - 1].strip().startswith("@Deprecated")):
                        bad.append(f"{path.relative_to(ROOT)}:{number + 1}")
        self.assertEqual([], bad, "add @Deprecated to these overrides (the build fails on the warning)")

    def test_deprecated_apis_are_not_used(self):
        bad = []
        for path in sources(include_tests=True):
            for number, line in code_lines(path):
                for pattern, instead in DEPRECATED_API.items():
                    if re.search(pattern, line):
                        bad.append(f"{path.relative_to(ROOT)}:{number} -> instead: {instead}")
        self.assertEqual([], bad, "deprecated API turns into a build error (warnings are errors)")


if __name__ == "__main__":
    unittest.main()
