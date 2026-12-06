"""Full-Check builds the app once per bundled ABI before the universal build.

The ABI list comes from the checksum manifest, never from a literal in the scripts: when armeabi-v7a is
dropped (or another ABI is added) the check follows by itself. The shell script is run against a fake Gradle
wrapper here; the PowerShell twin is checked for the same wiring.
"""
from pathlib import Path
import os
import shutil
import stat
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
SCRIPTS = ROOT / 'scripts'
HASH = '0' * 64


def manifest_abis(text):
    abis = []
    for line in text.splitlines():
        if line.strip():
            abi = line.split('  ', 1)[1].split('/')[0]
            if abi not in abis:
                abis.append(abi)
    return abis


class AllAbiWiringTest(unittest.TestCase):
    def test_the_real_manifest_names_at_least_one_abi(self):
        text = (ROOT / 'video-ffmpeg/mpv-libraries.sha256').read_text(encoding='utf-8')
        self.assertIn('arm64-v8a', manifest_abis(text))

    def test_full_check_asks_for_every_abi_and_the_ci_check_does_not(self):
        self.assertIn('local-check.ps1" -AllAbis', (SCRIPTS / 'full-check.ps1').read_text(encoding='utf-8'))
        self.assertIn('local-check.sh --all-abis', (SCRIPTS / 'full-check.sh').read_text(encoding='utf-8'))
        for workflow in (ROOT / '.github/workflows').glob('*.yml'):
            self.assertNotIn('--all-abis', workflow.read_text(encoding='utf-8'), workflow.name)

    def test_neither_script_hardcodes_an_abi_name(self):
        for name in ('local-check.ps1', 'local-check.sh'):
            text = (SCRIPTS / name).read_text(encoding='utf-8')
            for abi in ('arm64-v8a', 'armeabi-v7a', 'x86'):
                self.assertNotIn(abi, text.replace('-Ppawchan.videoAbis', ''), f'{name} names {abi}')

    def test_the_powershell_script_builds_each_abi_before_the_universal_apk(self):
        text = (SCRIPTS / 'local-check.ps1').read_text(encoding='utf-8')
        self.assertTrue(text.lstrip().startswith('param('))
        self.assertIn('[switch] $AllAbis', text)
        self.assertIn('"-Ppawchan.videoAbis=$abi"', text)
        self.assertIn('mpv-libraries.sha256', text)
        self.assertLess(text.index('-Ppawchan.videoAbis=$abi'), text.index('Invoke-GradleStep "assembleDebug" @'))


@unittest.skipUnless(shutil.which('sh'), 'needs a POSIX shell')
class LocalCheckShellTest(unittest.TestCase):
    def run_check(self, manifest, *arguments, failing_abi=None):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            (root / 'video-ffmpeg').mkdir()
            (root / 'video-ffmpeg/mpv-libraries.sha256').write_text(manifest, encoding='utf-8')
            log = root / 'gradle.log'
            fail = f'case "$*" in *videoAbis={failing_abi}*) exit 1 ;; esac' if failing_abi else ''
            wrapper = root / 'gradlew'
            wrapper.write_text(f'#!/bin/sh\necho "$*" >> "{log}"\n{fail}\nexit 0\n', encoding='utf-8')
            wrapper.chmod(wrapper.stat().st_mode | stat.S_IXUSR)
            env = dict(os.environ, JAVA_HOME='/nonexistent')
            result = subprocess.run(
                ['sh', str(SCRIPTS / 'local-check.sh'), *arguments],
                cwd=root, env=env, capture_output=True, text=True, check=False,
            )
            calls = [line.split() for line in log.read_text(encoding='utf-8').splitlines()] if log.exists() else []
            tasks = [
                ' '.join(a for a in call if not a.startswith(('--stacktrace', '--warning-mode', '--console')))
                for call in calls
            ]
            return result, tasks

    TWO = f'{HASH}  arm64-v8a/libmpv.so\n{HASH}  arm64-v8a/libc++_shared.so\n{HASH}  armeabi-v7a/libmpv.so\n'
    ONE = f'{HASH}  arm64-v8a/libmpv.so\n'

    def test_with_the_flag_each_abi_is_built_first_and_the_universal_apk_last(self):
        result, tasks = self.run_check(self.TWO, '--all-abis')
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual(
            [
                '--stop',
                ':app:assembleDebug -Ppawchan.videoAbis=arm64-v8a',
                ':app:assembleRelease -Ppawchan.videoAbis=arm64-v8a',
                ':app:assembleDebug -Ppawchan.videoAbis=armeabi-v7a',
                ':app:assembleRelease -Ppawchan.videoAbis=armeabi-v7a',
                ':app:assembleDebug',
                ':app:assembleRelease',
                'qualityCheck --continue',
            ],
            tasks,
        )

    def test_without_the_flag_nothing_changes_for_the_ci(self):
        result, tasks = self.run_check(self.TWO)
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual(['--stop', ':app:assembleDebug', ':app:assembleRelease', 'qualityCheck --continue'], tasks)

    def test_a_single_bundled_abi_adds_no_extra_builds(self):
        result, tasks = self.run_check(self.ONE, '--all-abis')
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual(['--stop', ':app:assembleDebug', ':app:assembleRelease', 'qualityCheck --continue'], tasks)
        self.assertIn('per-ABI builds skipped', result.stdout)

    def test_a_failing_abi_stops_the_check_and_names_the_step(self):
        result, tasks = self.run_check(self.TWO, '--all-abis', failing_abi='armeabi-v7a')
        self.assertNotEqual(0, result.returncode)
        self.assertIn("LOCAL CHECK: FAIL at step 'assembleDebug (armeabi-v7a only)'", result.stdout)
        self.assertEqual(':app:assembleDebug -Ppawchan.videoAbis=armeabi-v7a', tasks[-1])

    def test_an_unknown_option_is_refused(self):
        result, tasks = self.run_check(self.TWO, '--bogus')
        self.assertEqual(2, result.returncode)
        self.assertEqual([], tasks)


if __name__ == '__main__':
    unittest.main()
