"""Shapes ktlint rejects that were shipped once without a local compile: caught here before Full-Check.

- standard:function-expression-body: a function whose block body is a single `return x`.
- standard:blank-line-before-declaration: a declaration glued to the closing brace of the previous one.
- standard:indent: the first line inside an open call or after `name =` must be indented deeper.
- standard:function-signature: a one-line expression body that fits next to the signature stays on that line.
"""

import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
SINGLE_RETURN = re.compile(r"\bfun [^\n{=]*\)(?:: [^\n{=]+)? \{\n\s*return [^\n]+\n\s*\}")
MAX_LINE = 140
SIGNATURE = re.compile(r"^\s*(?:(?:private|internal|override|suspend|inline|operator) )*fun [^\n]*\) ?(?::[^\n=]+)? =$")
GLUED = re.compile(r"\n[ \t]*\}\n([ \t]*)(?:@\w+|(?:private |internal |override )*fun )")


def kotlin_files():
    for path in sorted(ROOT.glob("**/*.kt")):
        posix = path.as_posix()
        if "/build/" not in posix and "/third-party/" not in posix:
            yield path


def indent(line):
    return len(line) - len(line.lstrip(" "))


def shallow_continuations(text):
    lines = text.split("\n")
    found = []
    for number, line in enumerate(lines[:-1], 1):
        stripped = line.rstrip()
        if not stripped or stripped.lstrip().startswith(("//", "*", "/*")):
            continue
        if not (stripped.endswith("(") or stripped.endswith(" =")):
            continue
        following = next((n for n in lines[number:] if n.strip()), None)
        if following is not None and not following.lstrip().startswith(")") and indent(following) <= indent(line):
            found.append(number + 1)
    return found


def wrapped_short_bodies(text):
    lines = text.split("\n")
    found = []
    for number, line in enumerate(lines[:-2], 1):
        if not SIGNATURE.match(line):
            continue
        body, after = lines[number], lines[number + 1]
        if body.strip().startswith('"""'):
            continue
        single = not after.strip() or indent(after) <= indent(line)
        if single and len(line.rstrip() + " " + body.strip()) <= MAX_LINE:
            found.append(number + 1)
    return found


def problems(path):
    text = path.read_text(encoding="utf-8")
    relative = path.relative_to(ROOT).as_posix()
    found = [f"{relative}: single-return block body" for _ in SINGLE_RETURN.finditer(text)]
    for match in GLUED.finditer(text):
        line = text.count("\n", 0, match.end(1))
        found.append(f"{relative}:{line}: no blank line before the declaration")
    found.extend(f"{relative}:{line}: shallow continuation" for line in shallow_continuations(text))
    found.extend(f"{relative}:{line}: body fits on the signature line" for line in wrapped_short_bodies(text))
    return found


class KtlintShapesTest(unittest.TestCase):
    def test_no_kotlin_file_has_a_shape_ktlint_rejects(self):
        found = [problem for path in kotlin_files() for problem in problems(path)]
        self.assertEqual([], found)

    def test_the_scanners_see_the_shapes_from_the_v62_ktlint_failure(self):
        body = "    private fun bounds(text: String): Rect {\n        return compose.node(text)\n    }\n"
        self.assertTrue(SINGLE_RETURN.search(body))
        glued = "class A {\n    fun a() {\n    }\n    @Test\n    fun b() {}\n}\n"
        self.assertTrue(GLUED.search(glued))
        shallow = "        val item =\n            image().copy(\n            source = x,\n        )\n"
        self.assertEqual([3], shallow_continuations(shallow))
        wrapped = "    private fun bounds(text: String): DpRect =\n        compose.node(text).bounds()\n\n    fun x() = 1\n"
        self.assertEqual([2], wrapped_short_bodies(wrapped))
        chain = "    private fun bounds(text: String): Rect =\n        compose\n            .node(text)\n            .bounds\n}\n"
        self.assertEqual([], wrapped_short_bodies(chain))
        fine = "        val item =\n            image().copy(\n                source = x,\n            )\n"
        self.assertEqual([], shallow_continuations(fine))


if __name__ == "__main__":
    unittest.main()
