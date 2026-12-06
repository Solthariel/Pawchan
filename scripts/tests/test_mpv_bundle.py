"""The bundled mpv libraries: manifest, per-ABI names, ELF facts, NDK lookup and the JNI build command."""
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import mpv_bundle as bundle
import mpv_fixture as fixture
import rebuild_mpv_jni as rebuild

ROOT = Path(__file__).resolve().parents[2]


class Toolchain:
    """Stands in for the NDK: records the commands and writes what clang++ would produce."""

    def __init__(self, fail=None, **shape):
        self.commands, self.fail, self.shape = [], fail, shape

    def __call__(self, command, check):
        self.commands.append(command)
        tool = Path(command[0]).stem
        if tool == self.fail:
            raise subprocess.CalledProcessError(1, command)
        if tool == 'clang++':
            abi = next(abi for abi, target in bundle.TARGETS.items() if f'--target={target[0]}' in command)
            Path(command[command.index('-o') + 1]).write_bytes(fixture.jni(abi, **self.shape))


class ProjectCase(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = fixture.project(Path(folder.name) / 'project')
        self.ndk = fixture.ndk(Path(folder.name) / 'ndk')
        self.libraries = self.root / bundle.LIBRARIES

    def snapshot(self):
        return {path.relative_to(self.root).as_posix(): path.read_bytes()
                for path in self.root.rglob('*') if path.is_file() and 'build' not in path.relative_to(self.root).parts}


class ManifestTest(ProjectCase):
    def test_names_follow_the_abi_scheme(self):
        arm64, arm32 = bundle.library_names('arm64-v8a'), bundle.library_names('armeabi-v7a')
        self.assertEqual(10, len(arm64))
        self.assertEqual(10, len(arm32))
        self.assertIn('libmpv_avcodec.so', arm64)
        self.assertNotIn('libavcodec.so', arm64)
        self.assertIn('libavcodec.so', arm32)
        self.assertNotIn('libmpv_avcodec.so', arm32)
        self.assertEqual({'libc++_shared.so', 'libmpv.so', 'libmpvkt_jni.so'}, set(arm64) & set(arm32))
        with self.assertRaises(bundle.BundleError):
            bundle.library_names('x86_64')

    def test_manifest_round_trip_keeps_abi_order_and_lf(self):
        rows = bundle.read_manifest(self.root)
        rows['armeabi-v7a/libavcodec.so'] = 'a' * 64
        bundle.write_manifest(rows, self.root)
        data = (self.root / bundle.MANIFEST).read_bytes()
        self.assertNotIn(b'\r', data)
        self.assertTrue(data.endswith(b'  armeabi-v7a/libavcodec.so\n'))
        self.assertEqual(rows, bundle.read_manifest(self.root))
        self.assertEqual(('arm64-v8a', 'armeabi-v7a'), bundle.bundled_abis(rows))

    def test_windows_line_endings_are_read(self):
        path = self.root / bundle.MANIFEST
        rows = bundle.read_manifest(self.root)
        path.write_bytes(path.read_bytes().replace(b'\n', b'\r\n'))
        self.assertEqual(rows, bundle.read_manifest(self.root))

    def test_malformed_rows_are_rejected(self):
        path = self.root / bundle.MANIFEST
        good = path.read_text(encoding='utf-8')
        first = good.splitlines()[0]
        for bad in ('0' * 64 + '  libmpv.so', '0' * 64 + '  x86/libmpv.so', 'zz  arm64-v8a/libmpv.so',
                    '0' * 64 + ' arm64-v8a/libmpv.so', '0' * 64 + '  arm64-v8a/../libmpv.so', first):
            path.write_text(good + bad + '\n', encoding='utf-8')
            with self.assertRaises(bundle.BundleError, msg=bad):
                bundle.read_manifest(self.root)

    def test_intact_bundle_has_no_problems(self):
        self.assertEqual([], bundle.bundle_problems(self.root))

    def test_missing_unpinned_and_changed_libraries_are_reported(self):
        (self.libraries / 'arm64-v8a/libmpv.so').unlink()
        self.assertIn("missing ['arm64-v8a/libmpv.so']", bundle.bundle_problems(self.root)[0])
        fixture.project(self.root.with_name('second'))
        root = self.root.with_name('second')
        stray = root / bundle.LIBRARIES / 'armeabi-v7a'
        stray.mkdir()
        (stray / 'libmpv.so').write_bytes(b'x')
        self.assertIn("unpinned ['armeabi-v7a/libmpv.so']", bundle.bundle_problems(root)[0])
        (stray / 'libmpv.so').unlink()
        (root / bundle.LIBRARIES / 'arm64-v8a/libmpv.so').write_bytes(b'damaged')
        self.assertEqual(['Incorrect mpv library checksum: arm64-v8a/libmpv.so'], bundle.bundle_problems(root))

    def test_arm64_is_mandatory(self):
        rows = {key.replace('arm64-v8a', 'armeabi-v7a'): value for key, value in bundle.read_manifest(self.root).items()}
        bundle.write_manifest(rows, self.root)
        self.assertEqual(["Unsupported mpv ABI set: ['armeabi-v7a']"], bundle.bundle_problems(self.root))


class ElfTest(unittest.TestCase):
    def test_both_classes_are_read(self):
        for bits, machine in ((32, 40), (64, 183)):
            facts = bundle.elf_facts(fixture.elf('libmpv.so', ['libavcodec.so', 'libc.so'], bits, machine))
            self.assertEqual((bits, machine, 3, 'libmpv.so', ['libavcodec.so', 'libc.so'], False),
                             tuple(facts[key] for key in ('bits', 'machine', 'type', 'soname', 'needed', 'textrel')))

    def test_garbage_and_truncated_objects_are_rejected(self):
        whole = fixture.elf('libmpv.so', ['libc.so'])
        for data in (b'', b'MZ' + bytes(100), whole[:40], whole[:120]):
            with self.assertRaises(bundle.BundleError):
                bundle.elf_facts(data)

    def test_library_must_match_abi_name_and_dependencies(self):
        local = bundle.library_names('armeabi-v7a')

        def problems(name='libmpv.so', **shape):
            return bundle.library_problems(name, fixture.elf(shape.pop('soname', name), **shape), 'armeabi-v7a', local)

        self.assertEqual([], problems(needed=['libavcodec.so', 'libc.so', 'libmediandk.so']))
        self.assertIn('not a 32-bit shared object', problems(bits=64, machine=183)[0])
        self.assertIn('not a 32-bit shared object', problems(machine=3)[0])
        self.assertIn('not a 32-bit shared object', problems(kind=2)[0])
        self.assertIn('SONAME is libother.so', problems(soname='libother.so')[0])
        self.assertIn('text relocations', problems(textrel=True)[0])
        self.assertIn("depends on ['libmpv_avcodec.so', 'libpostproc.so']",
                      problems(needed=['libmpv_avcodec.so', 'libpostproc.so'])[0])
        self.assertIn('Unreadable ELF object', bundle.library_problems('libmpv.so', b'no', 'armeabi-v7a', local)[0])

    def test_bridge_must_link_the_player_and_export_its_entry_points(self):
        for abi in bundle.ABIS:
            self.assertEqual([], bundle.jni_problems(fixture.jni(abi), abi))
        wrong_names = fixture.jni('arm64-v8a', 32, 40)
        self.assertIn("depends on ['libmpv_avcodec.so']", bundle.jni_problems(wrong_names, 'armeabi-v7a')[0])
        unlinked = fixture.elf(bundle.JNI_LIBRARY, ['libc.so'], payload=b'\0'.join(bundle.JNI_SYMBOLS))
        self.assertIn('does not link', bundle.jni_problems(unlinked, 'armeabi-v7a')[0])
        bare = fixture.elf(bundle.JNI_LIBRARY, ['libavcodec.so', 'libmpv.so'])
        self.assertIn('missing entry points', bundle.jni_problems(bare, 'armeabi-v7a')[0])


class ToolchainTest(ProjectCase):
    def test_ndk_is_found_explicitly_by_environment_and_by_local_properties(self):
        self.assertEqual(self.ndk, bundle.find_ndk(self.root, {}, self.ndk))
        self.assertEqual(self.ndk, bundle.find_ndk(self.root, {'ANDROID_NDK_HOME': str(self.ndk)}))
        sdk = self.root.with_name('sdk')
        pinned = fixture.ndk(sdk / 'ndk' / bundle.NDK_VERSION)
        self.assertEqual(pinned, bundle.find_ndk(self.root, {'ANDROID_HOME': str(sdk)}))
        escaped = str(sdk).replace('\\', '\\\\').replace(':', '\\:')
        (self.root / 'local.properties').write_text(f'# local\nsdk.dir={escaped}\n', encoding='utf-8')
        self.assertEqual(str(sdk), bundle.local_sdk(self.root))
        self.assertEqual(pinned, bundle.find_ndk(self.root, {}))
        home = self.root.with_name('home')
        default = fixture.ndk(home / 'Android/Sdk/ndk' / bundle.NDK_VERSION)
        (self.root / 'local.properties').unlink()
        self.assertEqual(default, bundle.find_ndk(self.root, {'USERPROFILE': str(home)}))
        self.assertIsNone(bundle.find_ndk(self.root, {}))

    def test_windows_sdk_path_is_unescaped(self):
        (self.root / 'local.properties').write_text('sdk.dir=C\\:\\\\Users\\\\User\\\\Android\\\\Sdk\n', encoding='utf-8')
        self.assertEqual('C:\\Users\\User\\Android\\Sdk', bundle.local_sdk(self.root))

    def test_another_ndk_revision_is_not_accepted(self):
        other = fixture.ndk(self.root.with_name('other'), '27.0.12077973')
        self.assertIsNone(bundle.find_ndk(self.root, {}, other))
        self.assertIsNone(bundle.find_ndk(self.root, {'ANDROID_NDK_HOME': str(other), 'HOME': str(self.root)}))
        self.assertIn(bundle.NDK_VERSION, bundle.NDK_HELP)

    def test_arm64_command_keeps_the_original_flags(self):
        libraries, output = self.libraries / 'arm64-v8a', self.root / 'out.so'
        source = self.root / bundle.JNI_SOURCE
        command = bundle.jni_command(self.ndk, 'arm64-v8a', self.root, libraries, output, 'linux-x86_64')
        self.assertEqual(
            [str(self.ndk / 'toolchains/llvm/prebuilt/linux-x86_64/bin/clang++'), '--target=aarch64-linux-android30',
             '-shared', '-std=c++20', '-O2', '-DNDEBUG', '-Wall', '-Wextra', '-Werror',
             '-fvisibility=hidden', '-fvisibility-inlines-hidden',
             '-Wl,-soname,libmpvkt_jni.so', '-Wl,-z,max-page-size=16384', '-Wl,-z,common-page-size=16384',
             f"-I{source / 'include'}",
             *(str(source / name) for name in ('mpvkt.cpp', 'node_codec.cpp', 'stream_cb.cpp', 'utf8.cpp')),
             f'-L{libraries}', '-l:libmpv_avcodec.so', '-l:libmpv.so', '-o', str(output)],
            command)

    def test_armv7_command_targets_32_bit_and_upstream_names(self):
        command = bundle.jni_command(self.ndk, 'armeabi-v7a', self.root, self.libraries, 'out.so', 'windows-x86_64')
        self.assertEqual('clang++.exe', Path(command[0]).name)
        self.assertIn('windows-x86_64', Path(command[0]).parts)
        self.assertIn('--target=armv7a-linux-androideabi30', command)
        self.assertIn('-l:libavcodec.so', command)
        self.assertNotIn('-l:libmpv_avcodec.so', command)
        self.assertFalse([flag for flag in command if 'page-size' in flag])
        self.assertIn('-Werror', command)
        strip = bundle.strip_command(self.ndk, 'out.so', 'windows-x86_64')
        self.assertEqual(['llvm-strip.exe', '--strip-unneeded', 'out.so'], [Path(strip[0]).name, *strip[1:]])
        self.assertEqual('darwin-x86_64', bundle.host_tag('Darwin'))
        with self.assertRaises(bundle.BundleError):
            bundle.host_tag('FreeBSD')


class RebuildTest(ProjectCase):
    def test_rebuild_replaces_the_bridge_and_records_its_checksum(self):
        tools = Toolchain()
        before = bundle.read_manifest(self.root)
        (self.libraries / 'arm64-v8a' / bundle.JNI_LIBRARY).write_bytes(fixture.jni('arm64-v8a') + b'old')
        before['arm64-v8a/libmpvkt_jni.so'] = bundle.file_sha256(self.libraries / 'arm64-v8a' / bundle.JNI_LIBRARY)
        bundle.write_manifest(before, self.root)
        rows = rebuild.rebuild(self.root, self.ndk, ['arm64-v8a'], True, tools)
        self.assertEqual(['clang++', 'llvm-strip'], [Path(command[0]).stem for command in tools.commands])
        self.assertNotEqual(before['arm64-v8a/libmpvkt_jni.so'], rows['arm64-v8a/libmpvkt_jni.so'])
        self.assertEqual(rows, bundle.read_manifest(self.root))
        self.assertEqual([], bundle.bundle_problems(self.root))
        self.assertFalse((self.root / 'build/mpv-jni').exists())

    def test_manifest_is_untouched_without_the_flag(self):
        before = (self.root / bundle.MANIFEST).read_bytes()
        rebuild.rebuild(self.root, self.ndk, ['arm64-v8a'], False, Toolchain())
        self.assertEqual(before, (self.root / bundle.MANIFEST).read_bytes())

    def test_failed_or_wrong_build_keeps_the_bundle(self):
        before = self.snapshot()
        for tools in (Toolchain(fail='clang++'), Toolchain(fail='llvm-strip'), Toolchain(bits=32, machine=40)):
            with self.assertRaises(bundle.BundleError):
                rebuild.rebuild(self.root, self.ndk, ['arm64-v8a'], True, tools)
            self.assertEqual(before, self.snapshot())

    def test_damaged_bundle_and_unbundled_abi_are_refused_before_building(self):
        tools = Toolchain()
        with self.assertRaises(bundle.BundleError):
            rebuild.rebuild(self.root, self.ndk, ['armeabi-v7a'], True, tools)
        (self.libraries / 'arm64-v8a/libmpv.so').write_bytes(b'damaged')
        with self.assertRaises(bundle.BundleError):
            rebuild.rebuild(self.root, self.ndk, ['arm64-v8a'], True, tools)
        self.assertEqual([], tools.commands)


class RepositoryBundleTest(unittest.TestCase):
    """The checked-in bundle itself, whether or not armeabi-v7a has been imported."""

    def test_bundle_matches_its_manifest(self):
        self.assertEqual([], bundle.bundle_problems(ROOT))
        self.assertIn('arm64-v8a', bundle.bundled_abis(bundle.read_manifest(ROOT)))

    def test_every_library_is_a_loadable_object_of_its_abi(self):
        for key in bundle.read_manifest(ROOT):
            abi, name = key.split('/')
            data = (ROOT / bundle.LIBRARIES / key).read_bytes()
            check = bundle.jni_problems(data, abi) if name == bundle.JNI_LIBRARY else \
                bundle.library_problems(name, data, abi, bundle.library_names(abi))
            self.assertEqual([], check)

    def test_build_scripts_take_the_abis_from_the_manifest(self):
        root = (ROOT / 'build.gradle.kts').read_text(encoding='utf-8')
        app = (ROOT / 'app/build.gradle.kts').read_text(encoding='utf-8')
        player = (ROOT / 'video-ffmpeg/build.gradle.kts').read_text(encoding='utf-8')
        self.assertIn(f'"{bundle.MANIFEST}"', root)
        for name in ('playerAbis', 'playerLibraries'):
            self.assertIn(f'set("{name}"', root)
            self.assertIn(f'rootProject.extra["{name}"]', app)
        self.assertIn('rootProject.extra["playerAbis"]', player)
        self.assertNotIn('"**/armeabi-v7a/**"', app)
        self.assertNotIn('supports arm64-v8a only', player)
        for part in bundle.FFMPEG:
            self.assertIn(f'"{part}"', player)
            self.assertIn(f'"{part}"', app)

    def test_git_keeps_the_manifest_byte_exact(self):
        attributes = (ROOT / '.gitattributes').read_text(encoding='utf-8')
        self.assertIn(f'{bundle.MANIFEST} text eol=lf', attributes)
        self.assertNotIn(b'\r', (ROOT / bundle.MANIFEST).read_bytes())


if __name__ == '__main__':
    unittest.main()
