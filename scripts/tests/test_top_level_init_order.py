import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DECL = re.compile(r"^(?:(?:private|internal|public)\s+)?(const\s+)?val\s+(\w+)\b(?![.<])(.*)$")
TOP = re.compile(r"^(?:@|private |internal |public |val |var |fun |class |object |data |enum |sealed |interface |typealias |const |/\*\*)")


def blank_strings(text):
    text = re.sub(r'"""[\s\S]*?"""', lambda m: "\n" * m.group(0).count("\n"), text)
    text = re.sub(r'"(?:\\.|[^"\\\n])*"', '""', text)
    return re.sub(r"//[^\n]*", "", text)


def early_reads(text):
    """Top-level vals whose initializer reads a top-level val declared further down (null at class init)."""
    lines = blank_strings(text).split("\n")
    decls = []
    for number, line in enumerate(lines):
        match = DECL.match(line)
        if match:
            decls.append((number, match.group(2), match.group(3), bool(match.group(1))))
    found = []
    for index, (number, name, rest, _const) in enumerate(decls):
        if "by lazy" in rest or rest.strip().startswith(":") and "=" not in rest and "get()" in lines[number + 1]:
            continue
        end = number + 1
        while end < len(lines) and not TOP.match(lines[end]):
            end += 1
        body = rest + "\n" + "\n".join(lines[number + 1:end])
        # const val is inlined by the compiler, so only plain vals can be read before they are set.
        later = {other for _line, other, _rest, const in decls[index + 1:] if not const}
        for other in later:
            if re.search(rf"\b{other}\b", body):
                found.append(f"{name} reads {other}")
    return found


class TopLevelInitOrderTests(unittest.TestCase):
    def test_no_top_level_val_reads_one_declared_below_it(self):
        offenders = []
        for path in ROOT.rglob("*.kt"):
            parts = path.relative_to(ROOT).parts
            if "build" in parts or "src" not in parts:
                continue
            for item in early_reads(path.read_text(encoding="utf-8")):
                offenders.append(f"{path.relative_to(ROOT)}: {item}")
        self.assertEqual([], offenders)

    def test_the_check_catches_the_patch_103_shape(self):
        bad = 'private val A: Map<String, Int> =\n    B.associateWith { 1 }\n\nprivate val B =\n    listOf("x")\n'
        self.assertEqual(["A reads B"], early_reads(bad))
        good = 'private val B =\n    listOf("x")\n\nprivate val A =\n    B.associateWith { 1 }\n'
        self.assertEqual([], early_reads(good))
        extension = 'private val A = B\n\nprivate val B = 1\n'.replace("private val B = 1", "private const val B = 1")
        self.assertEqual([], early_reads(extension))
        self.assertEqual([], early_reads("private val X = Item.A\n\nval Item.label: String get() = name\n"))


if __name__ == "__main__":
    unittest.main()
