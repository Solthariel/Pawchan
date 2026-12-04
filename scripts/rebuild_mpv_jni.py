"""Rebuild the Pawchan-adapted libmpvkt JNI bridge of every bundled ABI with the pinned NDK.

Works on Windows, Linux and macOS. The bundle must match its checksum manifest before the
rebuild; --update-manifest records the checksums of the rebuilt bridges.
"""
from pathlib import Path
import argparse
import hashlib
import os
import shutil
import subprocess
import sys

import mpv_bundle as bundle


def rebuild(root, ndk, abis, update_manifest=False, run=subprocess.run):
    """Replace the bridge of each ABI; the manifest changes only on request and only after every build."""
    root = Path(root)
    problems = bundle.bundle_problems(root)
    if problems:
        raise bundle.BundleError('; '.join(problems))
    rows = bundle.read_manifest(root)
    unknown = [abi for abi in abis if abi not in bundle.bundled_abis(rows)]
    if unknown:
        raise bundle.BundleError(f'Not bundled: {unknown}')
    work = root / 'build' / 'mpv-jni'
    shutil.rmtree(work, ignore_errors=True)
    try:
        built = {abi: bundle.build_jni(ndk, abi, root, root / bundle.LIBRARIES / abi, work / abi / bundle.JNI_LIBRARY, run)
                 for abi in abis}
        for abi, data in built.items():
            target = root / bundle.LIBRARIES / abi / bundle.JNI_LIBRARY
            os.replace(work / abi / bundle.JNI_LIBRARY, target)
            if os.name == 'posix':
                os.chmod(target, 0o644)
            rows[f'{abi}/{bundle.JNI_LIBRARY}'] = hashlib.sha256(data).hexdigest()
    finally:
        shutil.rmtree(work, ignore_errors=True)
    if update_manifest:
        bundle.write_manifest(rows, root)
    return rows


def main(arguments=None):
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument('--abi', action='append', choices=bundle.ABIS, help='only this ABI; repeatable')
    parser.add_argument('--ndk', help=f'Android NDK {bundle.NDK_VERSION} folder')
    parser.add_argument('--update-manifest', action='store_true', help='write the new checksums to the manifest')
    options = parser.parse_args(arguments)
    try:
        ndk = bundle.find_ndk(explicit=options.ndk)
        if ndk is None:
            raise bundle.BundleError(bundle.NDK_HELP)
        abis = options.abi or bundle.bundled_abis(bundle.read_manifest())
        rebuild(bundle.ROOT, ndk, abis, options.update_manifest)
        if options.update_manifest:
            problems = bundle.bundle_problems()
            if problems:
                raise bundle.BundleError('; '.join(problems))
    except bundle.BundleError as error:
        print(f'MPV JNI: FAIL\n{error}', file=sys.stderr)
        return 1
    for abi in abis:
        print(f'Rebuilt {bundle.LIBRARIES}/{abi}/{bundle.JNI_LIBRARY}')
    return 0


if __name__ == '__main__':
    sys.exit(main())
