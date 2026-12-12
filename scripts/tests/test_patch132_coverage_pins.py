import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]


def read(path):
    return (ROOT / path).read_text(encoding='utf-8')


THREAD = 'feature/thread/src/main/kotlin/com/solthariel/pawchan/thread/'
APP = 'app/src/main/kotlin/com/solthariel/pawchan/'


class CoveragePinsTest(unittest.TestCase):
    def test_hidden_posts_dialog_leads_to_autohide(self):
        dialog = read(THREAD + 'ThreadContentsDialogs.kt')
        self.assertIn('onOpenAutohide: (() -> Unit)?', dialog)
        self.assertIn('LocalOpenAutohide.current', read(THREAD + 'ThreadScreenDialogs.kt'))
        self.assertIn('AUTOHIDE_LINE_TAG', dialog)
        self.assertIn('OPEN_AUTOHIDE_TAG', dialog)
        self.assertIn('ui_open_autohide', dialog)
        self.assertIn('ui_autohide_in_this_thread', dialog)

    def test_the_app_provides_the_link_and_asks_for_the_autohide_section(self):
        nav = read(APP + 'navigation/AppNavigation.kt')
        self.assertIn('LocalOpenAutohide provides openAutohide', nav)
        self.assertIn('settings.sectionRequest.value = SettingsSection.AUTOHIDE', nav)

    def test_the_order_hint_sits_before_the_choice_handler_and_has_a_tag(self):
        model = read(APP + 'settings/SettingsModel.kt')
        self.assertLess(model.index('val hint: String?'), model.index('val onSelect'))
        self.assertIn('settings-choice-hint', read(APP + 'settings/SettingsComponents.kt'))

    def test_the_menu_closes_at_once_for_submenu_dialogs_and_flags(self):
        menu = read(THREAD + 'ThreadOverflowMenu.kt')
        self.assertIn('if (advanced || contents) closeMenuAtOnce() else closeMenu()', menu)
        tools = read(THREAD + 'ThreadToolsState.kt')
        flag = tools[tools.index('fun selectFlag'):]
        self.assertIn('menuEpoch++', flag[:flag.index('}\n')])


if __name__ == '__main__':
    unittest.main()
