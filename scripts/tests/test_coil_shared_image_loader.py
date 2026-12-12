"""Production code names the app's own Coil ImageLoader in every image composable.

Coil falls back to a process-wide default loader when `imageLoader` is left out. The app never registers that
default, so such an image skips the app's OkHttp client (proxy, mirror routing, cookies), its disk cache and its
memory cache: the file is downloaded again and may leave the device outside the user's proxy. The poster icons in
the composer did exactly this.

`AsyncImage` and `SubcomposeAsyncImage` must pass `imageLoader = ...` by name: a positional third argument is the
loader in one overload and the modifier in the other, so only the name proves which one is called.
`rememberAsyncImagePainter` takes the loader as its second argument, so it needs either that name or two leading
positional arguments.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
SKIPPED_PARTS = ('/build/', '/.gradle/', '/.kotlin/', '/.git/')
CALL = re.compile(r'(?<![\w.])(SubcomposeAsyncImage|AsyncImage|rememberAsyncImagePainter)\s*\(')
DECLARATION = re.compile(r'\bfun\s+(?:<[^>]*>\s*)?$')
NAMED_LOADER = re.compile(r'^\s*imageLoader\s*=(?!=)')
MIN_CALL_SITES = 10


def strip_noise(text):
    """Blank out comments and strings, keeping every line break."""
    text = re.sub(r'/\*.*?\*/', lambda m: '\n' * m.group(0).count('\n'), text, flags=re.S)
    text = re.sub(r'(?m)(?<!:)//.*', '', text)
    return re.sub(r'"(?:[^"\\\n]|\\.)*"', '""', text)


def call_arguments(text, start):
    """Top level arguments of the call whose opening parenthesis ends just before `start`."""
    depth, current, arguments = 1, [], []
    for char in text[start:]:
        if char in '([{':
            depth += 1
        elif char in ')]}':
            depth -= 1
            if depth == 0:
                break
        if char == ',' and depth == 1:
            arguments.append(''.join(current))
            current = []
        else:
            current.append(char)
    if ''.join(current).strip():
        arguments.append(''.join(current))
    return arguments


def names_loader(callee, arguments):
    if any(NAMED_LOADER.match(argument) for argument in arguments):
        return True
    if callee != 'rememberAsyncImagePainter':
        return False
    positional = 0
    for argument in arguments:
        if re.match(r'^\s*\w+\s*=(?!=)', argument):
            break
        positional += 1
    return positional >= 2


def violations(text):
    """Line numbers of Coil image calls that leave the loader to Coil's default."""
    clean = strip_noise(text)
    found = []
    for match in CALL.finditer(clean):
        if DECLARATION.search(clean[max(0, match.start() - 24):match.start()]):
            continue
        if not names_loader(match.group(1), call_arguments(clean, match.end())):
            found.append(clean.count('\n', 0, match.start()) + 1)
    return found


def production_sources():
    for path in ROOT.glob('**/src/main/**/*.kt'):
        if not any(part in path.as_posix() for part in SKIPPED_PARTS):
            yield path


class CoilSharedImageLoaderTest(unittest.TestCase):
    def test_call_without_a_loader_is_reported(self):
        source = 'fun Icon() {\n    AsyncImage(\n        model = url,\n        contentDescription = null,\n    )\n}\n'
        self.assertEqual([2], violations(source))

    def test_subcompose_call_without_a_loader_is_reported(self):
        self.assertEqual([1], violations('SubcomposeAsyncImage(model = url, contentDescription = null)'))

    def test_named_loader_passes_even_when_it_is_not_last(self):
        source = 'AsyncImage(\n    model = url,\n    imageLoader = loader,\n    modifier = Modifier.size(24.dp),\n)\n'
        self.assertEqual([], violations(source))

    def test_a_positional_third_argument_is_not_proof_of_a_loader(self):
        self.assertEqual([1], violations('AsyncImage(model, null, Modifier.size(24.dp))'))

    def test_a_loader_name_inside_another_argument_does_not_count(self):
        self.assertEqual([1], violations('AsyncImage(model = imageLoader.toString(), contentDescription = null)'))

    def test_painter_takes_the_loader_as_its_second_argument(self):
        self.assertEqual([], violations('rememberAsyncImagePainter(request, loader, contentScale = Fit)'))
        self.assertEqual([], violations('rememberAsyncImagePainter(model = request, imageLoader = loader)'))
        self.assertEqual([1], violations('rememberAsyncImagePainter(request, contentScale = Fit)'))

    def test_comments_strings_and_declarations_are_not_calls(self):
        source = '// AsyncImage(model)\nval hint = "AsyncImage(model)"\nfun AsyncImage(model: Any) = Unit\n'
        self.assertEqual([], violations(source))

    def test_the_poster_icon_images_that_used_the_default_loader_are_caught(self):
        before = (
            '@Composable\n'
            'private fun PostingIconImage(icon: PostingIcon) {\n'
            '    AsyncImage(\n'
            '        model = icon.imageUrl,\n'
            '        contentDescription = null,\n'
            '        modifier = Modifier.size(width = 22.dp, height = 16.dp),\n'
            '    )\n'
            '}\n'
            '@Composable\n'
            'private fun SelectedPostingIcon(selected: PostingIcon) {\n'
            '    AsyncImage(model = selected.imageUrl, contentDescription = null, onSuccess = { loaded = true })\n'
            '}\n'
        )
        self.assertEqual([3, 11], violations(before))

    def test_production_code_never_uses_the_default_loader(self):
        calls = 0
        problems = []
        for path in production_sources():
            text = path.read_text(encoding='utf-8')
            calls += len(CALL.findall(strip_noise(text)))
            problems += [f'{path.relative_to(ROOT).as_posix()}:{line}' for line in violations(text)]
        self.assertGreaterEqual(calls, MIN_CALL_SITES, 'the scan found too few Coil calls to trust')
        self.assertEqual([], problems, 'pass the app ImageLoader explicitly: imageLoader = ...')


if __name__ == '__main__':
    unittest.main()
