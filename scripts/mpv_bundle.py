"""The bundled mpv player libraries: checksum manifest, per-ABI names, ELF facts and the JNI build.

video-ffmpeg/mpv-libraries.sha256 is the single list of bundled ABIs: arm64-v8a always,
armeabi-v7a once scripts/import_mpv_libraries.py has imported it. Gradle reads the same file.
"""
from pathlib import Path
import hashlib
import os
import platform
import re
import struct
import subprocess

ROOT = Path(__file__).resolve().parents[1]
MANIFEST = 'video-ffmpeg/mpv-libraries.sha256'
LIBRARIES = 'video-ffmpeg/src/main/jniLibs'
JNI_SOURCE = 'third-party/libmpvkt/jni-source'
JNI_SOURCES = ('mpvkt.cpp', 'node_codec.cpp', 'stream_cb.cpp', 'utf8.cpp')
JNI_LIBRARY = 'libmpvkt_jni.so'
JNI_SYMBOLS = (b'JNI_OnLoad', b'Java_io_github_yuroyami_libmpvkt_jni_MpvNative_create',
               b'Java_io_github_yuroyami_libmpvkt_jni_MpvSurfaceReferences_create')
ABIS = ('arm64-v8a', 'armeabi-v7a')
NDK_VERSION = '29.0.14206865'
FFMPEG = ('avcodec', 'avdevice', 'avfilter', 'avformat', 'avutil', 'swresample', 'swscale')
# clang target, ELF class bits, ELF machine and NDK sysroot library folder of each ABI.
TARGETS = {
    'arm64-v8a': ('aarch64-linux-android30', 64, 183, 'aarch64-linux-android'),
    'armeabi-v7a': ('armv7a-linux-androideabi30', 32, 40, 'arm-linux-androideabi'),
}
# Stable NDK libraries of API 30 that a bundled object may request from the system.
SYSTEM_LIBRARIES = frozenset(
    f'lib{name}.so' for name in (
        'EGL', 'GLESv1_CM', 'GLESv2', 'GLESv3', 'OpenMAXAL', 'OpenSLES', 'aaudio', 'amidi', 'android',
        'binder_ndk', 'c', 'camera2ndk', 'dl', 'jnigraphics', 'log', 'm', 'mediandk', 'nativewindow',
        'neuralnetworks', 'stdc++', 'sync', 'vulkan', 'z',
    )
)
SHARED_OBJECT = 3
ROW = re.compile(r'([0-9a-f]{64})  ((?:%s)/lib[a-zA-Z0-9_+]+\.so)' % '|'.join(ABIS))


class BundleError(ValueError):
    """A bundled library, the manifest or the build environment does not match the project contract."""


def ffmpeg_library(abi, name):
    """arm64-v8a objects carry the historical mpv_ prefix; armeabi-v7a keeps the upstream names."""
    return f"lib{'mpv_' if abi == 'arm64-v8a' else ''}{name}.so"


def library_names(abi):
    if abi not in ABIS:
        raise BundleError(f'Unsupported ABI: {abi}')
    return tuple(sorted(['libc++_shared.so', 'libmpv.so', JNI_LIBRARY] + [ffmpeg_library(abi, name) for name in FFMPEG]))


def read_manifest(root=ROOT):
    """Checksums by `abi/libname.so`."""
    rows = {}
    for line in (Path(root) / MANIFEST).read_text(encoding='utf-8').splitlines():
        if not line.strip():
            continue
        match = ROW.fullmatch(line)
        if not match or match.group(2) in rows:
            raise BundleError(f'Invalid mpv checksum line: {line!r}')
        rows[match.group(2)] = match.group(1)
    return rows


def bundled_abis(rows):
    return tuple(abi for abi in ABIS if any(key.startswith(abi + '/') for key in rows))


def manifest_text(rows):
    ordered = sorted(rows, key=lambda key: (ABIS.index(key.split('/')[0]), key))
    return ''.join(f'{rows[key]}  {key}\n' for key in ordered)


def write_manifest(rows, root=ROOT):
    path = Path(root) / MANIFEST
    temporary = path.with_name(path.name + '.tmp')
    temporary.write_bytes(manifest_text(rows).encode('utf-8'))
    os.replace(temporary, path)


def file_sha256(path):
    digest = hashlib.sha256()
    with open(path, 'rb') as stream:
        for block in iter(lambda: stream.read(1 << 20), b''):
            digest.update(block)
    return digest.hexdigest()


