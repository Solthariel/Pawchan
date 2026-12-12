package com.solthariel.pawchan.settings

/** Просьба другого экрана открыть [section]; после открытия экран настроек вызывает [taken]. */
internal data class SettingsSectionRequest(
    val section: SettingsSection? = null,
    val taken: () -> Unit = {},
)
