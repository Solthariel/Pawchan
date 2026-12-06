"""Layout scope members must be used in the lambda that owns them (Kotlin DSL_SCOPE_VIOLATION).

BoxWithConstraints exposes maxWidth only to its own lambda, Row and Column expose weight, Box exposes
matchParentSize. Using them from a nested layout lambda is a compile error that only a real Gradle build reports,
so this guard looks for the pattern in the sources.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
NESTED_SCOPES = re.compile(r'\b(Column|Row|Box|Surface|LazyColumn|LazyRow|LazyVerticalGrid|Card)\s*([({])')
CONSTRAINTS = re.compile(r'\b(max|min)(Width|Height)\b')


def strip_noise(text):
    text = re.sub(r'/\*.*?\*/', lambda m: ' ' * len(m.group(0)), text, flags=re.S)
    text = re.sub(r'//[^\n]*', lambda m: ' ' * len(m.group(0)), text)
    return re.sub(r'"(?:\\.|[^"\\\n])*"', lambda m: '"' + ' ' * (len(m.group(0)) - 2) + '"', text)


def matching(text, start, open_char, close_char):
    depth = 0
    for index in range(start, len(text)):
        if text[index] == open_char:
            depth += 1
        elif text[index] == close_char:
            depth -= 1
            if depth == 0:
                return index
    return -1


def trailing_lambda(text, call_start):
    """Return the body range of the lambda that follows the call opened at call_start, or None."""
    if text[call_start] == '{':
        end = matching(text, call_start, '{', '}')
        return (call_start, end) if end > 0 else None
    close = matching(text, call_start, '(', ')')
    if close < 0:
        return None
    rest = re.match(r'\s*\{', text[close + 1:])
    if not rest:
        return None
    open_index = close + 1 + rest.end() - 1
    end = matching(text, open_index, '{', '}')
    return (open_index, end) if end > 0 else None


WEIGHT_OWNERS = {
    'Row', 'Column', 'Card', 'Button', 'TextButton', 'OutlinedButton', 'FilledTonalButton', 'ElevatedButton',
    'DropdownMenu', 'ModalBottomSheet',
}
LAYOUT_SCOPES = WEIGHT_OWNERS | {'Box', 'BoxWithConstraints', 'LazyColumn', 'LazyRow', 'LazyVerticalGrid'}
SCOPE_CALL = re.compile(r'\b([A-Z]\w*)\s*([({])')
OWNED_MEMBER = re.compile(r'\.(weight|matchParentSize)\(')


def scope_lambdas(text):
    found = []
    for call in SCOPE_CALL.finditer(text):
        if call.group(1) not in LAYOUT_SCOPES:
            continue
        body = trailing_lambda(text, call.end() - 1)
        if body:
            found.append((call.group(1), body[0], body[1]))
    return found


def member_violations(source):
    """weight outside Row/Column and matchParentSize outside Box, while an outer scope would have supplied it."""
    text = strip_noise(source)
    lambdas = scope_lambdas(text)
    found = []
    for use in OWNED_MEMBER.finditer(text):
        around = sorted((item for item in lambdas if item[1] < use.start() < item[2]), key=lambda i: i[2] - i[1])
        if not around:
            continue
        owners = WEIGHT_OWNERS if use.group(1) == 'weight' else {'Box', 'BoxWithConstraints'}
        if around[0][0] not in owners and any(item[0] in owners for item in around):
            found.append((text[:use.start()].count('\n') + 1, use.group(1)))
    return found


def violations(source):
    text = strip_noise(source)
    found = []
    for box in re.finditer(r'\bBoxWithConstraints\(', text):
        body = trailing_lambda(text, box.end() - 1)
        if not body:
            continue
        inner = text[body[0] + 1:body[1]]
        offset = body[0] + 1
        for nested in NESTED_SCOPES.finditer(inner):
            lambda_range = trailing_lambda(inner, nested.end() - 1)
            if not lambda_range:
                continue
            block = inner[lambda_range[0]:lambda_range[1]]
            for use in CONSTRAINTS.finditer(block):
                line = text[:offset + lambda_range[0] + use.start()].count('\n') + 1
                found.append((line, use.group(0)))
    return found


class ConstraintsScopeTests(unittest.TestCase):
    def test_the_checker_finds_the_known_bad_shape(self):
        bad = 'BoxWithConstraints(Modifier) {\n    Column {\n        Box(Modifier.height(maxWidth))\n    }\n}\n'
        self.assertEqual([(3, 'maxWidth')], violations(bad))

    def test_reading_the_value_first_is_accepted(self):
        good = 'BoxWithConstraints(Modifier) {\n    val width = maxWidth\n    Column {\n        Box(Modifier.height(width))\n    }\n}\n'
        self.assertEqual([], violations(good))

    def test_arguments_of_a_nested_call_are_not_its_lambda(self):
        ok = 'BoxWithConstraints(Modifier) {\n    Column(Modifier.height(maxWidth)) {\n        Text("x")\n    }\n}\n'
        self.assertEqual([], violations(ok))

    def test_weight_inside_a_box_nested_in_a_row_is_flagged(self):
        bad = 'Row(Modifier) {\n    Box(Modifier) {\n        Text(Modifier.weight(1f))\n    }\n}\n'
        self.assertEqual([(3, 'weight')], member_violations(bad))

    def test_weight_straight_in_a_row_or_in_a_column_inside_a_row_is_accepted(self):
        ok = 'Row(Modifier) {\n    Box(Modifier.weight(1f))\n    Column {\n        Text(Modifier.weight(1f))\n    }\n}\n'
        self.assertEqual([], member_violations(ok))

    def test_match_parent_size_belongs_to_box(self):
        bad = 'Box(Modifier) {\n    Column {\n        Spacer(Modifier.matchParentSize())\n    }\n}\n'
        self.assertEqual([(3, 'matchParentSize')], member_violations(bad))

    def test_no_source_uses_row_or_box_members_from_a_nested_scope(self):
        problems = []
        for path in ROOT.rglob('*.kt'):
            if any(part in ('build', '.gradle', '.kotlin') for part in path.parts):
                continue
            for line, name in member_violations(path.read_text(encoding='utf-8')):
                problems.append(f'{path.relative_to(ROOT)}:{line} {name}')
        self.assertEqual([], problems)

    def test_no_source_reads_constraints_inside_a_nested_layout_lambda(self):
        problems = []
        for path in ROOT.rglob('*.kt'):
            if any(part in ('build', '.gradle', '.kotlin') for part in path.parts):
                continue
            for line, name in violations(path.read_text(encoding='utf-8')):
                problems.append(f'{path.relative_to(ROOT)}:{line} {name}')
        self.assertEqual([], problems)


if __name__ == '__main__':
    unittest.main()
