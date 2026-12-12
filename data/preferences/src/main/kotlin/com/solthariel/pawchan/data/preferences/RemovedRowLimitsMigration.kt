package com.solthariel.pawchan.data.preferences

import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences

/** Лимиты строк секций «Тредов» сняты вместе с секциями: их сохранённые значения удаляются из хранилища. */
internal object RemovedRowLimitsMigration : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        currentData.asMap().keys.any { it.name in REMOVED_ROW_LIMIT_KEYS }

    override suspend fun migrate(currentData: Preferences): Preferences =
        currentData.toMutablePreferences().apply {
            asMap().keys.filter { it.name in REMOVED_ROW_LIMIT_KEYS }.forEach { remove(it) }
        }

    override suspend fun cleanUp() = Unit
}

/**
 * Резервная копия прежних версий ещё несёт эти ключи (лимиты секций «Тредов» и порог «Сворачивать после»): при импорте
 * они пропускаются, а не считаются ошибкой.
 */
internal val REMOVED_ROW_LIMIT_KEYS =
    setOf("navigation_pages_limit", "navigation_favorites_limit", "navigation_replies_limit", "app_collapse_lines")
