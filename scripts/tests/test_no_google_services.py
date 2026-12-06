"""Declarative guards for a build without Google proprietary libraries; they do not measure runtime traffic."""
import os
import re
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ANDROID = "{http://schemas.android.com/apk/res/android}"
PROPRIETARY = re.compile(r"com\.google\.android\.gms|com\.google\.firebase|org\.chromium\.net|play[-.]services")
GENERATED_FOLDERS = {"build", ".gradle", ".git", ".idea", ".kotlin"}
NOTICES = "app/src/main/assets/licenses/THIRD-PARTY-NOTICES.txt"
EXPECTED_WEBVIEW_FLAGS = {
    "android.webkit.WebView.MetricsOptOut": "true",
    "android.webkit.WebView.EnableSafeBrowsing": "false",
}


def proprietary_lines(text):
    return [line.strip() for line in text.splitlines() if PROPRIETARY.search(line)]


def project_files(*suffixes):
    for folder, folders, names in os.walk(ROOT):
        folders[:] = sorted(name for name in folders if name not in GENERATED_FOLDERS)
        for name in sorted(names):
            if name.endswith(suffixes):
                yield Path(folder) / name


def webview_flags(manifest):
    application = ET.fromstring(manifest).find("./application")
    flags = {}
    for node in application.findall("meta-data"):
        name = node.get(ANDROID + "name", "")
        if name.startswith("android.webkit.WebView."):
            flags[name] = node.get(ANDROID + "value")
    return flags


class NoGoogleServicesTests(unittest.TestCase):
    def setUp(self):
        self.manifest = (ROOT / "app/src/main/AndroidManifest.xml").read_text(encoding="utf-8-sig")

    def test_gradle_files_declare_no_google_proprietary_library(self):
        declared = {}
        for path in project_files(".gradle.kts", ".versions.toml"):
            found = proprietary_lines(path.read_text(encoding="utf-8-sig"))
            if found:
                declared[path.relative_to(ROOT).as_posix()] = found
        self.assertEqual({}, declared)

    def test_sources_do_not_import_google_services(self):
        imported = {}
        for path in project_files(".kt", ".java"):
            found = [line for line in proprietary_lines(path.read_text(encoding="utf-8-sig"))
                     if line.startswith("import ")]
            if found:
                imported[path.relative_to(ROOT).as_posix()] = found
        self.assertEqual({}, imported)

    def test_bundled_notices_list_no_google_services_component(self):
        notices = (ROOT / NOTICES).read_text(encoding="utf-8")
        self.assertEqual([], proprietary_lines(notices))
        self.assertNotIn("Android Software Development Kit License", notices)

    def test_system_webview_sends_no_reports_or_safe_browsing_lookups(self):
        self.assertEqual(EXPECTED_WEBVIEW_FLAGS, webview_flags(self.manifest))

    def test_previous_play_services_cronet_declarations_are_detected(self):
        # Regression: 0.1.55 shipped Play Services Cronet for Vocaroo, which F-Droid and its scanner reject.
        for declaration in (
                'play-services-cronet = { module = "com.google.android.gms:play-services-cronet" }',
                'cronet-api = { module = "org.chromium.net:cronet-api", version.ref = "cronet-api" }',
                "implementation(libs.play.services.cronet) {",
                "import com.google.android.gms.net.CronetProviderInstaller",
                "import org.chromium.net.CronetEngine",
                "com.google.android.gms:play-services-basement:18.9.0",
        ):
            with self.subTest(declaration=declaration):
                self.assertEqual([declaration], proprietary_lines("first\n  " + declaration + "\nlast"))

    def test_missing_or_inverted_webview_flag_is_detected(self):
        for old, new in (
                ('android:name="android.webkit.WebView.MetricsOptOut"\n            android:value="true"',
                 'android:name="android.webkit.WebView.MetricsOptOut"\n            android:value="false"'),
                ('android:name="android.webkit.WebView.EnableSafeBrowsing"\n            android:value="false"',
                 'android:name="android.webkit.WebView.EnableSafeBrowsing"\n            android:value="true"'),
                ('android:name="android.webkit.WebView.MetricsOptOut"', 'android:name="example.Unrelated"'),
        ):
            changed = self.manifest.replace(old, new)
            with self.subTest(old=old):
                self.assertNotEqual(self.manifest, changed)
                self.assertNotEqual(EXPECTED_WEBVIEW_FLAGS, webview_flags(changed))


if __name__ == "__main__":
    unittest.main()
