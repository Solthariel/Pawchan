package com.solthariel.pawchan.boards

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.domain.settings.NavigationPreferences
import kotlin.math.abs

/** «Треды и каталог → Каталог → Смена форума свайпом»; выключено — боковой жест не перехватывается. */
internal val LocalForumSwipe = staticCompositionLocalOf { NavigationPreferences.DEFAULT_FORUM_SWIPE }

@Composable
internal fun Modifier.forumSwipeGesture(onSwipe: ((BoardSwipeDirection) -> Unit)?): Modifier {
    val action = if (LocalForumSwipe.current) onSwipe else null
    val currentAction = rememberUpdatedState(action)
    val threshold = with(LocalDensity.current) { BOARD_SWIPE_THRESHOLD.toPx() }
    return pointerInput(action != null, threshold) {
        if (action == null) return@pointerInput
        var horizontalDistance = 0f
        var handled = false
        detectHorizontalDragGestures(
            onHorizontalDrag = { _, dragAmount ->
                if (!handled) {
                    horizontalDistance += dragAmount
                    if (abs(horizontalDistance) >= threshold) {
                        handled = true
                        currentAction.value?.invoke(
                            if (horizontalDistance < 0f) {
                                BoardSwipeDirection.NEXT
                            } else {
                                BoardSwipeDirection.PREVIOUS
                            },
                        )
                    }
                }
            },
            onDragEnd = {
                horizontalDistance = 0f
                handled = false
            },
            onDragCancel = {
                horizontalDistance = 0f
                handled = false
            },
        )
    }
}

private val BOARD_SWIPE_THRESHOLD = 48.dp
