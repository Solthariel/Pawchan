package com.solthariel.pawchan.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import com.solthariel.pawchan.domain.settings.AppSettingsRepository
import com.solthariel.pawchan.domain.settings.NavigationLayout
import com.solthariel.pawchan.settings.withThreadsTabs
import kotlinx.coroutines.launch

/** «Треды → ⋮ → Отображение списков» сохраняет порядок и видимость вкладок так же, как строка в настройках. */
@Composable
internal fun rememberThreadsTabsUpdate(repository: AppSettingsRepository?): (NavigationLayout) -> Unit {
    val scope = rememberCoroutineScope()
    return { chosen -> scope.launch { repository?.updateAppSettings { it.withThreadsTabs(chosen) } } }
}
