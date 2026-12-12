"""Ошибки, которые раньше всплывали только на Full-Check: имя параметра, которого у класса больше нет,
и when, где часть веток в скобках, а часть нет (ktlint when-entry-bracing)."""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def kotlin_files():
    for path in ROOT.rglob("*.kt"):
        parts = path.relative_to(ROOT).parts
        if "build" not in parts and "src" in parts:
            yield path


def blank_strings(text):
    text = re.sub(r'"""[\s\S]*?"""', lambda m: "\n" * m.group(0).count("\n"), text)
    text = re.sub(r'"(?:\\.|[^"\\\n])*"', '""', text)
    text = re.sub(r"/\*[\s\S]*?\*/", lambda m: "\n" * m.group(0).count("\n"), text)
    return re.sub(r"//[^\n]*", "", text)


def closing(text, start):
    depth = 0
    for index in range(start, len(text)):
        char = text[index]
        if char in "([{":
            depth += 1
        elif char in ")]}":
            depth -= 1
            if depth == 0:
                return index
    return len(text)


def top_level_names(args):
    depth, names, current = 0, [], ""
    for char in args + ",":
        if char in "([{":
            depth += 1
        elif char in ")]}":
            depth -= 1
        if char == "," and depth == 0:
            match = re.match(r"\s*(\w+)\s*=(?!=)", current)
            if match:
                names.append(match.group(1))
            current = ""
        else:
            current += char
    return names


def data_class_params(texts):
    """Параметры главного конструктора; классы со вторым конструктором и одноимённые классы пропускаются."""
    params, declared = {}, {}
    for text in texts:
        for match in re.finditer(r"\bclass (\w+)\b", text):
            declared[match.group(1)] = declared.get(match.group(1), 0) + 1
        for match in re.finditer(r"\bdata class (\w+)(?:<[^>]*>)?\s*\(", text):
            end = closing(text, match.end() - 1)
            body = text[match.end() - 1:end]
            after = text[end:end + 1]
            members = text[end:closing(text, text.index("{", end))] if after and text[end + 1:].lstrip().startswith(("{", ":")) and "{" in text[end:end + 400] else ""
            if "constructor(" in members:
                params.setdefault(match.group(1), []).append(None)
                continue
            names = set(re.findall(r"(?:[,(])\s*(?:@[\w:.]+(?:\([^)]*\))?\s*)*(?:override\s+|private\s+|internal\s+)?va[lr]\s+(\w+)", body))
            params.setdefault(match.group(1), []).append(names)
    return {name: v for name, v in params.items() if declared.get(name) == 1}


def unknown_named_args(texts, params):
    known = {name: v[0] for name, v in params.items() if len(v) == 1 and v[0] is not None}
    found = []
    call = re.compile(r"(?<![\w.])([A-Z]\w*)\(")
    for path, text in texts.items():
        for match in call.finditer(text):
            names = known.get(match.group(1))
            if names is None:
                continue
            args = text[match.end():closing(text, match.end() - 1)]
            for arg in top_level_names(args):
                if arg not in names:
                    line = text[:match.start()].count("\n") + 1
                    found.append(f"{path}:{line}: {match.group(1)}({arg} = ...)")
    return found


def entry_tail(line):
    """Текст после стрелки ветки when, а не после стрелки лямбды внутри условия; None, если стрелки нет."""
    depth = 0
    for index, char in enumerate(line):
        if char in "([{":
            depth += 1
        elif char in ")]}":
            depth -= 1
        elif line.startswith("->", index) and depth == 0:
            return line[index + 2:].strip()
    return None


def unbraced_when_entries(text):
    found = []
    lines = text.split("\n")
    for number, line in enumerate(lines):
        if not re.search(r"\bwhen\b.*\{\s*$", line):
            continue
        indent = len(line) - len(line.lstrip())
        entries, index = [], number + 1
        while index < len(lines):
            current = lines[index]
            stripped = current.strip()
            depth = len(current) - len(current.lstrip())
            if stripped == "}" and depth == indent:
                break
            tail = entry_tail(stripped) if depth == indent + 4 else None
            if stripped and tail is not None and not stripped.startswith(("}", ".", ")")):
                multiline = tail == "" or index + 1 < len(lines) and len(lines[index + 1]) - len(lines[index + 1].lstrip()) > depth and not tail.endswith("{") and lines[index + 1].strip().startswith((".", "?:", "&&", "||", "+"))
                entries.append((index + 1, tail.startswith("{"), tail == "" or multiline))
            index += 1
        if any(braced or multi for _, braced, multi in entries):
            found += [f"{n}" for n, braced, _ in entries if not braced]
    return found


def misplaced_modifiers(text):
    """Compose lint ModifierParameter: modifier с умолчанием должен быть первым необязательным параметром."""
    found = []
    for match in re.finditer(r"@Composable\s+(?:(?:private|internal|public|inline)\s+)*fun\s+(?:<[^>]*>\s*)?([\w.]+)\s*\(", text):
        params = text[match.end():closing(text, match.end() - 1)]
        parts, depth, current = [], 0, ""
        for char in params + ",":
            if char in "([{":
                depth += 1
            elif char in ")]}":
                depth -= 1
            if char == "," and depth == 0:
                if current.strip():
                    parts.append(current.strip())
                current = ""
            else:
                current += char
        optional = [part for part in parts if "=" in part]
        for index, part in enumerate(optional):
            if re.match(r"(?:@\w+\s+)*modifier\s*:\s*Modifier\s*=", part) and index > 0:
                found.append(f"{text[:match.start()].count(chr(10)) + 1}: {match.group(1)}")
    return found


class KotlinStaticShapeTests(unittest.TestCase):
    def test_modifier_is_the_first_optional_composable_parameter(self):
        offenders = []
        for path in kotlin_files():
            for item in misplaced_modifiers(blank_strings(path.read_text(encoding="utf-8"))):
                offenders.append(f"{path.relative_to(ROOT)}:{item}")
        self.assertEqual([], offenders)

    def test_the_modifier_check_catches_the_patch_103_shape(self):
        bad = "@Composable\nfun Icons(\n    last: Int? = null,\n    modifier: Modifier = Modifier,\n    content: () -> Unit,\n) {}\n"
        self.assertEqual(["1: Icons"], misplaced_modifiers(bad))

    def test_named_arguments_exist_on_the_data_class(self):
        texts = {str(p.relative_to(ROOT)): blank_strings(p.read_text(encoding="utf-8")) for p in kotlin_files()}
        params = data_class_params(texts.values())
        self.assertEqual([], unknown_named_args(texts, params))

    def test_the_named_argument_check_catches_a_removed_parameter(self):
        texts = {"a.kt": "data class S(val packs: Set<String> = emptySet())\nval s = S(folder = \"x\")\n"}
        self.assertEqual(["a.kt:2: S(folder = ...)"], unknown_named_args(texts, data_class_params(texts.values())))

    def test_when_entries_are_braced_all_or_none(self):
        offenders = []
        for path in kotlin_files():
            for line in unbraced_when_entries(blank_strings(path.read_text(encoding="utf-8"))):
                offenders.append(f"{path.relative_to(ROOT)}:{line}")
        self.assertEqual([], offenders)

    def test_the_when_check_catches_the_patch_98_shape(self):
        bad = "fun f(x: Int) =\n    when {\n        x == 1 -> 1\n\n        else ->\n            listOf(1)\n                .size\n    }\n"
        self.assertEqual(["3", "5"], unbraced_when_entries(bad))


if __name__ == "__main__":
    unittest.main()
