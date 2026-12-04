"""Import the armeabi-v7a mpv libraries from the pinned mpv-android release and build their JNI bridge.

Afterwards the checksum manifest lists both ABIs, so debug and release APKs are universal
(arm64-v8a and armeabi-v7a). The project stays untouched unless every step succeeds.
"""
from collections import namedtuple
from pathlib import Path
import argparse
import os
import shutil
import subprocess
import sys
import urllib.request
import zipfile

import mpv_bundle as bundle

ABI = 'armeabi-v7a'
RUNTIME = 'libc++_shared.so'
Upstream = namedtuple('Upstream', 'asset url size sha256')
# Same mpv-android 2026-09-17 release as the arm64-v8a bundle; size and digest are those of the release asset.
UPSTREAM = Upstream(
    'app-default-armeabi-v7a-release.apk',
    'https://github.com/mpv-android/mpv-android/releases/download/2026-09-17/app-default-armeabi-v7a-release.apk',
    30935742,
    '30c63f5528530f56cdece5d6466c749976f01bdcd8c8e67ae76e70a54b7243aa',
)
# File, its wording while only arm64-v8a is bundled, and the wording of the universal APK.
DOCUMENTS = (
    ('README.md', 'Требования: Android 11+ и ARM64.', 'Требования: Android 11+, ARM64 и ARMv7 (универсальный APK).'),
    ('README.en.md', 'Requirements: Android 11+ and ARM64.', 'Requirements: Android 11+, ARM64, and ARMv7 (universal APK).'),
    ('docs/INSTALL.md', 'Android 11+ (API 30) и ARM64;', 'Android 11+ (API 30), ARM64 и ARMv7 (универсальный APK);'),
)


def apk_problem(path, upstream=UPSTREAM):
    """Why the file is not the pinned release asset, or None."""
    try:
        size = Path(path).stat().st_size
        if size != upstream.size:
            return f'{path}: size is {size}, expected {upstream.size}'
        digest = bundle.file_sha256(path)
    except OSError as error:
        return f'{path}: {error}'
    return None if digest == upstream.sha256 else f'{path}: SHA-256 is {digest}, expected {upstream.sha256}'


def fetch(folder, upstream=UPSTREAM, opener=urllib.request.urlopen):
    """The release asset in `folder`; a copy that is already there and intact is not downloaded again."""
    target = Path(folder) / upstream.asset
    if target.is_file() and apk_problem(target, upstream) is None:
        return target
    target.parent.mkdir(parents=True, exist_ok=True)
    partial = target.with_name(target.name + '.part')
    print(f'Downloading {upstream.url}')
    try:
        with opener(upstream.url, timeout=60) as response, open(partial, 'wb') as output:
            shutil.copyfileobj(response, output, 1 << 20)
        os.replace(partial, target)
    except OSError as error:
        raise bundle.BundleError(
            f'Download failed: {error}\nDownload {upstream.url} in a browser and pass the file with --apk PATH.') from error
    return target


def upstream_libraries(apk, abi=ABI):
    """mpv, FFmpeg and the C++ runtime of `abi` from the APK by file name, checked to be the expected bundle."""
    prefix = f'lib/{abi}/'
    try:
        with zipfile.ZipFile(apk) as archive:
            packaged = {name[len(prefix):]: archive.read(name) for name in archive.namelist()
                        if name.startswith(prefix) and name.endswith('.so')}
    except (OSError, zipfile.BadZipFile) as error:
        raise bundle.BundleError(f'{apk}: unreadable APK: {error}') from error
    chosen, queue = {}, ['libmpv.so', RUNTIME]
    while queue:
        name = queue.pop()
        if name in packaged and name not in chosen:
            chosen[name] = packaged[name]
            queue += bundle.elf_facts(packaged[name])['needed']
    expected = set(bundle.library_names(abi)) - {bundle.JNI_LIBRARY}
    # Only the C++ runtime may be absent: the pinned NDK supplies it then.
    if set(chosen) | {RUNTIME} != expected:
        raise bundle.BundleError(
            f'{apk}: libmpv.so needs {sorted(chosen)} from the APK, but the project expects {sorted(expected)}')
    problems = [problem for name in sorted(chosen)
                for problem in bundle.library_problems(name, chosen[name], abi, expected)]
    if problems:
        raise bundle.BundleError('; '.join(problems))
    return chosen


