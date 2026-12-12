"""Patch 68: the development rules in AGENTS.md cover the decisions made in patches 63-67."""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def flat(path):
    return ' '.join((ROOT / path).read_text(encoding='utf-8').split())


class DevelopmentRulesTest(unittest.TestCase):
    def test_every_contract_is_reachable_from_the_rules_and_the_docs_map(self):
        agents = flat('AGENTS.md')
        docs = flat('docs/README.md')
        for contract in sorted((ROOT / 'docs/contracts').glob('*.md')):
            self.assertIn('docs/contracts/' + contract.name, agents, contract.name)
            self.assertIn('contracts/' + contract.name, docs, contract.name)

    def test_links_in_the_rules_point_to_existing_files(self):
        text = (ROOT / 'AGENTS.md').read_text(encoding='utf-8')
        for target in re.findall(r'\]\(([^)#]+)', text):
            self.assertTrue((ROOT / target).exists(), target)

    def test_fast_scrollbar_files_need_the_owners_permission(self):
        agents = flat('AGENTS.md')
        self.assertIn('меняются только с явного разрешения владельца на конкретное изменение', agents)
        for name in ('PawchanFastScrollbar.kt', 'FastScrollGesture.kt', 'ItemScrollSession.kt',
                     'ItemScrollMeasurement.kt'):
            self.assertIn(name, agents)
            self.assertTrue((ROOT / 'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui' / name).exists(), name)

    def test_logs_keep_no_personal_data_and_go_through_the_mask(self):
        agents = flat('AGENTS.md')
        self.assertIn('в журнал идут только сайт и класс ошибки', agents)
        self.assertIn('`DiagnosticMask`', agents)
        self.assertIn('Диагностика ничего не отправляет по сети', agents)
        mask = ROOT / 'app/src/main/kotlin/com/solthariel/pawchan/diagnostics/DiagnosticMask.kt'
        self.assertTrue(mask.exists())

    def test_delivery_strings_numbers_and_scope_rules_are_written_down(self):
        agents = flat('AGENTS.md')
        for phrase in ('Pawchan-0.1.56-with-patches-1-N.zip', 'PATCHES-1-N-README.txt',
                       'распаковывается в новую папку', 'во всех десяти языках', 'SettingsLabelResources.kt',
                       'получают именованную константу', 'не добавляются незапрошенные функции',
                       'остаётся «не полностью проверен» до `Full-Check` владельца', '`mapping.txt` R8'):
            self.assertIn(phrase, agents)

    def test_the_ten_languages_named_in_the_rules_exist(self):
        res = ROOT / 'app/src/main/res'
        self.assertTrue((res / 'values/ui_labels.xml').exists())
        for locale in ('en', 'de', 'it', 'fr', 'pt-rBR', 'es', 'fi', 'ja', 'pl'):
            self.assertTrue((res / f'values-{locale}/strings.xml').exists(), locale)

    def test_guards_named_in_the_rules_exist(self):
        agents = flat('AGENTS.md')
        for name in re.findall(r'`(test_[a-z_]+\.py)`', agents):
            self.assertTrue((ROOT / 'scripts/tests' / name).exists(), name)


if __name__ == '__main__':
    unittest.main()
