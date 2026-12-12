"""Patch 53: offline full-text search over the posts that were already loaded (history, favorites, pages)."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = 'app/src/main/kotlin/com/solthariel/pawchan/'
DB = 'data/database/src/main/kotlin/com/solthariel/pawchan/data/database/'


def text(path):
    return (ROOT / path).read_text(encoding='utf-8')


class ThreadTextSearchTests(unittest.TestCase):
    def test_the_index_is_a_separate_fts4_database_and_room_is_untouched(self):
        helper = text(DB + 'ThreadTextIndexDatabase.kt')
        self.assertIn('CREATE VIRTUAL TABLE posts USING fts4', helper)
        self.assertIn('tokenize=unicode61', helper)
        self.assertIn('notindexed=thread', helper)
        room = text(DB + 'PawchanDatabase.kt')
        self.assertIn('version = 2', room)
        self.assertNotIn('ThreadText', room)

    def test_only_new_posts_are_indexed_and_the_subject_belongs_to_the_opening_post(self):
        helper = text(DB + 'ThreadTextIndexDatabase.kt')
        self.assertIn('it.address.post.value > last', helper)
        self.assertIn('listOfNotNull(snapshot.subject, body)', helper)

    def test_the_wrapper_keeps_the_reporting_interface_the_thread_screen_asks_for_by_type(self):
        wrapper = text(APP + 'infrastructure/IndexingThreadRepository.kt')
        self.assertIn(') : ReportingThreadRepository by delegate {', wrapper)
        self.assertIn('private val delegate: ReportingThreadRepository,', wrapper)
        network = text(APP + 'infrastructure/ForumNetwork.kt')
        self.assertIn('IndexingThreadRepository(', network)
        self.assertIn('MissingAwareThreadRepository(SiteThreadRouter(routes), deleted)', network)
        self.assertIn('SqliteThreadTextIndex.get(context)', text(APP + 'infrastructure/AppNetworkStack.kt'))

    def test_every_list_that_the_search_filters_counts_the_text_hits(self):
        screen = text(APP + 'threads/ThreadsScreen.kt')
        self.assertIn('input.matching(term, textSearch)', screen)
        self.assertIn('shown.addresses(tab, term, text)', screen)
        self.assertIn('historyEntries(history.state, term, text)', screen)
        self.assertIn('address in text.hits', screen)
        history = text(APP + 'library/HistoryScreen.kt')
        self.assertIn('historyEntries(state, searchTerm, textSearch)', history)
        self.assertIn('address in text.hits', history)

    def test_the_query_is_quoted_and_the_hits_are_debounced(self):
        query = text('domain/src/main/kotlin/com/solthariel/pawchan/domain/search/ThreadTextQuery.kt')
        self.assertIn('"\\"$it*\\""', query)
        hits = text(APP + 'library/ThreadTextHits.kt')
        self.assertIn('delay(SEARCH_DEBOUNCE_MILLIS)', hits)

    def test_the_tests_and_the_contract_are_in_place(self):
        unit = text('domain/src/test/kotlin/com/solthariel/pawchan/domain/search/ThreadTextQueryTest.kt')
        for name in ('everyWordBecomesAQuotedPrefix', 'searchOperatorsAreQuotedAwayNotInterpreted',
                     'aQueryWithoutALongEnoughWordFindsNothing'):
            self.assertIn(f'fun {name}()', unit)
        device = text('data/database/src/androidTest/kotlin/com/solthariel/pawchan/data/database/'
                      'ThreadTextIndexRuntimeTest.kt')
        for name in ('aPrefixFindsThePostWhateverTheCase', 'aSecondLoadAddsOnlyThePostsThatAreNew',
                     'theSubjectOfTheThreadFindsItsOpeningPost'):
            self.assertIn(f'fun {name}()', device)
        suite = text('data/database/src/androidTest/kotlin/com/solthariel/pawchan/data/database/DatabaseDeviceSuite.kt')
        self.assertIn('ThreadTextIndexRuntimeTest::class', suite)
        contract = ' '.join(text('docs/contracts/UI_BEHAVIOR.md').split())
        self.assertIn('ищет не только по названию, но и по тексту постов, которые приложение уже загружало', contract)


if __name__ == '__main__':
    unittest.main()
