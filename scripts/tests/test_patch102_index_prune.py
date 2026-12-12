import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DB = ROOT / "data/database/src/main/kotlin/com/solthariel/pawchan/data/database"


def read(path):
    return Path(path).read_text(encoding="utf-8")


class IndexPruneTests(unittest.TestCase):
    def test_an_unopened_thread_leaves_posts_and_record_after_ninety_days(self):
        db = read(DB / "ThreadTextIndexDatabase.kt")
        self.assertIn("INDEX_MAX_AGE_MILLIS = 90L", db)
        self.assertIn("touched INTEGER NOT NULL DEFAULT 0", db)
        self.assertIn("DELETE FROM posts WHERE (site, board, thread) IN", db)
        self.assertIn("DELETE FROM indexed WHERE touched < ?", db)
        self.assertIn("UPDATE indexed SET touched = ? WHERE site = ?", db)

    def test_version_one_is_migrated_without_losing_the_built_index(self):
        db = read(DB / "ThreadTextIndexDatabase.kt")
        self.assertIn("SQLiteOpenHelper(context, name, null, 2)", db)
        upgrade = db[db.index("override fun onUpgrade"):]
        self.assertIn("ALTER TABLE indexed ADD COLUMN touched", upgrade)
        self.assertLess(upgrade.index("ALTER TABLE"), upgrade.index("DROP TABLE"))

    def test_the_prune_runs_with_a_write_not_more_than_once_a_day(self):
        index = read(DB / "SqliteThreadTextIndex.kt")
        self.assertIn("pruneOncePerDay(now)", index)
        schedule = read(DB / "IndexPruneSchedule.kt")
        self.assertIn("PRUNE_INTERVAL_MILLIS = 24L", schedule)
        self.assertIn("if (!pruneDue(now, prunedAt)) return", index)
        self.assertIn("private val clock: () -> Long = System::currentTimeMillis", index)


if __name__ == "__main__":
    unittest.main()
