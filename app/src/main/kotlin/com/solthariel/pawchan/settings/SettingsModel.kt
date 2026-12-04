package com.solthariel.pawchan.settings

import androidx.compose.runtime.Composable
import com.solthariel.pawchan.core.ui.UiIconKind

/** Разделы главного списка настроек: значок, название и серое описание содержимого в одну строку. */
internal enum class SettingsSection(
    val icon: UiIconKind,
    val title: String,
    val summary: String,
) {
    GENERAL(UiIconKind.TUNE, "Общие", "Запуск, чтение и блокировка"),
    INTERFACE(UiIconKind.PALETTE, "Интерфейс", "Язык, тема, шрифт и панели"),
    THREADS(UiIconKind.FORUM, "Треды и каталог", "Посты, обновление и уведомления"),
    MEDIA(UiIconKind.IMAGE, "Медиа", "Видео, галерея и загрузки"),
    POSTING(UiIconKind.SEND, "Отправка", "Форма ответа и вложения"),
    AUTOHIDE(UiIconKind.FILTER, "Автоскрытие", "Правила скрытия постов и тредов"),
    NETWORK(UiIconKind.PUBLIC, "Сеть", "Зеркало сайта и прокси"),
    STORAGE(UiIconKind.STORAGE, "Хранилище", "Кэш и резервные копии"),
    ABOUT(UiIconKind.INFO, "О программе", "Версия, обновления и статистика"),
}

/** Страница настроек: список разделов, раздел или экран прокси внутри «Сети». */
internal data class SettingsPage(
    val section: SettingsSection?,
    val proxy: Boolean = false,
)

/** Строка настройки; [title] же участвует в поиске. */
internal sealed interface SettingsItem {
    val title: String

    data class Toggle(
        override val title: String,
        val summary: String?,
        val checked: Boolean,
        val onChange: (Boolean) -> Unit,
    ) : SettingsItem

    /** Выбор из списка: текущее значение серым, варианты — в общем диалоге выбора. */
    data class Choice(
        override val title: String,
        val options: List<String>,
        val selected: Int,
        val onSelect: (Int) -> Unit,
    ) : SettingsItem

    data class Scale(
        override val title: String,
        val value: Int,
        val range: IntRange,
        val unit: String,
        val preview: Boolean,
        val endLabel: String? = null,
        val onChange: (Int) -> Unit,
    ) : SettingsItem

    /** Значение только для чтения или действие; [danger] — красное. */
    data class Action(
        override val title: String,
        val summary: String?,
        val danger: Boolean = false,
        val onClick: (() -> Unit)? = null,
    ) : SettingsItem

    data class Custom(
        override val title: String,
        val content: @Composable () -> Unit,
    ) : SettingsItem
}

internal data class SettingsGroup(
    val title: String,
    val items: List<SettingsItem>,
)

/** Поиск по названиям настроек во всех разделах. */
internal fun searchSettings(
    query: String,
    sections: Map<SettingsSection, List<SettingsGroup>>,
): List<SettingsGroup> {
    val needle = query.trim()
    if (needle.isEmpty()) return emptyList()
    return sections.mapNotNull { (section, groups) ->
        val found = groups.flatMap { it.items }.filter { it.title.contains(needle, ignoreCase = true) }
        found.takeIf { it.isNotEmpty() }?.let { SettingsGroup(section.title, it) }
    }
}
