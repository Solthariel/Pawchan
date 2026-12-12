import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SUGGESTIONS = ROOT / "app/src/main/kotlin/com/solthariel/pawchan/boards/BoardLookupSuggestions.kt"


class BoardLookupOrderTest(unittest.TestCase):
    def test_boards_come_before_tags(self):
        text = SUGGESTIONS.read_text(encoding="utf-8")
        boards = text.index("items(boards, key = { it.key })")
        tags = text.index('items(tags, key = { "tag:$it" })')
        self.assertLess(boards, tags, "доски должны идти раньше тегов")

    def test_contract_names_the_order(self):
        contract = (ROOT / "docs/contracts/UI_BEHAVIOR.md").read_text(encoding="utf-8")
        self.assertIn("сначала идут найденные доски, под ними теги", contract)


if __name__ == "__main__":
    unittest.main()
