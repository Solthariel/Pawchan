"""Importing armeabi-v7a makes the bundle universal in one step or leaves the project untouched."""
from pathlib import Path
import hashlib
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import import_mpv_libraries as importer
import mpv_bundle as bundle
import mpv_fixture as fixture
from test_mpv_bundle import ProjectCase, Toolchain

ROOT = Path(__file__).resolve().parents[2]
ABI = 'armeabi-v7a'


class ImportTest(ProjectCase):
    def apk(self, change=None):
        libraries = fixture.upstream_libraries()
        if change:
            change(libraries)
        return fixture.apk(self.root.with_name('upstream.apk'), libraries)

    def assert_refused(self, apk, tools=None, text=''):
        before = self.snapshot()
        tools = tools or Toolchain()
        with self.assertRaises(bundle.BundleError) as raised:
            importer.import_abi(self.root, self.ndk, apk, run=tools)
        self.assertIn(text, str(raised.exception))
        self.assertEqual(before, self.snapshot())
        self.assertEqual([], bundle.bundle_problems(self.root))
        return tools

    def test_import_adds_the_abi_the_checksums_and_the_wording(self):
        tools = Toolchain()
        upstream = fixture.upstream_libraries()
        rows = importer.import_abi(self.root, self.ndk, self.apk(), run=tools)
        folder = self.libraries / ABI
        self.assertEqual(sorted(bundle.library_names(ABI)), sorted(path.name for path in folder.iterdir()))
        for name in set(bundle.library_names(ABI)) - {bundle.JNI_LIBRARY}:
            self.assertEqual(upstream[name], (folder / name).read_bytes(), name)
        self.assertFalse((folder / 'libplayer.so').exists())
        self.assertEqual(fixture.jni(ABI), (folder / bundle.JNI_LIBRARY).read_bytes())
        self.assertEqual(rows, bundle.read_manifest(self.root))
        self.assertEqual(20, len(rows))
        self.assertEqual(hashlib.sha256(upstream['libmpv.so']).hexdigest(), rows[f'{ABI}/libmpv.so'])
        self.assertEqual(bundle.ABIS, bundle.bundled_abis(rows))
        self.assertEqual([], bundle.bundle_problems(self.root))
        self.assertIn('Требования: Android 11+, ARM64 и ARMv7 (универсальный APK).', (self.root / 'README.md').read_text(encoding='utf-8'))
        self.assertIn('Requirements: Android 11+, ARM64, and ARMv7 (universal APK).', (self.root / 'README.en.md').read_text(encoding='utf-8'))
        self.assertIn('ARM64 и ARMv7 (универсальный APK);', (self.root / 'docs/INSTALL.md').read_text(encoding='utf-8'))
        compiler = tools.commands[0]
        self.assertIn('--target=armv7a-linux-androideabi30', compiler)
        self.assertIn(f"-L{self.root / 'build/mpv-import/stage' / ABI}", compiler)
        self.assertEqual(['clang++', 'llvm-strip'], [Path(command[0]).stem for command in tools.commands])

    def test_arm64_libraries_are_not_touched(self):
        before = {path.name: path.read_bytes() for path in (self.libraries / 'arm64-v8a').iterdir()}
        importer.import_abi(self.root, self.ndk, self.apk(), run=Toolchain())
        self.assertEqual(before, {path.name: path.read_bytes() for path in (self.libraries / 'arm64-v8a').iterdir()})

    def test_second_import_is_refused(self):
        importer.import_abi(self.root, self.ndk, self.apk(), run=Toolchain())
        self.assert_refused(self.apk(), text='already bundled')

    def test_other_line_endings_and_text_of_the_documents_survive(self):
        readme = self.root / 'README.md'
        readme.write_bytes(readme.read_bytes().replace(b'\n', b'\r\n'))
        before = readme.read_bytes()
        importer.import_abi(self.root, self.ndk, self.apk(), run=Toolchain())
        expected = before.replace('Требования: Android 11+ и ARM64.'.encode(), 'Требования: Android 11+, ARM64 и ARMv7 (универсальный APK).'.encode())
        self.assertEqual(expected, readme.read_bytes())

    def test_incomplete_upstream_bundle_is_refused(self):
        self.assert_refused(self.apk(lambda libraries: libraries.pop('libavdevice.so')), text='the project expects')
        self.assert_refused(self.apk(lambda libraries: libraries.pop('libmpv.so')), text='the project expects')

    def test_unexpected_upstream_dependency_is_refused(self):
        def extra(libraries):
            libraries['libpostproc.so'] = fixture.elf('libpostproc.so', ['libc.so'])
            libraries['libmpv.so'] = fixture.elf('libmpv.so', ['libpostproc.so', 'libavcodec.so', 'libc++_shared.so'])

        self.assert_refused(self.apk(extra), text='the project expects')

    def test_unloadable_upstream_objects_are_refused(self):
        def replace(name, **shape):
            def change(libraries):
                libraries[name] = fixture.elf(name, ['libc.so'], **shape)
            return change

        tools = self.assert_refused(self.apk(replace('libavutil.so', textrel=True)), text='text relocations')
        self.assert_refused(self.apk(replace('libavutil.so', bits=64, machine=183)), tools, 'not a 32-bit shared object')
        self.assert_refused(self.apk(lambda libraries: libraries.update({'libswscale.so': b'broken'})), tools, 'Unreadable')
        self.assert_refused(self.root / 'README.md', tools, 'unreadable APK')
        self.assertEqual([], tools.commands)

    def test_failed_or_wrong_bridge_build_leaves_the_project_untouched(self):
        self.assert_refused(self.apk(), Toolchain(fail='clang++'), 'JNI bridge build failed at clang++')
        self.assert_refused(self.apk(), Toolchain(fail='llvm-strip'), 'JNI bridge build failed at llvm-strip')
        self.assert_refused(self.apk(), Toolchain(bits=64, machine=183), 'not a 32-bit shared object')

    def test_unknown_wording_stops_before_any_build(self):
        (self.root / 'README.md').write_text('# Pawchan\n\nДругой текст.\n', encoding='utf-8')
        tools = self.assert_refused(self.apk(), text='README.md: expected the wording')
        self.assertEqual([], tools.commands)

    def test_unknown_english_wording_stops_before_any_build(self):
        (self.root / 'README.en.md').write_text('# Pawchan\n\nDifferent text.\n', encoding='utf-8')
        tools = self.assert_refused(self.apk(), text='README.en.md: expected the wording')
        self.assertEqual([], tools.commands)

    def test_damaged_arm64_bundle_stops_the_import(self):
        (self.libraries / 'arm64-v8a/libmpv.so').write_bytes(b'damaged')
        before = self.snapshot()
        with self.assertRaises(bundle.BundleError):
            importer.import_abi(self.root, self.ndk, self.apk(), run=Toolchain())
        self.assertEqual(before, self.snapshot())

    def test_leftovers_of_an_interrupted_import_are_replaced(self):
        stale = self.libraries / ABI
        stale.mkdir()
        (stale / 'libmpv.so').write_bytes(b'stale')
        importer.import_abi(self.root, self.ndk, self.apk(), run=Toolchain())
        self.assertEqual([], bundle.bundle_problems(self.root))
        self.assertNotEqual(b'stale', (stale / 'libmpv.so').read_bytes())

    def test_runtime_comes_from_the_ndk_when_upstream_has_none(self):
        folder = bundle.toolchain(self.ndk, 'clang++').parents[1] / 'sysroot/usr/lib/arm-linux-androideabi'
        folder.mkdir(parents=True)
        runtime = fixture.elf('libc++_shared.so', ['libc.so'], payload=b'ndk')
        (folder / 'libc++_shared.so').write_bytes(runtime)

        def without_runtime(libraries):
            libraries.pop('libc++_shared.so')
            libraries['libmpv.so'] = fixture.elf('libmpv.so', [f'lib{part}.so' for part in bundle.FFMPEG])

        tools = Toolchain()
        importer.import_abi(self.root, self.ndk, self.apk(without_runtime), run=tools)
        self.assertEqual(runtime, (self.libraries / ABI / 'libc++_shared.so').read_bytes())
        self.assertEqual(['llvm-strip', 'clang++', 'llvm-strip'], [Path(command[0]).stem for command in tools.commands])
        self.assertEqual([], bundle.bundle_problems(self.root))


