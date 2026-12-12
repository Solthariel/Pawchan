import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SETTINGS = ROOT / "app/src/main/kotlin/com/solthariel/pawchan/settings"
WINDOW = 700


def first_child_without_gap(text):
    """Места, где карточка настроек стоит прямо под верхней панелью: без заголовка, текста и отступа сверху."""
    found = []
    inset = r"top = (?:com\.solthariel\.pawchan\.core\.ui\.)?LocalTopOverlayInset\.current(?!\s*\+)"
    for match in re.finditer(inset, text):
        after = text[match.end():match.end() + WINDOW]
        frame_match = re.search(r"SettingsGroupFrame(?=[( {])", after)
        if frame_match is None:
            continue
        frame = frame_match.start()
        before = after[:frame]
        if "SettingsGroupHeading(" in before or "Text(" in before or "SettingsRow(" in before:
            continue
        call = after[frame:after.find("{", frame)]
        if "top =" not in call and "vertical =" not in call:
            found.append(text[:match.start()].count("\n") + 1)
    return found


class SettingsTopGapTests(unittest.TestCase):
    def test_the_first_card_under_the_toolbar_keeps_the_same_gap_as_the_settings_page(self):
        offenders = []
        for path in sorted(SETTINGS.glob("*.kt")):
            for line in first_child_without_gap(path.read_text(encoding="utf-8")):
                offenders.append(f"{path.name}:{line}")
        self.assertEqual([], offenders)

    def test_the_two_lists_use_the_shared_spacing(self):
        rules = (SETTINGS / "ContentFilterRulesList.kt").read_text(encoding="utf-8")
        self.assertIn("SettingsGroupFrame(Modifier.padding(top = UiSpacing.medium), horizontalInset", rules)
        proxy = (SETTINGS / "ProxyCatalogSettings.kt").read_text(encoding="utf-8")
        self.assertIn("SettingsGroupFrame(Modifier.padding(top = UiSpacing.medium, bottom = 8.dp))", proxy)

    def test_the_check_sees_a_card_with_no_gap(self):
        bad = "Column(Modifier.padding(\n top = LocalTopOverlayInset.current,\n)) {\n SettingsGroupFrame {\n }\n}"
        good = bad.replace("SettingsGroupFrame {", "SettingsGroupFrame(Modifier.padding(top = 12.dp)) {")
        heading = bad.replace("SettingsGroupFrame {", "SettingsGroupHeading(\"x\")\n SettingsGroupFrame {")
        self.assertEqual([2], first_child_without_gap(bad))
        self.assertEqual([], first_child_without_gap(good))
        self.assertEqual([], first_child_without_gap(heading))


class SettingsTopGapDeviceTestTests(unittest.TestCase):
    def test_the_device_test_expects_the_standard_gap_not_a_double_one(self):
        test = (ROOT / "app/src/androidTest/kotlin/com/solthariel/pawchan/ContentFilterAppearanceUiTest.kt").read_text(
            encoding="utf-8",
        )
        self.assertIn("emptyStateUsesSettingsBodyTypographyAndTheStandardGapAboveTheCard", test)
        self.assertIn("assertTopPositionInRootIsEqualTo(24.dp)", test)
        rules = (ROOT / "docs/contracts/UI_BEHAVIOR.md").read_text(encoding="utf-8")
        self.assertIn("отступает на 12 dp (UiSpacing.medium) одинаково", rules)


if __name__ == "__main__":
    unittest.main()
