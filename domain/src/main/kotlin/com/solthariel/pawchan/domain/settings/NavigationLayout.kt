package com.solthariel.pawchan.domain.settings

/** Где что стоит: кнопки нижней панели и вкладки «Тредов». По умолчанию всё как было до настройки. */
data class NavigationLayout(
    val bottomBar: List<BottomBarButton> = BottomBarButton.entries,
    /** Порядок вкладок «Тредов» слева направо; копии и загрузки всегда в ⋮, их место в списке не важно. */
    val threads: List<ThreadsHubItem> = ThreadsHubItem.entries,
    /** Вкладки, скрытые с переключателя; скрытая «История» открывается из ⋮. */
    val threadsInMenu: Set<ThreadsHubItem> = emptySet(),
) {
    fun normalized(): NavigationLayout =
        NavigationLayout(
            normalizedBottomBarOrder(bottomBar),
            (threads + ThreadsHubItem.entries).distinct(),
            threadsInMenu.filterTo(linkedSetOf()) { it.tab },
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
