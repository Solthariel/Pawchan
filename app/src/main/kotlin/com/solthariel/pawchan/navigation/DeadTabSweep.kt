package com.solthariel.pawchan.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.solthariel.pawchan.domain.settings.AutoCloseTabs
import com.solthariel.pawchan.infrastructure.AppStorageViewModel

/** Один просмотр мёртвых вкладок за запуск; пока он не закончился, интерфейс не показывается (см. `shown`). */
@Composable
internal fun BindDeadTabSweep(
    storage: AppStorageViewModel,
    level: AutoCloseTabs?,
) {
    val loaded by storage.workspace.ready.collectAsStateWithLifecycle()
    LaunchedEffect(loaded, level != null) {
        if (loaded && level != null) {
            storage.workspace.closeDeadTabs(level, storage.favoriteAddresses(), System.currentTimeMillis())
        }
    }
}
