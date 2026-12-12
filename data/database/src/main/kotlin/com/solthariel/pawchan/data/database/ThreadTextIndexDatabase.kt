package com.solthariel.pawchan.data.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.solthariel.pawchan.domain.model.BoardPost
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadSnapshot

private const val MAX_INDEXED_POSTS = 3_000
private const val SCAN_LIMIT = 2_000

/** Тред, который не открывали дольше этого, уходит из индекса: без чистки он рос бы бесконечно. */
internal const val INDEX_MAX_AGE_MILLIS = 90L * 24L * 60L * 60L * 1000L

/** Separate database: the index can always be rebuilt, so it never touches workspace or Room storage. */
internal class ThreadTextIndexDatabase(
    context: Context,
    name: String,
) : SQLiteOpenHelper(context, name, null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE VIRTUAL TABLE posts USING fts4(site, board, thread, post, body, tokenize=unicode61, " +
                "notindexed=site, notindexed=board, notindexed=thread, notindexed=post)",
        )
        db.execSQL(
            "CREATE TABLE indexed (site TEXT NOT NULL, board TEXT NOT NULL, thread INTEGER NOT NULL, " +
                "last_post INTEGER NOT NULL, touched INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(site, board, thread))",
        )
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int,
    ) {
        if (oldVersion == 1) {
            // Построенный индекс остаётся: старым записям ставится «сегодня», чистка начнёт считать от этого дня.
            db.execSQL("ALTER TABLE indexed ADD COLUMN touched INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE indexed SET touched = ?", arrayOf<Any?>(System.currentTimeMillis()))
        } else {
            db.execSQL("DROP TABLE IF EXISTS posts")
            db.execSQL("DROP TABLE IF EXISTS indexed")
            onCreate(db)
        }
    }
}

/** Only posts newer than the last indexed one are added, so a refresh of a long thread costs almost nothing. */
internal fun SQLiteDatabase.indexThread(
    snapshot: ThreadSnapshot,
    now: Long,
) {
    val thread = snapshot.address
    val site = thread.board.site.value
    val board = thread.board.board.value
    val id = thread.thread.value
    val last = lastIndexedPost(site, board, id)
    val fresh = snapshot.posts.filter { it.address.post.value > last }.take(MAX_INDEXED_POSTS)
    if (fresh.isEmpty()) {
        execSQL(
            "UPDATE indexed SET touched = ? WHERE site = ? AND board = ? AND thread = ?",
            arrayOf<Any?>(now, site, board, id),
        )
        return
    }
    beginTransaction()
    try {
        fresh.forEach { post ->
            val text = indexedText(snapshot, post)
            if (text.isNotBlank()) {
                execSQL(
                    "INSERT INTO posts(site, board, thread, post, body) VALUES (?, ?, ?, ?, ?)",
                    arrayOf<Any?>(site, board, id, post.address.post.value, text),
                )
            }
        }
        val newest = fresh.maxOf { it.address.post.value }
        execSQL(
            "INSERT OR REPLACE INTO indexed(site, board, thread, last_post, touched) VALUES (?, ?, ?, ?, ?)",
            arrayOf<Any?>(site, board, id, newest, now),
        )
        setTransactionSuccessful()
    } finally {
        endTransaction()
    }
}

/** The opening post is searchable by the subject of the thread as well. */
private fun indexedText(
    snapshot: ThreadSnapshot,
    post: BoardPost,
): String {
    val body = post.content.document.plainText
    val opening = post.address.post.value == snapshot.address.thread.value
    return if (opening) listOfNotNull(snapshot.subject, body).joinToString("\n") else body
}

private fun SQLiteDatabase.lastIndexedPost(
    site: String,
    board: String,
    thread: Long,
): Long =
    rawQuery(
        "SELECT last_post FROM indexed WHERE site = ? AND board = ? AND thread = ?",
        arrayOf(site, board, thread.toString()),
    ).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else 0L }

internal fun SQLiteDatabase.searchThreads(
    match: String,
    limit: Int,
): List<ThreadAddress> {
    val found = LinkedHashSet<ThreadAddress>()
    val sql = "SELECT site, board, thread FROM posts WHERE posts MATCH ? LIMIT $SCAN_LIMIT"
    rawQuery(sql, arrayOf(match)).use { cursor ->
        while (cursor.moveToNext() && found.size < limit) {
            storedThreadAddress(cursor.getString(0), cursor.getString(1), cursor.getLong(2))?.let(found::add)
        }
    }
    return found.toList()
}

internal fun SQLiteDatabase.indexedPostCount(): Long =
    rawQuery("SELECT COUNT(*) FROM posts", null).use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else 0L }

/** Убирает из индекса треды, которые не открывали с [cutoff]: и посты, и запись о них. */
internal fun SQLiteDatabase.pruneIndex(cutoff: Long) {
    beginTransaction()
    try {
        execSQL(
            "DELETE FROM posts WHERE (site, board, thread) IN " +
                "(SELECT site, board, thread FROM indexed WHERE touched < ?)",
            arrayOf<Any?>(cutoff),
        )
        execSQL("DELETE FROM indexed WHERE touched < ?", arrayOf<Any?>(cutoff))
        setTransactionSuccessful()
    } finally {
        endTransaction()
    }
}
