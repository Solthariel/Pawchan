package com.solthariel.pawchan.domain.settings

/** Navigation: bar transparency, the order of bar buttons and «Треды» tabs, keyboard auto-open, forum swipe. */
data class NavigationPreferences(
    val bottomBarTransparencyPercent: Int = DEFAULT_BOTTOM_BAR_TRANSPARENCY,
    val topBarTransparencyPercent: Int = DEFAULT_TOP_BAR_TRANSPARENCY,
    /** Порядок кнопок нижней панели и вкладок «Тредов»; по умолчанию — как было всегда. */
    val layout: NavigationLayout = NavigationLayout(),
    /** Автооткрытие клавиатуры по типам полей. */
    val keyboard: KeyboardPreferences = KeyboardPreferences(),
    /** Боковой свайп в каталоге и на «Досках» переключает форум; по умолчанию выключен. */
    val forumSwipe: Boolean = DEFAULT_FORUM_SWIPE,
    /** Компактные превью вместо значков источников в списках тредов. */
    val threadPreviews: Boolean = DEFAULT_THREAD_PREVIEWS,
    /** Кнопка «Треды» открывает боковую панель вместо полного экрана. */
    val threadsPanel: Boolean = false,
) {
    fun normalized(): NavigationPreferences =
        copy(
            bottomBarTransparencyPercent = bottomBarTransparencyPercent.coerceIn(0, MAX_TRANSPARENCY_PERCENT),
            topBarTransparencyPercent = topBarTransparencyPercent.coerceIn(0, MAX_TRANSPARENCY_PERCENT),
            layout = layout.normalized(),
        )

    /** Кнопки нижней панели слева направо. */
    val bottomBarOrder: List<BottomBarButton> get() = layout.bottomBar

    companion object {
        const val DEFAULT_FORUM_SWIPE = false
        const val DEFAULT_THREAD_PREVIEWS = true
        const val DEFAULT_BOTTOM_BAR_TRANSPARENCY = 20
        const val DEFAULT_TOP_BAR_TRANSPARENCY = 0
        const val MAX_TRANSPARENCY_PERCENT = 100
    }
}

/** Кнопки нижней панели; [id] хранится в настройках, имена значений можно менять. */
enum class BottomBarButton(
    val id: String,
) {
    CATALOG("catalog"),
    THREADS("threads"),
    BOARDS("boards"),
    SETTINGS("settings"),
    WRITE("write"),
}

/** Каждая кнопка ровно один раз: неизвестные и повторы отбрасываются, недостающие встают в конец. */
fun normalizedBottomBarOrder(order: List<BottomBarButton>) = (order + BottomBarButton.entries).distinct()

fun parseBottomBarOrder(value: String): List<BottomBarButton> =
    normalizedBottomBarOrder(
        value.split(',').mapNotNull { id -> BottomBarButton.entries.firstOrNull { it.id == id.trim() } },
    )

fun List<BottomBarButton>.bottomBarOrderValue(): String = normalizedBottomBarOrder(this).joinToString(",") { it.id }

fun validMirrorHost(value: String): Boolean =
    value.length in MIN_HOST_LENGTH..MAX_HOST_LENGTH && value == value.lowercase() && value.split('.').size >= 2 &&
        value.split('.').all { part ->
            part.isNotEmpty() && part.length <= MAX_LABEL_LENGTH && part.first().isLetterOrDigit() &&
                part.last().isLetterOrDigit() && part.all { it in 'a'..'z' || it in '0'..'9' || it == '-' }
        }

private const val MIN_HOST_LENGTH = 4
private const val MAX_HOST_LENGTH = 253
private const val MAX_LABEL_LENGTH = 63
