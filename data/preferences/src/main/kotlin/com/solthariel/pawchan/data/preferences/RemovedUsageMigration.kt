package com.solthariel.pawchan.data.preferences

import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences

/** Remove both legacy aggregates and retained identities, without resetting other statistics. */
internal object RemovedUsageMigration : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences): Boolean = currentData.asMap().keys.any(::oldUsageKey)

    override suspend fun migrate(currentData: Preferences): Preferences =
        currentData.toMutablePreferences().apply {
            asMap().keys.filter(::oldUsageKey).forEach { remove(it) }
        }

    override suspend fun cleanUp() = Unit
}

private fun oldUsageKey(key: Preferences.Key<*>): Boolean {
    val parts = key.name.split('|')
    val removedCounter =
        parts.size == REMOVED_USAGE_KEY_PARTS &&
            parts[0] in USAGE_KEY_KINDS &&
            parts[2] in REMOVED_USAGE_METRICS
    return removedCounter || key.name == REMOVED_STICKER_IDS_KEY
}

private val USAGE_KEY_KINDS = setOf("usage", "usage_seen", "usage_unique")

/**
 * Счётчики, которых больше нет: просмотренные посты, редкие счётчики отправки, избранного и скрытий
 * и объём скачанных файлов.
 */
private val REMOVED_USAGE_METRICS =
    setOf(
        "POSTS_VIEWED",
        "REPLIES_SENT",
        "IMAGES_SENT",
        "VIDEOS_SENT",
        "THREADS_FAVORITED",
        "THREADS_HIDDEN",
        "THREADS_AUTO_HIDDEN",
        "STICKERS_HIDDEN",
        "BYTES_DOWNLOADED",
    )

private const val REMOVED_USAGE_KEY_PARTS = 3
private const val REMOVED_STICKER_IDS_KEY = "usage_stickers_seen"
