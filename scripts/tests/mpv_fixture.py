"""Synthetic ELF shared objects and a throw-away project tree for the mpv bundle tests."""
from pathlib import Path
import hashlib
import struct
import sys
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import mpv_bundle as bundle

SYSTEM = ('libm.so', 'libc.so')


def elf(soname, needed=(), bits=32, machine=40, kind=3, textrel=False, payload=b''):
    """A minimal little-endian ELF object: header, one PT_LOAD, PT_DYNAMIC and their string table."""
    wide = bits == 64
    names = [soname, *needed]
    strings = b'\0' + b''.join(name.encode() + b'\0' for name in names)
    offsets, position = {}, 1
    for name in names:
        offsets[name] = position
        position += len(name) + 1
    header_size, segment_size = (64, 56) if wide else (52, 32)
    strings_at = header_size + 2 * segment_size
    dynamic_at = (strings_at + len(strings) + 7) // 8 * 8
    entries = [(1, offsets[name]) for name in needed]
    entries += [(14, offsets[soname]), (5, strings_at), (10, len(strings))]
    entries += [(22, 0)] if textrel else []
    dynamic = b''.join(struct.pack('<qQ' if wide else '<iI', tag, value) for tag, value in entries + [(0, 0)])
    total = dynamic_at + len(dynamic) + len(payload)
    ident = b'\x7fELF' + bytes([2 if wide else 1, 1, 1, 0]) + bytes(8)
    if wide:
        header = struct.pack('<HHIQQQIHHHHHH', kind, machine, 1, 0, header_size, 0, 0, header_size, segment_size, 2, 0, 0, 0)
        load = struct.pack('<IIQQQQQQ', 1, 4, 0, 0, 0, total, total, 0x1000)
        table = struct.pack('<IIQQQQQQ', 2, 6, dynamic_at, dynamic_at, dynamic_at, len(dynamic), len(dynamic), 8)
    else:
        header = struct.pack('<HHIIIIIHHHHHH', kind, machine, 1, 0, header_size, 0, 0, header_size, segment_size, 2, 0, 0, 0)
        load = struct.pack('<IIIIIIII', 1, 0, 0, 0, total, total, 4, 0x1000)
        table = struct.pack('<IIIIIIII', 2, dynamic_at, dynamic_at, dynamic_at, len(dynamic), len(dynamic), 6, 4)
    body = ident + header + load + table + strings
    return body + bytes(dynamic_at - len(body)) + dynamic + payload


def upstream_libraries(abi='armeabi-v7a', bits=32, machine=40):
    """Objects shaped like the mpv-android release: FFmpeg under upstream names, libmpv and libc++."""
    def name(part):
        return f'lib{part}.so'

    def obj(soname, needed):
        return elf(soname, [*needed, *SYSTEM], bits, machine, payload=soname.encode())

    libraries = {
        'libc++_shared.so': obj('libc++_shared.so', []),
        name('avutil'): obj(name('avutil'), []),
        name('swresample'): obj(name('swresample'), [name('avutil')]),
        name('swscale'): obj(name('swscale'), [name('avutil')]),
        name('avcodec'): obj(name('avcodec'), [name('swresample'), name('avutil')]),
        name('avformat'): obj(name('avformat'), [name('avcodec'), name('avutil')]),
        name('avfilter'): obj(name('avfilter'), [name('swscale'), name('avformat'), name('avcodec'), name('avutil')]),
        name('avdevice'): obj(name('avdevice'), [name('avformat'), name('avutil')]),
    }
    ffmpeg = [name(part) for part in bundle.FFMPEG]
    libraries['libmpv.so'] = obj('libmpv.so', [*ffmpeg, 'libc++_shared.so'])
    # mpv-android's own JNI library is in the APK too and must be left out.
    libraries['libplayer.so'] = obj('libplayer.so', ['libmpv.so'])
    assert abi in bundle.ABIS
    return libraries


def jni(abi, bits=None, machine=None):
    """What the pinned compiler would produce for `abi`."""
    _, real_bits, real_machine, _ = bundle.TARGETS[abi]
    needed = [bundle.ffmpeg_library(abi, 'avcodec'), 'libmpv.so', 'libc++_shared.so', *SYSTEM]
    return elf(bundle.JNI_LIBRARY, needed, bits or real_bits, machine or real_machine, payload=b'\0'.join(bundle.JNI_SYMBOLS))


def apk(path, libraries, abi='armeabi-v7a'):
    with zipfile.ZipFile(path, 'w', zipfile.ZIP_DEFLATED) as archive:
        archive.writestr('AndroidManifest.xml', b'binary')
        for name, data in libraries.items():
            archive.writestr(f'lib/{abi}/{name}', data)
    return path


def ndk(folder, revision=bundle.NDK_VERSION):
    folder.mkdir(parents=True)
    (folder / 'source.properties').write_text(f'Pkg.Desc = Android NDK\nPkg.Revision = {revision}\n', encoding='utf-8')
    return folder


def project(root):
    """The files of an arm64-only checkout that the bundle tooling reads and writes."""
    folder = root / bundle.LIBRARIES / 'arm64-v8a'
    folder.mkdir(parents=True)
    rows = {}
    for name in bundle.library_names('arm64-v8a'):
        data = jni('arm64-v8a') if name == bundle.JNI_LIBRARY else elf(name, SYSTEM, 64, 183, payload=name.encode())
        (folder / name).write_bytes(data)
        rows[f'arm64-v8a/{name}'] = hashlib.sha256(data).hexdigest()
    bundle.write_manifest(rows, root)
    (root / 'docs').mkdir()
    (root / 'README.md').write_text(
        '# Pawchan 0.1.54\n\nAndroid-клиент.\nТребования: Android 11+ и ARM64.\n', encoding='utf-8')
    (root / 'README.en.md').write_text(
        '# Pawchan\n\nAndroid imageboard client.\nRequirements: Android 11+ and ARM64.\n', encoding='utf-8')
    (root / 'docs/INSTALL.md').write_text(
        'Поддерживаются Android 11+ (API 30) и ARM64; application ID — `com.solthariel.pawchan`.\n', encoding='utf-8')
    return root
