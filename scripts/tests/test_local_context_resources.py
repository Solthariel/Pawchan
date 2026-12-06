"""Android Lint rejects Context.getString on LocalContext.current (stale after a configuration change).

The lint run is slow and happens last, so this guard catches the same mistake in the Python suite.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
BINDING = re.compile(r"\bval\s+(\w+)\s*=\s*LocalContext\.current\b")
SKIPPED = ("/build/", "/.gradle/", "/src/test/", "/src/androidTest/")


def functions(source):
    """Top-level functions as separate pieces, so a parameter named context elsewhere is not a binding."""
    starts = [m.start() for m in re.finditer(r"^(?:@\w+\s*\n)*(?:(?:private|internal|public|suspend|inline)\s+)*fun\s", source, re.M)]
    ends = starts[1:] + [len(source)]
    return [source[a:b] for a, b in zip(starts, ends)]


def misuse(piece):
    found = []
    for name in set(BINDING.findall(piece)):
        found += [m.start() for m in re.finditer(r"\b" + re.escape(name) + r"\.getString\(", piece)]
    found += [m.start() for m in re.finditer(r"LocalContext\.current\.getString\(", piece)]
    return found


def offenders():
    found = []
    for path in ROOT.rglob("*.kt"):
        text = path.as_posix()
        if any(part in text for part in SKIPPED):
            continue
        for piece in functions(path.read_text(encoding="utf-8")):
            if misuse(piece):
                found.append(path.relative_to(ROOT).as_posix())
    return found


class LocalContextResourcesTests(unittest.TestCase):
    def test_strings_come_from_resources_not_from_the_local_context(self):
        self.assertEqual([], offenders())

    def test_the_checker_finds_the_shape_lint_rejects(self):
        source = "@Composable\nfun A() {\n    val context = LocalContext.current\n    notify(context.getString(R.string.x))\n}\n"
        self.assertEqual(1, len([p for p in functions(source) if misuse(p)]))

    def test_a_plain_function_with_its_own_context_parameter_is_not_a_composable_binding(self):
        source = (
            "@Composable\nfun A() {\n    val context = LocalContext.current\n    use(context)\n}\n"
            "fun open(context: Context) {\n    context.getString(R.string.x)\n}\n"
        )
        self.assertEqual([], [p for p in functions(source) if misuse(p)])


if __name__ == "__main__":
    unittest.main()
