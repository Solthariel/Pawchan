"""Detekt budgets that only a full Gradle run reports: parameter count, file name, method length, spread.

LongParameterList: a function with 7 or more parameters or a constructor with 8 or more fails the build
(detekt.yml sets 7/8 and Detekt reports at the threshold). MatchingDeclarationName: when a file starts with a
single class, object or interface, the file must carry its name, even if functions follow it. A typealias does
not count, and a file that starts with a function is not checked.

LongMethod: the body of a function (braces included, blank and comment lines excluded) stays under 61 lines.
SpreadOperator: production code does not spread an array into a call (`*items`); it copies the array.
TooManyFunctions: a production file declares at most 11 functions at the top level (detekt.yml sets 12 and Detekt
reports at the threshold); private and extension functions count too. A helper that would be the twelfth moves to
another file or into the function that needs it.

The same checks run here on every production and test source, so these failures cannot reach a build again.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
FUNCTION_THRESHOLD = 7
CONSTRUCTOR_THRESHOLD = 8
SOURCE_SETS = ('/src/main/', '/src/test/', '/src/benchmark/')
METHOD_THRESHOLD = 61
FILE_FUNCTION_THRESHOLD = 12
IGNORED_NUMBERS = (-1.0, 0.0, 1.0, 2.0)
NUMBER = re.compile(r'(?<![\w.])(-?)(0[xX][0-9a-fA-F_]+[uUL]*|\d[\d_]*(?:\.\d[\d_]*)?(?:[eE][+-]?\d+)?[fFL]?)(?!\w)')
CHAR_LITERAL = re.compile(r"'(?:\\.|[^'\\])'")
NAMED_ARGUMENT = re.compile(r'\s*\w+\s*=(?!=)')
DEFAULT_PARAMETER = re.compile(r'\s*(?:(?:private|internal|public|override|vararg)\s+)*(?:val\s+|var\s+)?\w+\s*:[^=]*=(?!=)')
SPREAD = re.compile(r'[(,]\s*\*[A-Za-z_(]')
FUN_NAME = re.compile(r'\bfun\s+(?:<[^>]*>\s*)?(?:[\w.<>?, ]+\.)?(\w+)\s*\(')
BODY_START = re.compile(r'\s*(?::\s*[^={;]+?)?\s*(\{|=)', re.S)

FUNCTION = re.compile(
    r'(?m)^[ \t]*(?:@\w+(?:\([^)\n]*\))?\s+)*((?:\w+\s+)*?)fun\s+(?:<[^>]*>\s*)?(?:[\w.<>?, ]+\.)?(\w+)\s*\(',
)
CLASS = re.compile(
    r'(?m)^[ \t]*(?:@\w+(?:\([^)\n]*\))?\s+)*((?:\w+\s+)*?)'
    r'(?:data\s+|value\s+|enum\s+|sealed\s+)?class\s+(\w+)(?:<[^>]*>)?\s*(?:(?:private|internal)\s+)?'
    r'(?:constructor\s*)?\(',
)
TOP_LEVEL = re.compile(
    r'(?m)^((?:@\w+(?:\([^)\n]*\))?\s+)*(?:\w+\s+)*?)(class|object|interface|typealias|fun|val|var)\b\s*'
    r'(?:<[^>]*>\s*)?(?:[\w.<>?, ]+\.)?(\w+)',
)


def strip_noise(text):
    """Blank out comments and strings, keeping every line break."""
    text = re.sub(r'/\*.*?\*/', lambda m: '\n' * m.group(0).count('\n'), text, flags=re.S)
    text = re.sub(r'(?m)(?<!:)//.*', '', text)
    text = re.sub(r'"(?:[^"\\\n]|\\.)*"', '""', text)
    return text.replace('->', '~~')


def parameter_count(text, start):
    """Number of top level parameters in the list whose opening paren ends just before start."""
    depth, angle, count, seen = 1, 0, 0, False
    for char in text[start:]:
        if char in '([{':
            depth += 1
        elif char in ')]}':
            depth -= 1
            if depth == 0:
                break
        elif char == '<':
            angle += 1
        elif char == '>':
            angle -= 1
        elif char == ',' and depth == 1 and angle <= 0:
            count += 1
            seen = False
            continue
        if not char.isspace() and depth >= 1:
            seen = True
    return count + (1 if seen else 0)


def long_parameter_lists(source):
    """Yield (line, name, count) for every function or constructor over its budget."""
    text = strip_noise(source)
    found = []
    for pattern, threshold in ((FUNCTION, FUNCTION_THRESHOLD), (CLASS, CONSTRUCTOR_THRESHOLD)):
        for match in pattern.finditer(text):
            if 'override' in match.group(1).split():
                continue
            count = parameter_count(text, match.end())
            if count >= threshold:
                found.append((text.count('\n', 0, match.start(2)) + 1, match.group(2), count))
    return found


def mismatched_file_name(file_name, source):
    """Return (file, declaration) when the file starts with its only class-like declaration under another name."""
    text = strip_noise(source)
    first = None
    classes = []
    for match in TOP_LEVEL.finditer(text):
        first = first or match
        if match.group(2) in ('fun', 'val', 'var', 'typealias') or 'private' in match.group(1).split():
            continue
        classes.append(match)
    stem = file_name.rsplit('.', 1)[0]
    if len(classes) == 1 and first is classes[0] and classes[0].group(3) != stem:
        return stem, classes[0].group(3)
    return None


def long_methods(source):
    """Yield (line, name, code lines) for every block-bodied function whose body is too long."""
    flat = re.sub(r'/\*.*?\*/', lambda m: '\n' * m.group(0).count('\n'), source, flags=re.S)
    cleaned = strip_noise(source)
    lines = flat.split('\n')
    found = []
    for match in FUN_NAME.finditer(cleaned):
        depth, at = 1, match.end()
        while at < len(cleaned) and depth:
            depth += cleaned[at] == '('
            depth -= cleaned[at] == ')'
            at += 1
        body = BODY_START.match(cleaned[at:at + 400])
        if not body or body.group(1) == '=':
            continue
        open_at = at + body.end() - 1
        depth, close_at = 0, open_at
        while close_at < len(cleaned):
            depth += cleaned[close_at] == '{'
            depth -= cleaned[close_at] == '}'
            if depth == 0:
                break
            close_at += 1
        first, last = cleaned.count('\n', 0, open_at), cleaned.count('\n', 0, close_at)
        code = [x for x in lines[first:last + 1] if x.strip() and not x.strip().startswith(('//', '*', '/*'))]
        if len(code) >= METHOD_THRESHOLD:
            found.append((cleaned.count('\n', 0, match.start()) + 1, match.group(1), len(code)))
    return found


TOP_LEVEL_FUNCTION = re.compile(
    r'(?m)^(?:@\w+(?:\([^)\n]*\))?\s+)*'
    r'(?:(?:public|internal|private|protected|inline|suspend|operator|infix|tailrec|external|expect|actual)\s+)*fun\s',
)


def top_level_function_count(source):
    """How many functions the file declares at its top level, the number TooManyFunctions compares."""
    return len(TOP_LEVEL_FUNCTION.findall(strip_noise(source)))


def spread_operators(source):
    """Line numbers where an array is spread into a call."""
    text = strip_noise(source)
    return [text.count('\n', 0, match.start()) + 1 for match in SPREAD.finditer(text)]


def magic_numbers(source):
    """Line numbers of numeric literals detekt reports as MagicNumber (production code only)."""
    text = CHAR_LITERAL.sub("''", strip_noise(source))
    found = []
    for match in NUMBER.finditer(text):
        raw = match.group(2).rstrip('fFLuU').replace('_', '')
        try:
            value = float(int(raw, 16)) if raw.lower().startswith('0x') else float(raw)
        except ValueError:
            continue
        value = -value if match.group(1) else value
        line_start = text.rfind('\n', 0, match.start()) + 1
        head = text[line_start:match.start()]
        if value in IGNORED_NUMBERS or re.match(r'\s*(?:import|package)\b', text[line_start:line_start + 8]):
            continue
        if re.search(r'\bconst\s+val\b', head) or re.match(r'\.\w', text[match.end():match.end() + 2]):
            continue
        if match.group(1) == '-' and text[match.start() - 1:match.start()] == '(' and text[match.end():].startswith(').'):
            continue
        if _argument_prefix_matches(text, match.start()):
            continue
        found.append(text.count('\n', 0, match.start()) + 1)
    return found


def _opens_call(text, at):
    """True for `(` of a call or `[` of an index; false for a grouping parenthesis or a keyword condition."""
    if text[at] == '[':
        return True
    before = text[:at].rstrip()
    word = re.search(r'(\w+)$', before)
    if word:
        return word.group(1) not in ('if', 'while', 'when', 'for', 'return', 'in', 'is', 'else')
    return before.endswith('>') and not before.endswith('->') and not before.endswith('~~')


def _argument_prefix_matches(text, position):
    """True when the literal sits inside a named argument or a default parameter value."""
    depth, at = 0, position - 1
    while at >= 0:
        char = text[at]
        if char in ')]':
            depth += 1
        elif char in '([':
            if depth == 0 and _opens_call(text, at):
                break
            depth = max(depth - 1, 0)
        elif char == ',' and depth == 0:
            break
        at -= 1
    prefix = text[at + 1:position]
    return bool(NAMED_ARGUMENT.match(prefix) or DEFAULT_PARAMETER.match(prefix))


def kotlin_sources():
    for path in sorted(ROOT.rglob('*.kt')):
        text = path.as_posix()
        if '/build/' in text or '/third-party/' in text:
            continue
        if any(part in text for part in SOURCE_SETS):
            yield path


class DetektDeclarationRulesTest(unittest.TestCase):
    def test_no_function_or_constructor_has_too_many_parameters(self):
        report = []
        for path in kotlin_sources():
            for line, name, count in long_parameter_lists(path.read_text(encoding='utf-8')):
                report.append(f'{path.relative_to(ROOT)}:{line} {name} has {count} parameters')
        self.assertEqual([], report, 'group the parameters into a data class (functions < 7, constructors < 8)')

    def test_a_file_that_starts_with_one_class_is_named_after_it(self):
        report = []
        for path in kotlin_sources():
            mismatch = mismatched_file_name(path.name, path.read_text(encoding='utf-8'))
            if mismatch:
                report.append(f'{path.relative_to(ROOT)} declares {mismatch[1]}')
        self.assertEqual([], report, 'rename the file or the class so that both carry the same name')

    def test_no_function_body_reaches_the_method_length_budget(self):
        report = []
        for path in kotlin_sources():
            for line, name, count in long_methods(path.read_text(encoding='utf-8')):
                report.append(f'{path.relative_to(ROOT)}:{line} {name} has {count} lines')
        self.assertEqual([], report, 'split the function by responsibility (budget: 60 lines)')

    def test_no_production_file_declares_too_many_top_level_functions(self):
        report = []
        for path in kotlin_sources():
            if '/src/main/' not in path.as_posix():
                continue
            count = top_level_function_count(path.read_text(encoding='utf-8'))
            if count >= FILE_FUNCTION_THRESHOLD:
                report.append(f'{path.relative_to(ROOT)} declares {count} functions')
        self.assertEqual([], report, 'move a helper to another file (budget: 11 top-level functions per file)')

    def test_production_code_does_not_spread_arrays_into_calls(self):
        report = []
        for path in kotlin_sources():
            if '/src/main/' not in path.as_posix():
                continue
            for line in spread_operators(path.read_text(encoding='utf-8')):
                report.append(f'{path.relative_to(ROOT)}:{line}')
        self.assertEqual([], report, 'pass the values one by one instead of *array')

    def test_production_code_has_no_magic_numbers(self):
        report = []
        for path in kotlin_sources():
            if '/src/main/' not in path.as_posix():
                continue
            for line in magic_numbers(path.read_text(encoding='utf-8')):
                report.append(f'{path.relative_to(ROOT)}:{line}')
        self.assertEqual([], report, 'give the number a named constant (0, 1, 2 and -1 are allowed)')


class CheckerSelfTest(unittest.TestCase):
    """The checks must keep catching the two failures that once broke the build."""

    def test_seven_parameters_are_reported_and_six_are_not(self):
        seven = 'private fun zip(\n    a: Int,\n    b: Int,\n    c: Int,\n    d: Int,\n    e: Int,\n    f: Int,\n    g: Int,\n)'
        six = 'private fun zip(\n    a: Int,\n    b: Int,\n    c: Int,\n    d: Int,\n    e: Int,\n    f: Int,\n)'
        self.assertEqual([(1, 'zip', 7)], long_parameter_lists(seven + ': ByteArray = x'))
        self.assertEqual([], long_parameter_lists(six + ': ByteArray = x'))

    def test_generics_lambdas_and_comments_do_not_inflate_the_count(self):
        source = (
            'fun f(\n    a: Map<String, Int>,\n    /** one, two, three */\n    b: () -> Unit,\n'
            '    c: (Int, Int) -> Int,\n    d: Int = 0,\n) = Unit\n'
        )
        self.assertEqual([], long_parameter_lists(source))

    def test_overrides_are_not_counted_and_constructors_have_their_own_budget(self):
        override = 'override fun f(a: Int, b: Int, c: Int, d: Int, e: Int, f: Int, g: Int, h: Int) = Unit'
        self.assertEqual([], long_parameter_lists(override))
        seven = 'data class A(\n' + ''.join(f'    val v{i}: Int,\n' for i in range(7)) + ')'
        eight = 'data class A(\n' + ''.join(f'    val v{i}: Int,\n' for i in range(8)) + ')'
        self.assertEqual([], long_parameter_lists(seven))
        self.assertEqual(1, len(long_parameter_lists(eight)))

    def test_a_file_starting_with_a_class_must_match_its_name(self):
        source = 'package a\n\nimport b\n\n/** doc */\ninternal class TabScrollPlan(\n    val jump: Int,\n)\n\nfun plan() = Unit\n'
        self.assertEqual(('ThreadsTabScroll', 'TabScrollPlan'), mismatched_file_name('ThreadsTabScroll.kt', source))
        self.assertIsNone(mismatched_file_name('TabScrollPlan.kt', source))

    def test_functions_first_typealiases_and_several_classes_are_not_checked(self):
        first_function = 'package a\n\ninternal fun f() = 1\n\ninternal class Gate\n'
        alias = 'package a\n\ninternal typealias Check = () -> Unit\n\nfun dialog() = Unit\n'
        several = 'package a\n\nprivate data class A(val a: Int)\n\ninternal data class B(val b: Int)\n'
        self.assertIsNone(mismatched_file_name('Other.kt', first_function))
        self.assertIsNone(mismatched_file_name('Other.kt', alias))
        self.assertEqual(('Other', 'B'), mismatched_file_name('Other.kt', 'package a\n\ninternal data class B(val b: Int)\n'))
        self.assertIsNone(mismatched_file_name('Other.kt', several))

    def test_a_long_block_body_is_reported_and_an_expression_body_is_not(self):
        body = ''.join(f'    println({i})\n' for i in range(59))
        over = 'fun f(\n    a: Int,\n) {\n' + body + '}\n'
        under = 'fun f(\n    a: Int,\n) {\n' + body.replace('    println(0)\n', '', 1) + '}\n'
        self.assertEqual([(1, 'f', 61)], long_methods(over))
        self.assertEqual([], long_methods(under))
        self.assertEqual([], long_methods('fun f(a: Int) =\n' + body))

    def test_comments_and_blank_lines_do_not_count_towards_the_length(self):
        body = ''.join(f'    // note {i}\n\n' for i in range(80))
        self.assertEqual([], long_methods('fun f() {\n' + body + '    println()\n}\n'))

    def test_twelve_top_level_functions_are_reported_and_eleven_are_not(self):
        eleven = ''.join(f'internal fun f{i}() = {i}\n' for i in range(11))
        self.assertLess(top_level_function_count(eleven), FILE_FUNCTION_THRESHOLD)
        self.assertGreaterEqual(top_level_function_count(eleven + 'private fun f12() = 12\n'), FILE_FUNCTION_THRESHOLD)
        member = 'class A {\n' + ''.join(f'    fun m{i}() = {i}\n' for i in range(20)) + '}\n'
        self.assertEqual(0, top_level_function_count(member))
        annotated = '@Composable\ninternal fun A() {}\n/** fun doc */\nfun B() {}\n'
        self.assertEqual(2, top_level_function_count(annotated))

    def test_spread_is_found_but_stars_in_types_and_math_are_not(self):
        self.assertEqual([2], spread_operators('fun f() {\n    g(a, *b.toTypedArray())\n}\n'))
        self.assertEqual([1], spread_operators('val x = listOf(*items)\n'))
        self.assertEqual([], spread_operators('val m: Map<String, *> = x\nval y = (a * b) + c * d\nimport a.b.*\n'))

    def test_a_bare_number_in_a_branch_is_a_magic_number(self):
        source = 'fun f(n: Int) = when (n) {\n    1 -> "a"\n    3 -> "b"\n    else -> ""\n}\n'
        self.assertEqual([3], magic_numbers(source))
        self.assertEqual([2, 3], magic_numbers('val a = 0\nval b = 24f\nval c = -2\nval d = -1\n'))

    def test_named_arguments_defaults_constants_extensions_and_chars_are_not_magic(self):
        source = (
            'const val LIMIT = 5\n'
            'class A(\n    val quality: Int = 100,\n)\n'
            'fun f() {\n'
            "    g(maxLines = 3, alpha = if (x) 1f else 0.55f, size = { (a / 100f) })\n"
            "    val pad = 12.dp + (-7).dp\n"
            "    val ok = c in '0'..'9'\n"
            '}\n'
        )
        self.assertEqual([], magic_numbers(source))


if __name__ == '__main__':
    unittest.main()
