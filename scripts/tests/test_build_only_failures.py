"""Failures that only a full Gradle build reports, caught from the sources.

1. Redeclaration: two files of one module (Kotlin or Java) declare the same class in the same package. A new
   Kotlin test next to an old Java test of the same name stops the whole module's tests from compiling.
2. Android Lint ModifierParameter: the `modifier` parameter of a Composable defaults to exactly `Modifier`;
   a size or padding belongs to the caller or to the body (`modifier.fillMaxSize()`).
3. Compose `DpRect` extension properties (`width`, `height`, `size`): Kotlin resolves them only when
   `androidx.compose.ui.unit.<name>` is explicitly imported; `DpRect` itself has only `left/top/right/bottom`.
4. `qualityCheck` compiles every module's `androidTest` Kotlin sources so a broken test cannot hide behind
   `LOCAL CHECK: PASS`.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
SOURCE_SETS = ('main', 'test', 'androidTest')
PACKAGE = re.compile(r'(?m)^package\s+([\w.]+)')
KOTLIN_CLASS = re.compile(r'(?m)^((?:@\w+(?:\([^)\n]*\))?\s+)*)((?:\w+\s+)*?)(?:class|object|interface)\s+(\w+)')
JAVA_CLASS = re.compile(r'(?m)^(?:public\s+)?(?:final\s+|abstract\s+)*(?:class|interface|enum|record)\s+(\w+)')
MODIFIER_DEFAULT = re.compile(r'\bmodifier:\s*Modifier\s*=\s*([^\n]*)')
PLAIN_MODIFIER = re.compile(r'Modifier\s*(?:[,)].*)?')


def modules():
    for build in sorted(ROOT.rglob('build.gradle.kts')):
        text = build.as_posix()
        if '/build/' in text or '/third-party/' in text or build.parent == ROOT:
            continue
        yield build.parent


def declared_classes(path):
    """Fully qualified names of the non-private top level classes, objects and interfaces of one file."""
    text = path.read_text(encoding='utf-8')
    package = PACKAGE.search(text)
    prefix = package.group(1) + '.' if package else ''
    if path.suffix == '.java':
        return [prefix + match.group(1) for match in JAVA_CLASS.finditer(text)]
    return [
        prefix + match.group(3)
        for match in KOTLIN_CLASS.finditer(text)
        if 'private' not in match.group(2).split()
    ]


def duplicates(files):
    owners = {}
    for path in files:
        for name in declared_classes(path):
            owners.setdefault(name, []).append(path)
    return {name: paths for name, paths in owners.items() if len(paths) > 1}


def source_files(module, source_set):
    for kind in ('kotlin', 'java'):
        root = module / 'src' / source_set / kind
        if root.is_dir():
            yield from sorted(path for path in root.rglob('*') if path.suffix in ('.kt', '.java'))


def modifier_defaults(source):
    """Defaults of `modifier: Modifier = ...` other than plain `Modifier`."""
    found = (match.group(1).strip() for match in MODIFIER_DEFAULT.finditer(source))
    return [default.rstrip(',') for default in found if not PLAIN_MODIFIER.fullmatch(default)]


DP_RECT_PROPS = ('width', 'height', 'size')
DP_RECT_HELPER = re.compile(r'\bfun\s+(\w+)\s*\([^)]*\)\s*:\s*DpRect\b')
DP_RECT_DIRECT_CALL = re.compile(r'get(?:Unclipped)?BoundsInRoot\s*\(\s*\)\s*\.\s*(width|height|size)\b')


def missing_dprect_imports(source):
    """Extension properties used on a `DpRect` without the matching `androidx.compose.ui.unit.*` import."""
    if 'DpRect' not in source and 'BoundsInRoot' not in source:
        return []
    helpers = set(DP_RECT_HELPER.findall(source))
    helpers.update(('getUnclippedBoundsInRoot', 'getBoundsInRoot', 'DpRect'))
    names = set()
    for match in re.finditer(r'\bval\s+(\w+)\s*(?::\s*DpRect\s*)?=\s*([^\n]+)', source):
        var, rhs = match.group(1), match.group(2)
        if ': DpRect' in match.group(0) or any(re.search(rf'\b{h}\s*\(', rhs) for h in helpers):
            names.add(var)
    used = set(DP_RECT_DIRECT_CALL.findall(source))
    for helper in helpers:
        used.update(re.findall(rf'\b{helper}\s*\([^)\n]*\)\s*\.\s*(width|height|size)\b', source))
    for var in names:
        for prop in DP_RECT_PROPS:
            if re.search(rf'\b{var}\.{prop}\b', source):
                used.add(prop)
    if not used:
        return []
    if re.search(r'(?m)^import\s+androidx\.compose\.ui\.unit\.\*\s*$', source):
        return []
    missing = []
    for prop in sorted(used):
        if not re.search(rf'(?m)^import\s+androidx\.compose\.ui\.unit\.{prop}\s*$', source):
            missing.append(f'androidx.compose.ui.unit.{prop}')
    return missing


class BuildOnlyFailuresTest(unittest.TestCase):
    def test_no_class_is_declared_twice_in_one_module(self):
        report = []
        for module in modules():
            main = list(source_files(module, 'main'))
            for source_set in SOURCE_SETS:
                files = main if source_set == 'main' else main + list(source_files(module, source_set))
                if source_set != 'main' and not files:
                    continue
                for name, paths in duplicates(files).items():
                    where = ', '.join(sorted(str(p.relative_to(ROOT)) for p in paths))
                    report.append(f'{name}: {where}')
        self.assertEqual([], sorted(set(report)), 'rename the new class: both would be compiled into one module')

    def test_a_composable_modifier_defaults_to_plain_modifier(self):
        report = []
        for module in modules():
            for path in source_files(module, 'main'):
                if path.suffix != '.kt':
                    continue
                for default in modifier_defaults(path.read_text(encoding='utf-8')):
                    report.append(f'{path.relative_to(ROOT)}: modifier = {default}')
        self.assertEqual([], report, 'default to Modifier; pass fillMaxSize() or padding from the call site')

    def test_dprect_extension_properties_have_their_imports(self):
        report = []
        for module in modules():
            for source_set in SOURCE_SETS:
                for path in source_files(module, source_set):
                    if path.suffix != '.kt':
                        continue
                    missing = missing_dprect_imports(path.read_text(encoding='utf-8'))
                    if missing:
                        report.append(f'{path.relative_to(ROOT)}: missing {", ".join(missing)}')
        self.assertEqual([], report, 'DpRect.width/height/size are extension properties in androidx.compose.ui.unit')

    def test_quality_check_compiles_android_tests(self):
        root_build = (ROOT / 'build.gradle.kts').read_text(encoding='utf-8')
        section = root_build[root_build.index('tasks.register("qualityCheck")'):]
        block = section[:section.index('\n}') + 2]
        self.assertIn(':compileDebugAndroidTestKotlin', block)
        self.assertIn('src/androidTest', block)


class CheckerSelfTest(unittest.TestCase):
    def test_a_kotlin_and_a_java_class_with_one_name_are_found(self):
        import tempfile

        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            kotlin = root / 'A.kt'
            java = root / 'B.java'
            kotlin.write_text('package a.b\n\nclass RangeTest {\n}\n\nprivate class Hidden\n', encoding='utf-8')
            java.write_text('package a.b;\n\npublic final class RangeTest {\n}\n', encoding='utf-8')
            other = root / 'C.kt'
            other.write_text('package a.c\n\nclass RangeTest\nprivate class Hidden\n', encoding='utf-8')
            found = duplicates([kotlin, java, other])
            self.assertEqual({'a.b.RangeTest'}, set(found))

    def test_only_a_plain_modifier_default_passes(self):
        source = 'fun A(\n    modifier: Modifier = Modifier.fillMaxSize(),\n)\nfun B(modifier: Modifier = Modifier,\n)\n'
        self.assertEqual(['Modifier.fillMaxSize()'], modifier_defaults(source))
        self.assertEqual([], modifier_defaults('fun C(modifier: Modifier = Modifier) {\n}\n'))

    def test_dprect_width_and_height_without_imports_are_caught(self):
        broken = (
            'import androidx.compose.ui.unit.DpRect\n'
            'fun f() {\n'
            '    val box = node.getUnclippedBoundsInRoot()\n'
            '    val w = box.width\n'
            '    val h = arrow().height\n'
            '}\n'
            'fun arrow(): DpRect = node.getBoundsInRoot()\n'
        )
        self.assertEqual(
            ['androidx.compose.ui.unit.height', 'androidx.compose.ui.unit.width'],
            missing_dprect_imports(broken),
        )
        direct = (
            'import androidx.compose.ui.unit.DpRect\n'
            'fun f() {\n'
            '    val a = arrow()\n'
            '    val ok = a.width.value + a.height.value\n'
            '}\n'
            'fun arrow(): DpRect = node.getUnclippedBoundsInRoot()\n'
        )
        self.assertEqual(
            ['androidx.compose.ui.unit.height', 'androidx.compose.ui.unit.width'],
            missing_dprect_imports(direct),
        )
        fixed = 'import androidx.compose.ui.unit.height\nimport androidx.compose.ui.unit.width\n' + direct
        self.assertEqual([], missing_dprect_imports(fixed))


if __name__ == '__main__':
    unittest.main()
