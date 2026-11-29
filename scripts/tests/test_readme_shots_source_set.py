"""Guard opt-in filming wiring; actual Android compilation still needs the SDK."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
PACKAGE = Path('kotlin/com/solthariel/pawchan/readme')


class ReadmeShotsSourceSetTest(unittest.TestCase):
    def test_filming_sources_are_opt_in_and_the_script_enables_them(self):
        android_test = ROOT / 'app/src/androidTest' / PACKAGE
        filming = ROOT / 'app/src/readmeShots' / PACKAGE
        self.assertFalse(android_test.exists())
        for name in ('ReadmeShotsTest.kt', 'ReadmeDevice.kt', 'ReadmeThreadPicker.kt'):
            self.assertTrue((filming / name).is_file(), name)
        build = (ROOT / 'app/build.gradle.kts').read_text(encoding='utf-8')
        self.assertIn('if (providers.gradleProperty("pawchan.showcase").isPresent)', build)
        self.assertIn('android.sourceSets.named("androidTest")', build)
        script = (ROOT / 'scripts/readme-shots.ps1').read_text(encoding='utf-8')
        self.assertIn('-Ppawchan.showcase=true', script)
        self.assertIn(':app:compileDebugAndroidTestKotlin', script)
        self.assertIn('com.solthariel.pawchan.readme.ReadmeShotsTest', script)

    def test_builtin_kotlin_receives_the_filming_sources(self):
        build = (ROOT / 'app/build.gradle.kts').read_text(encoding='utf-8')
        self.assertIn('kotlin.directories.add("src/readmeShots/kotlin")', build)


if __name__ == '__main__':
    unittest.main()
