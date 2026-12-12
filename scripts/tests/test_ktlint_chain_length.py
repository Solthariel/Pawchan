"""Patch 36: no single-line call chain has four or more `.`/`?.` operators.

ktlint (chain-method-continuation) wants such a chain wrapped, one operator per line. The check
runs only on a full Gradle build, so this test catches the same lines earlier. A chain is counted
at one bracket level; property-only chains, FQN-only references and lines that open a multi-line
lambda or argument list are not flagged by ktlint, so they are not flagged here either.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
LIMIT = 4
CALL = re.compile(r'[A-Za-z_]\w*\s*\(|[A-Za-z_]\w*\s*\{')
RECEIVER = re.compile(r'\bfun\s+(?:<[^>]*>\s*)?[\w.<>?, ]+\.(?=\w+\()')
SKIPPED = ('/build/', '/.gradle/', '/.kotlin/', '/.git/')


def _plain(line):
    """The line without string contents, a trailing comment, generic arguments and fun receivers."""
    out, index, in_string = [], 0, False
    while index < len(line):
        char = line[index]
        if in_string:
            if char == '\\':
                index += 2
                continue
            in_string = char != '"'
            if not in_string:
                out.append('"')
        elif char == '"':
            in_string = True
            out.append('"')
        elif line[index:index + 2] == '//':
            break
        else:
            out.append(char)
        index += 1
    text = ''.join(out)
    text = RECEIVER.sub('', text)
    previous = None
    while previous != text:
        previous = text
        text = re.sub(r'(?<=\w)<[^<>()]*>(?=\s*[({])', '', text)
    return text


def chain_offenders(line):
    """Columns of the operators that ktlint would ask to move to a new line."""
    text = _plain(line)
    if text.lstrip().startswith(('import ', 'package ', '*', '/*')):
        return []
    if any(text.count(a) != text.count(b) for a, b in ('()', '{}', '[]')):
        return []
    found, stack, index = [], [[0, False]], 0
    while index < len(text):
        char = text[index]
        if char in '([{':
            stack.append([0, False])
        elif char in ')]}':
            stack.pop() if len(stack) > 1 else None
        elif char in ',=:':
            stack[-1] = [0, False]
        elif char == ' ':
            end = index
            while end < len(text) and text[end] == ' ':
                end += 1
            keeps = text[end:end + 1] in ('{', '.') or text[end:end + 2] == '?.'
            if not keeps:
                stack[-1] = [0, False]
            index = end
            continue
        elif text[index:index + 2] == '..':
            stack[-1] = [0, False]
            index += 2
            continue
        elif char == '.' or text[index:index + 2] == '?.':
            start = index + (2 if char == '?' else 1)
            stack[-1][0] += 1
            stack[-1][1] = stack[-1][1] or bool(CALL.match(text, start))
            if stack[-1][0] >= LIMIT and stack[-1][1]:
                found.append(index)
            index = start
            continue
        index += 1
    return found


class KtlintChainLengthTests(unittest.TestCase):
    def test_the_lines_ktlint_rejected_are_found(self):
        rejected = [
            'val sources = dependencies.repositories.boards.sources.visibleForums(forumLayout)',
            'com.solthariel.pawchan.boards.BoardSourcePicker(sources, site, modifier, archiveSelected, onSelect)',
            'fun detail(i: In): String = completed?.takeIf { it.first == i }?.second?.detail.orEmpty()',
            'this[HIDDEN] = normalized.layout.hiddenForums.sorted().joinToString(",")',
            'assertTrue(cut.runs.last().styles.contains(PostTextStyle.BOLD))',
        ]
        for line in rejected:
            self.assertTrue(chain_offenders(line), line)

    def test_chains_ktlint_accepts_are_not_flagged(self):
        accepted = [
            'val px = with(androidx.compose.ui.platform.LocalDensity.current) { corner.toPx() }',
            'assertEquals(true, player.status.value.attempt.software)',
            'val shown = content.rows.filterIsInstance<BoardListItem.GridRow>().flatMap { it.boards }',
            'valueRange = scale.range.first.toFloat()..scale.range.last.toFloat(),',
            'private fun kotlinx.serialization.json.JsonObject.decodeMarks(): ThreadMarks =',
            'entries.values.filter { it.owner === owner }.toList().forEach { entry ->',
            'val layout = normalized.layout',
            'this[HIDDEN] = layout.hiddenForums.sorted().joinToString(",")',
        ]
        for line in accepted:
            self.assertEqual([], chain_offenders(line), line)

    def test_no_kotlin_line_in_the_project_has_a_chain_ktlint_would_reject(self):
        offenders = []
        for path in sorted(ROOT.rglob('*.kt')):
            name = path.as_posix()
            if any(part in name for part in SKIPPED):
                continue
            for number, line in enumerate(path.read_text(encoding='utf-8').split('\n'), 1):
                if chain_offenders(line):
                    offenders.append(f'{path.relative_to(ROOT).as_posix()}:{number}: {line.strip()[:100]}')
        self.assertEqual([], offenders)


if __name__ == '__main__':
    unittest.main()