class UpstreamAssetTest(ProjectCase):
    def asset(self, data=b'release asset'):
        return importer.Upstream('asset.apk', 'https://example.test/asset.apk', len(data), hashlib.sha256(data).hexdigest())

    def test_only_the_pinned_file_is_accepted(self):
        upstream = self.asset()
        path = self.root / 'asset.apk'
        path.write_bytes(b'release asset')
        self.assertIsNone(importer.apk_problem(path, upstream))
        path.write_bytes(b'release asseT')
        self.assertIn('SHA-256 is', importer.apk_problem(path, upstream))
        path.write_bytes(b'short')
        self.assertIn('size is 5, expected 13', importer.apk_problem(path, upstream))
        self.assertIn('missing.apk', importer.apk_problem(self.root / 'missing.apk', upstream))

    def test_intact_copy_is_reused_and_a_damaged_one_is_downloaded_again(self):
        upstream = self.asset()
        calls = []

        def opener(url, timeout):
            calls.append(url)
            return open(self.root / 'served', 'rb')

        (self.root / 'served').write_bytes(b'release asset')
        folder = self.root / 'build/mpv-import'
        target = importer.fetch(folder, upstream, opener)
        self.assertEqual(b'release asset', target.read_bytes())
        self.assertEqual(target, importer.fetch(folder, upstream, opener))
        self.assertEqual([upstream.url], calls)
        target.write_bytes(b'damaged')
        importer.fetch(folder, upstream, opener)
        self.assertEqual(2, len(calls))
        self.assertEqual(b'release asset', target.read_bytes())
        self.assertEqual(['asset.apk'], [path.name for path in folder.iterdir()])

    def test_failed_download_explains_the_manual_way(self):
        def opener(url, timeout):
            raise OSError('offline')

        with self.assertRaises(bundle.BundleError) as raised:
            importer.fetch(self.root / 'build/mpv-import', self.asset(), opener)
        self.assertIn('--apk PATH', str(raised.exception))

    def test_pinned_release_asset_is_the_one_documented(self):
        provenance = (ROOT / 'third-party/libmpvkt/BUILD-PROVENANCE.txt').read_text(encoding='utf-8')
        self.assertIn(importer.UPSTREAM.sha256, provenance)
        self.assertIn(importer.UPSTREAM.asset, provenance)
        self.assertIn('/2026-09-17/', importer.UPSTREAM.url)
        self.assertTrue(importer.UPSTREAM.url.startswith('https://github.com/mpv-android/mpv-android/releases/download/'))


class RepositoryWordingTest(unittest.TestCase):
    def test_documents_name_exactly_the_bundled_architectures(self):
        universal_bundle = ABI in bundle.bundled_abis(bundle.read_manifest(ROOT))
        for name, single, universal in importer.DOCUMENTS:
            text = (ROOT / name).read_text(encoding='utf-8')
            self.assertEqual(universal_bundle, universal in text, name)
            self.assertEqual(not universal_bundle, single in text, name)


if __name__ == '__main__':
    unittest.main()
