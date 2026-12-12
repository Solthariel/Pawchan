import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
SKIP = {"build", ".git", ".gradle", "check-reports"}


def kotlin_sources():
    for path in ROOT.rglob("*.kt"):
        if SKIP.isdisjoint(path.relative_to(ROOT).parts) and "/src/main/" in path.as_posix():
            yield path


class SqlBindArgsTypedTest(unittest.TestCase):
    def test_bind_arguments_of_execSQL_name_their_element_type(self):
        """arrayOf(String, Long, ...) is inferred as Comparable & Serializable, which Kotlin 2 rejects at build time."""
        bad = []
        for path in kotlin_sources():
            lines = path.read_text(encoding="utf-8").splitlines()
            for number, line in enumerate(lines):
                if re.search(r"\barrayOf\(", line) and "execSQL(" in "\n".join(lines[max(0, number - 3) : number + 1]):
                    bad.append(f"{path.relative_to(ROOT).as_posix()}:{number + 1}")
        self.assertEqual([], bad, "write arrayOf<Any?>(...) for the bind arguments of execSQL")

    def test_the_text_index_binds_posts_as_any(self):
        source = (
            ROOT / "data/database/src/main/kotlin/com/solthariel/pawchan/data/database/ThreadTextIndexDatabase.kt"
        ).read_text(encoding="utf-8")
        self.assertIn("arrayOf<Any?>(site, board, id, post.address.post.value, text)", source)
        self.assertIn("arrayOf<Any?>(site, board, id, newest, now)", source)


if __name__ == "__main__":
    unittest.main()
