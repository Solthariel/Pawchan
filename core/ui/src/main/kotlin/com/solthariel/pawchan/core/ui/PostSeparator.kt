package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** How far the default divider stays from both screen edges; the quick threads strip lines its icons up on it. */
val POST_SEPARATOR_INSET: Dp = 8.dp

/**
 * A divider belongs between list items, never inside a post or at a preview's outer edges.
 * It fills its whole-pixel box instead of drawing a 1dp stroke: on fractional densities a stroke leaves a
 * half-covered pixel row, which the screen and the threadshot round differently.
 * [start] moves only the left end: lists with a leading picture start the line under the title, not the picture.
 */
@Composable
fun PostSeparator(
    index: Int,
    lastIndex: Int,
    inset: Dp = POST_SEPARATOR_INSET,
    start: Dp = inset,
) {
    if (index < lastIndex) {
        Box(
            Modifier
                .padding(start = start, end = inset)
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant)
                .testTag("post-list-divider"),
        )
    }
}
