package com.solthariel.pawchan.backup

import androidx.annotation.StringRes
import com.solthariel.pawchan.R.string as L

internal enum class BackupSection(
    @param:StringRes val label: Int,
) {
    SETTINGS(L.ui_backup_settings),
    FAVORITES(L.ui_backup_favorites),
    FILTERS(L.ui_backup_filters),
    HIDDEN(L.ui_backup_hidden_threads),
    HISTORY(L.ui_backup_visit_history),
    OWN_POSTS(L.ui_backup_own_posts),
}

internal val DEFAULT_BACKUP_SECTIONS =
    setOf(
        BackupSection.SETTINGS,
        BackupSection.FAVORITES,
        BackupSection.FILTERS,
        BackupSection.HIDDEN,
    )
