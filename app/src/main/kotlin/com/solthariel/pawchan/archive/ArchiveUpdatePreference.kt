package com.solthariel.pawchan.archive

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/** Копия настройки «Обновлять сохранённые копии» для фоновой проверки, которая работает без DataStore UI. */
internal object ArchiveUpdatePreference {
    fun set(
        context: Context,
        enabled: Boolean,
    ) {
        preferences(context).edit { putBoolean(KEY, enabled) }
    }

    fun enabled(context: Context): Boolean = preferences(context).getBoolean(KEY, true)

    /** Когда копии последний раз обновились успешно: общее для фона и открытого приложения. */
    fun lastChecked(context: Context): Long? {
        val stored = preferences(context)
        return if (stored.contains(LAST_CHECKED)) stored.getLong(LAST_CHECKED, 0L) else null
    }

    fun markChecked(
        context: Context,
        now: Long,
    ) {
        preferences(context).edit { putLong(LAST_CHECKED, now) }
    }

    private fun preferences(context: Context): SharedPreferences {
        val app = context.applicationContext
        return app.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    }

    private const val KEY = "update_saved_copies"
    private const val LAST_CHECKED = "copies_last_checked"
    private const val PREFERENCES_NAME = "archive_updates"
}