def ndk_runtime(ndk, abi, target, run=subprocess.run):
    """The C++ runtime of the pinned NDK, stripped like the arm64-v8a copy."""
    folder = bundle.TARGETS[abi][3]
    source = bundle.toolchain(ndk, 'clang++').parents[1] / 'sysroot' / 'usr' / 'lib' / folder / RUNTIME
    try:
        shutil.copyfile(source, target)
        run(bundle.strip_command(ndk, target), check=True)
    except (OSError, subprocess.CalledProcessError) as error:
        raise bundle.BundleError(f'{abi}: cannot take {RUNTIME} from the NDK: {error}') from error
    problems = bundle.library_problems(RUNTIME, Path(target).read_bytes(), abi, ())
    if problems:
        raise bundle.BundleError('; '.join(problems))


def stage(root, ndk, apk, abi=ABI, run=subprocess.run):
    """All libraries of `abi`, complete and checked, in a scratch folder under build/."""
    libraries = upstream_libraries(apk, abi)
    work = Path(root) / 'build' / 'mpv-import' / 'stage' / abi
    shutil.rmtree(work, ignore_errors=True)
    work.mkdir(parents=True)
    for name, data in libraries.items():
        (work / name).write_bytes(data)
    if RUNTIME not in libraries:
        ndk_runtime(ndk, abi, work / RUNTIME, run)
    bundle.build_jni(ndk, abi, root, work, work / bundle.JNI_LIBRARY, run)
    staged = sorted(path.name for path in work.iterdir())
    if staged != sorted(bundle.library_names(abi)):
        raise bundle.BundleError(f'{abi}: staged {staged}')
    return work


def document_updates(root, documents=DOCUMENTS):
    """New bytes of the documents that name the supported architectures. Raises before anything is written."""
    updates = []
    for name, single, universal in documents:
        path = Path(root) / name
        data = path.read_bytes()
        if universal.encode('utf-8') in data:
            continue
        if data.count(single.encode('utf-8')) != 1:
            raise bundle.BundleError(f'{name}: expected the wording {single!r} exactly once')
        updates.append((path, data.replace(single.encode('utf-8'), universal.encode('utf-8'))))
    return updates


def import_abi(root, ndk, apk, abi=ABI, run=subprocess.run):
    """Stage and check everything first, then install the folder, the manifest rows and the wording."""
    root = Path(root)
    target = root / bundle.LIBRARIES / abi
    rows = bundle.read_manifest(root)
    if abi in bundle.bundled_abis(rows):
        raise bundle.BundleError(f'{abi} is already bundled')
    if target.exists():
        # Unpinned leftovers of an interrupted import: nothing else can use them.
        shutil.rmtree(target)
    problems = bundle.bundle_problems(root)
    if problems:
        raise bundle.BundleError('; '.join(problems))
    updates = document_updates(root)
    work = stage(root, ndk, apk, abi, run)
    for name in bundle.library_names(abi):
        rows[f'{abi}/{name}'] = bundle.file_sha256(work / name)
    os.replace(work, target)
    bundle.write_manifest(rows, root)
    for path, data in updates:
        path.write_bytes(data)
    return rows


def main(arguments=None):
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument('--apk', help=f'{UPSTREAM.asset} downloaded by hand; otherwise it is downloaded')
    parser.add_argument('--ndk', help=f'Android NDK {bundle.NDK_VERSION} folder')
    options = parser.parse_args(arguments)
    root = bundle.ROOT
    try:
        if ABI in bundle.bundled_abis(bundle.read_manifest(root)):
            problems = bundle.bundle_problems(root)
            if problems:
                raise bundle.BundleError('; '.join(problems))
            print(f'MPV IMPORT: {ABI} is already bundled, nothing to do')
            return 0
        ndk = bundle.find_ndk(root, explicit=options.ndk)
        if ndk is None:
            raise bundle.BundleError(bundle.NDK_HELP)
        apk = Path(options.apk) if options.apk else fetch(root / 'build' / 'mpv-import')
        problem = apk_problem(apk)
        if problem:
            raise bundle.BundleError(problem)
        import_abi(root, ndk, apk)
        problems = bundle.bundle_problems(root)
        if problems:
            raise bundle.BundleError('; '.join(problems))
    except bundle.BundleError as error:
        print(f'MPV IMPORT: FAIL\n{error}', file=sys.stderr)
        return 1
    folder = root / bundle.LIBRARIES / ABI
    size = sum(path.stat().st_size for path in folder.iterdir()) / (1 << 20)
    print(f'MPV IMPORT: PASS\n{ABI}: {len(bundle.library_names(ABI))} libraries, {size:.1f} MB in {bundle.LIBRARIES}/{ABI}')
    print('Debug and release APKs are universal now: arm64-v8a and armeabi-v7a.')
    print(f"Changed: {bundle.MANIFEST}, {', '.join(name for name, _, _ in DOCUMENTS)}")
    print('Run the full check before committing: scripts/local-check, the Python suites and device-smoke.')
    return 0


if __name__ == '__main__':
    sys.exit(main())
