package com.solthariel.pawchan.data.database

import android.content.Context
import android.database.sqlite.SQLiteException
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadSnapshot
import com.solthariel.pawchan.domain.search.ThreadTextIndex
import com.solthariel.pawchan.domain.search.threadTextMatchExpression
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** One process-wide index; all SQLite work stays on IO and a storage failure just means "nothing found". */
class SqliteThreadTextIndex internal constructor(
    context: Context,
    name: String = DEFAULT_NAME,
    private val clock: () -> Long = System::currentTimeMillis,
) : ThreadTextIndex {
    private val helper = ThreadTextIndexDatabase(context.applicationContext, name)
    private val mutex = Mutex()
    private var prunedAt: Long? = null

    override suspend fun index(snapshot: ThreadSnapshot) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    val now = clock()
                    helper.writableDatabase.indexThread(snapshot, now)
                    pruneOncePerDay(now)
                } catch (ignored: SQLiteException) {
                    // The index is optional: the next load of the thread retries.
                }
            }
        }
    }

    override suspend fun search(
        query: String,
        limit: Int,
    ): List<ThreadAddress> {
        val match = threadTextMatchExpression(query) ?: return emptyList()
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    helper.readableDatabase.searchThreads(match, limit)
                } catch (ignored: SQLiteException) {
                    emptyList()
                }
            }
        }
    }

    /** Чистка идёт при записи, не чаще раза в сутки: лишних запусков и отдельной службы не нужно. */
    private fun pruneOncePerDay(now: Long) {
        if (!pruneDue(now, prunedAt)) return
        prunedAt = now
        helper.writableDatabase.pruneIndex(now - INDEX_MAX_AGE_MILLIS)
    }

    internal suspend fun indexedPostCount(): Long =
        withContext(Dispatchers.IO) { mutex.withLock { helper.readableDatabase.indexedPostCount() } }

    companion object {
        private const val DEFAULT_NAME = "thread-text-index.db"

        @Volatile
        private var shared: SqliteThreadTextIndex? = null

        fun get(context: Context): SqliteThreadTextIndex =
            shared ?: synchronized(this) {
                shared ?: SqliteThreadTextIndex(context.applicationContext).also { shared = it }
            }
    }
}
