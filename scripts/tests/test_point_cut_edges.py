"""Patch 37: a point cut never leaves a blank line at the top or the bottom of the text."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
FILTER = ROOT / 'domain/src/main/kotlin/com/solthariel/pawchan/domain/filter'


def text(path):
    return (ROOT / path).read_text(encoding='utf-8')


class PointCutEdgesTests(unittest.TestCase):
    def test_the_edge_step_runs_before_the_plain_empty_line_step(self):
        bounds = (FILTER / 'PointCutBounds.kt').read_text(encoding='utf-8')
        self.assertIn('tidyTextEdges(text, spaced.first, spaced.second) ?: tidyEmptyLine(', bounds)

    def test_a_whole_line_at_an_edge_takes_the_blank_lines_beside_it(self):
        edges = (FILTER / 'PointCutEdges.kt').read_text(encoding='utf-8')
        self.assertIn('isBlankRange(text, 0, lineStart) -> 0 to skipBlankLines(text, lineEnd)', edges)
        self.assertIn('isBlankRange(text, lineEnd, text.length) -> contentEndBefore(text, lineStart) to text.length',
                      edges)
        self.assertIn('else -> null', edges)

    def test_the_kotlin_tests_cover_both_edges_and_the_authors_inner_blank_lines(self):
        tests = text('domain/src/test/kotlin/com/solthariel/pawchan/domain/filter/PointCutTest.kt')
        for name in ('aCutAtTheTopTakesTheBlankLinesAfterItNotLeavingOneAtTheEdge',
                     'aCutAtTheBottomTakesTheBlankLinesBeforeItNotLeavingOneAtTheEdge',
                     'cutsAtBothEdgesLeaveTheTextWithoutBlankLinesAtEitherEnd',
                     'blankLinesTheAuthorLeftInsideTheTextStayWhateverIsCutAtTheEdges',
                     'textAtTheEdgesThatTheCutDidNotTouchKeepsItsBlankLines'):
            self.assertIn(f'fun {name}()', tests)
        document = text('domain/src/test/kotlin/com/solthariel/pawchan/domain/filter/PostDocumentCutTest.kt')
        self.assertIn('fun aLinkOnItsOwnLineAtAnEdgeLeavesNoBlankLineAtThatEdge()', document)

    def test_the_contract_states_the_rule(self):
        contract = text('docs/contracts/UI_BEHAVIOR.md')
        self.assertIn('У краёв текста вырез не оставляет пустых строк', contract)
        self.assertIn('пустые строки, которые автор поставил внутри текста, остаются', contract)


if __name__ == '__main__':
    unittest.main()
