package com.solthariel.pawchan.settings

import androidx.compose.runtime.staticCompositionLocalOf

/** Внутренняя страница раздела настроек: открывается строкой раздела, назад возвращает в раздел. */
internal enum class SettingsSubpage(
    val section: SettingsSection,
) {
    PROXY(SettingsSection.NETWORK),
    ROLLOVER(SettingsSection.THREADS),
}

/** Строка раздела открывает внутреннюю страницу через это значение; без экрана настроек оно ничего не делает. */
internal val LocalOpenSettingsSubpage = staticCompositionLocalOf<(SettingsSubpage) -> Unit> { {} }