def bundle_problems(root=ROOT):
    """The same contract as :video-ffmpeg:verifyMpvLibraries. An empty list means the bundle is intact."""
    rows = read_manifest(root)
    abis = bundled_abis(rows)
    if abis not in (ABIS[:1], ABIS):
        return [f'Unsupported mpv ABI set: {list(abis)}']
    required = {f'{abi}/{name}' for abi in abis for name in library_names(abi)}
    problems = []
    if set(rows) != required:
        problems.append(
            f'Checksum manifest differs: missing {sorted(required - set(rows))}, extra {sorted(set(rows) - required)}')
    folder = Path(root) / LIBRARIES
    present = {path.relative_to(folder).as_posix() for path in folder.rglob('*.so') if path.is_file()}
    if present != required:
        problems.append(
            f'Library files differ: missing {sorted(required - present)}, unpinned {sorted(present - required)}')
    for key in sorted(required & present & set(rows)):
        if file_sha256(folder / key) != rows[key]:
            problems.append(f'Incorrect mpv library checksum: {key}')
    return problems


def elf_facts(data):
    """Class bits, machine, type, SONAME, DT_NEEDED and text relocations of a little-endian ELF object."""
    try:
        return _elf_facts(data)
    except (struct.error, ValueError, IndexError) as error:
        raise BundleError(f'Unreadable ELF object: {error}') from error


def _elf_facts(data):
    if data[:4] != b'\x7fELF' or data[4] not in (1, 2) or data[5] != 1:
        raise ValueError('not a little-endian ELF object')
    wide = data[4] == 2
    kind, machine = struct.unpack_from('<HH', data, 16)
    phoff, = struct.unpack_from('<Q' if wide else '<I', data, 32 if wide else 28)
    phentsize, phnum = struct.unpack_from('<HH', data, 54 if wide else 42)
    loads, dynamic = [], None
    for index in range(phnum):
        base = phoff + index * phentsize
        if wide:
            segment, _, offset, address, _, size = struct.unpack_from('<IIQQQQ', data, base)
        else:
            segment, offset, address, _, size = struct.unpack_from('<IIIII', data, base)
        if segment == 1:
            loads.append((address, offset, size))
        elif segment == 2:
            dynamic = (offset, size)
    if dynamic is None:
        raise ValueError('no dynamic segment')
    entry = '<qQ' if wide else '<iI'
    entries = []
    for base in range(dynamic[0], dynamic[0] + dynamic[1], struct.calcsize(entry)):
        tag, value = struct.unpack_from(entry, data, base)
        if tag == 0:
            break
        entries.append((tag, value))
    table = next(value for tag, value in entries if tag == 5)
    start = next(offset + table - address for address, offset, size in loads if address <= table < address + size)

    def text(index):
        return data[start + index:data.index(b'\0', start + index)].decode('utf-8')

    flags = next((value for tag, value in entries if tag == 30), 0)
    return {
        'bits': 64 if wide else 32,
        'machine': machine,
        'type': kind,
        'soname': next((text(value) for tag, value in entries if tag == 14), None),
        'needed': [text(value) for tag, value in entries if tag == 1],
        'textrel': any(tag == 22 for tag, _ in entries) or bool(flags & 4),
    }


def library_problems(name, data, abi, local):
    """Why `data` cannot be the bundled library `name` of `abi`; `local` are the names packaged next to it."""
    _, bits, machine, _ = TARGETS[abi]
    try:
        facts = elf_facts(data)
    except BundleError as error:
        return [f'{abi}/{name}: {error}']
    problems = []
    if (facts['bits'], facts['machine'], facts['type']) != (bits, machine, SHARED_OBJECT):
        problems.append(f"{abi}/{name}: not a {bits}-bit shared object of this ABI")
    if facts['soname'] != name:
        problems.append(f"{abi}/{name}: SONAME is {facts['soname']}")
    if facts['textrel']:
        problems.append(f'{abi}/{name}: text relocations are rejected by Android')
    foreign = sorted(set(facts['needed']) - set(local) - SYSTEM_LIBRARIES)
    if foreign:
        problems.append(f'{abi}/{name}: depends on {foreign}, which the bundle and Android do not provide')
    return problems


def jni_problems(data, abi):
    """Why `data` cannot be the JNI bridge of `abi`."""
    problems = library_problems(JNI_LIBRARY, data, abi, library_names(abi))
    if not problems:
        linked = {ffmpeg_library(abi, 'avcodec'), 'libmpv.so'}
        if not linked <= set(elf_facts(data)['needed']):
            problems.append(f'{abi}/{JNI_LIBRARY}: does not link {sorted(linked)}')
        missing = [symbol.decode() for symbol in JNI_SYMBOLS if symbol not in data]
        if missing:
            problems.append(f'{abi}/{JNI_LIBRARY}: missing entry points {missing}')
    return problems


