package com.solthariel.pawchan.threads

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.pager.PagerState
import kotlin.math.abs

/** [jump] страниц пропускается мгновенно, затем [slide] страница (знак — направление) проезжает анимацией. */
internal class TabScrollPlan(
    val jump: Int,
    val slide: Int,
)

/** Далёкая вкладка листается как соседняя: страницы между ними будто нет. */
internal fun tabScrollPlan(
    from: Int,
    target: Int,
): TabScrollPlan {
    val step = target.compareTo(from)
    return TabScrollPlan(step * (abs(target - from) - 1).coerceAtLeast(0), step)
}

/** Нажатие на заголовок вкладки листает так же плавно, как свайп, и не проматывает промежуточные страницы. */
internal suspend fun PagerState.animateToTab(target: Int) {
    val plan = tabScrollPlan(currentPage, target)
    val page = layoutInfo.pageSize + layoutInfo.pageSpacing
    if (plan.slide == 0) return
    if (page <= 0) {
        animateScrollToPage(target)
        return
    }
    scroll {
        scrollBy((plan.jump * page).toFloat())
        var shown = 0f
        val spec = tween<Float>(TAB_SCROLL_MILLIS, easing = FastOutSlowInEasing)
        animate(0f, (plan.slide * page).toFloat(), animationSpec = spec) { value, _ ->
            scrollBy(value - shown)
            shown = value
        }
    }
    scrollToPage(target)
}

private const val TAB_SCROLL_MILLIS = 320
