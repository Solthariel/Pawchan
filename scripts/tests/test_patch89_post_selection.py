import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
THREAD = ROOT / "feature/thread/src/main"
LANGS = ("", "-en", "-de", "-es", "-fi", "-fr", "-it", "-ja", "-pl", "-pt-rBR")


def read(path):
    return path.read_text(encoding="utf-8")


class PostSelectionTests(unittest.TestCase):
    def test_a_tap_on_the_text_selects_the_post_while_posts_are_being_selected(self):
        source = read(THREAD / "kotlin/com/solthariel/pawchan/thread/RichPostText.kt")
        # Без этого жесты по тексту съедают нажатие и выделяется только пустое место карточки.
        self.assertIn(".postTextGestures(model, !presentation.interactionsEnabled || !field.selection.collapsed, gestures)", source)
        card = read(THREAD / "kotlin/com/solthariel/pawchan/thread/ThreadPostCard.kt")
        self.assertIn("interactionsEnabled = !options.selecting", card)
        self.assertIn("onClick = { if (options.selecting) options.interactions.onSelect() }", card)

    def test_the_bar_hides_every_selected_post_in_one_save(self):
        bar = read(THREAD / "kotlin/com/solthariel/pawchan/thread/ThreadSelectionBar.kt")
        self.assertIn("UiIconKind.HIDE", bar)
        self.assertIn("actions.hide?.invoke()", bar)
        actions = read(THREAD / "kotlin/com/solthariel/pawchan/thread/ThreadSelectionActions.kt")
        self.assertIn("preferences.changeAll(PostPreferenceAction.HIDE, posts)", actions)
        self.assertIn("!it.metadata.hidden", actions)
        self.assertIn("tools.clearSelection()", actions)
        controller = read(THREAD / "kotlin/com/solthariel/pawchan/thread/ThreadPostPreferencesController.kt")
        self.assertIn("update { it.changedAll(action, posts) }", controller)

    def test_the_new_strings_exist_in_every_language_with_one_number(self):
        for lang in LANGS:
            text = "".join(read(p) for p in (THREAD / f"res/values{lang}").glob("*.xml"))
            self.assertRegex(text, r'name="ui_posts_hidden">[^<]*%d[^<]*<', lang)
            self.assertIn('name="ui_failed_to_hide_posts"', text, lang)


if __name__ == "__main__":
    unittest.main()
