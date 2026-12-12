package com.solthariel.pawchan.domain.settings

/** Где что стоит: кнопки нижней панели, вкладки «Тредов» и полоска быстрых вкладок. По умолчанию всё как было. */
data class NavigationLayout(
    val bottomBar: List<BottomBarButton> = BottomBarButton.entries,
    /** Порядок вкладок «Тредов» слева направо; копии и загрузки всегда в ⋮, их место в списке не важно. */
    val threads: List<ThreadsHubItem> = ThreadsHubItem.entries,
    /** Вкладки, скрытые с переключателя; скрытая «История» открывается из ⋮. */
    val threadsInMenu: Set<ThreadsHubItem> = emptySet(),
    /** Порядок форумов в переключателе, id сайтов; пусто: как зарегистрированы. */
    val forums: List<String> = emptyList(),
    /** Форумы, спрятанные из переключателя; по прямой ссылке они открываются как раньше. */
    val hiddenForums: Set<String> = emptySet(),
    /** Полоска быстрых вкладок над нижней панелью в треде. */
    val quickThreads: QuickThreads = QuickThreads(),
) {
    fun normalized(): NavigationLayout =
        NavigationLayout(
            normalizedBottomBarOrder(bottomBar),
            (threads + ThreadsHubItem.entries).distinct(),
            threadsInMenu.filterTo(linkedSetOf()) { it.tab },
            forums.filter { it.isNotBlank() }.distinct(),
            hiddenForums.filterTo(linkedSetOf()) { it.isNotBlank() },
            quickThreads,
        )
}

/** Разделы «Тредов»; [id] хранится в настройках. [tab] — вкладка переключателя, иначе пункт меню ⋮. */
enum class ThreadsHubItem(
    val id: String,
    val tab: Boolean,
) {
    PAGES("pages", true),
    FAVORITES("favorites", true),
    REPLIES("replies", true),
    HISTORY("history", true),
    COPIES("copies", false),
    DOWNLOADS("downloads", false),
}

fun parseThreadsHubItems(value: String): List<ThreadsHubItem> =
    value
        .split(',')
        .mapNotNull { id -> ThreadsHubItem.entries.firstOrNull { it.id == id.trim() } }
        .distinct()

fun Collection<ThreadsHubItem>.threadsHubValue(): String = joinToString(",") { it.id }