def host_tag(system=None):
    """Folder of the NDK toolchain for the machine that runs the build."""
    system = (system or platform.system()).lower()
    if system not in ('windows', 'linux', 'darwin'):
        raise BundleError(f'Unsupported build host: {system}')
    return f'{system}-x86_64'


def local_sdk(root=ROOT):
    """sdk.dir from local.properties, undoing the Java properties escaping of backslashes and colons."""
    path = Path(root) / 'local.properties'
    if not path.is_file():
        return None
    for line in path.read_text(encoding='utf-8', errors='replace').splitlines():
        key, separator, value = line.partition('=')
        if separator and key.strip() == 'sdk.dir':
            return re.sub(r'\\(.)', r'\1', value.strip())
    return None


def ndk_revision(ndk):
    path = Path(ndk) / 'source.properties'
    if not path.is_file():
        return None
    match = re.search(r'^Pkg\.Revision\s*=\s*(\S+)', path.read_text(encoding='utf-8', errors='replace'), re.M)
    return match.group(1) if match else None


def ndk_candidates(root, environ):
    for name in ('ANDROID_NDK_HOME', 'ANDROID_NDK_ROOT'):
        if environ.get(name):
            yield Path(environ[name])
    sdks = [environ.get('ANDROID_HOME'), environ.get('ANDROID_SDK_ROOT'), local_sdk(root)]
    if environ.get('LOCALAPPDATA'):
        sdks.append(Path(environ['LOCALAPPDATA']) / 'Android' / 'Sdk')
    home = environ.get('HOME') or environ.get('USERPROFILE')
    if home:
        sdks += [Path(home) / 'Android' / 'Sdk', Path(home) / 'Library' / 'Android' / 'sdk']
    for sdk in sdks:
        if sdk:
            yield Path(sdk) / 'ndk' / NDK_VERSION


def find_ndk(root=ROOT, environ=None, explicit=None):
    """The pinned NDK from `explicit`, the environment, local.properties or a default SDK folder; else None."""
    environ = os.environ if environ is None else environ
    candidates = [Path(explicit)] if explicit else ndk_candidates(root, environ)
    return next((candidate for candidate in candidates if ndk_revision(candidate) == NDK_VERSION), None)


NDK_HELP = f"""Android NDK {NDK_VERSION} was not found.
Install it in Android Studio: Settings > Languages & Frameworks > Android SDK > SDK Tools >
Show Package Details > NDK (Side by side) > {NDK_VERSION}; or run
    sdkmanager "ndk;{NDK_VERSION}"
Another location can be passed with --ndk PATH or ANDROID_NDK_HOME."""


def toolchain(ndk, tool, host=None):
    host = host or host_tag()
    suffix = '.exe' if host.startswith('windows') else ''
    return Path(ndk) / 'toolchains' / 'llvm' / 'prebuilt' / host / 'bin' / (tool + suffix)


def jni_command(ndk, abi, root, libraries, output, host=None):
    """The clang++ call of the JNI bridge. arm64-v8a keeps the flags of the original Linux script."""
    target, bits, _, _ = TARGETS[abi]
    source = Path(root) / JNI_SOURCE
    pages = ['-Wl,-z,max-page-size=16384', '-Wl,-z,common-page-size=16384'] if bits == 64 else []
    return [
        str(toolchain(ndk, 'clang++', host)), f'--target={target}',
        '-shared', '-std=c++20', '-O2', '-DNDEBUG', '-Wall', '-Wextra', '-Werror',
        '-fvisibility=hidden', '-fvisibility-inlines-hidden',
        f'-Wl,-soname,{JNI_LIBRARY}', *pages,
        f"-I{source / 'include'}",
        *(str(source / name) for name in JNI_SOURCES),
        f'-L{libraries}', f"-l:{ffmpeg_library(abi, 'avcodec')}", '-l:libmpv.so',
        '-o', str(output),
    ]


def strip_command(ndk, library, host=None):
    return [str(toolchain(ndk, 'llvm-strip', host)), '--strip-unneeded', str(library)]


def build_jni(ndk, abi, root, libraries, output, run=subprocess.run):
    """Compile, strip and check the JNI bridge of `abi` against the libraries in `libraries`."""
    Path(output).parent.mkdir(parents=True, exist_ok=True)
    for command in (jni_command(ndk, abi, root, libraries, output), strip_command(ndk, output)):
        try:
            run(command, check=True)
        except (OSError, subprocess.CalledProcessError) as error:
            raise BundleError(f'{abi}: JNI bridge build failed at {Path(command[0]).name}: {error}') from error
    data = Path(output).read_bytes()
    problems = jni_problems(data, abi)
    if problems:
        raise BundleError('; '.join(problems))
    return data
