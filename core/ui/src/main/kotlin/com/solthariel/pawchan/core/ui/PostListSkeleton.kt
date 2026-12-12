package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * Каркас постов в цветах темы: показывается вместо спиннера везде, где грузятся посты.
 * Неподвижный и без анимации; [posts] ограничивает число заглушек (для превью хватает пары).
 */
@Composable
fun PostListSkeleton(
    modifier: Modifier = Modifier,
    posts: Int = SKELETON_POST_COUNT,
) {
    val shade = skeletonShade()
    val shown = SKELETON_POSTS.take(posts.coerceIn(1, SKELETON_POST_COUNT))
    Column(modifier) {
        shown.forEachIndexed { index, post ->
            SkeletonPost(post, shade)
            PostSeparator(index, shown.lastIndex)
        }
    }
}

/** The one colour of every still placeholder block, so all skeletons in the app look alike. */
@Composable
fun skeletonShade(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = SKELETON_ALPHA)

private class SkeletonShape(
    val withImage: Boolean,
    val lines: List<Float>,
)

@Composable
private fun SkeletonPost(
    shape: SkeletonShape,
    shade: Color,
) {
    Column(Modifier.fillMaxWidth().padding(POST_PADDING), verticalArrangement = Arrangement.spacedBy(POST_GAP)) {
        SkeletonBar(HEADER_FRACTION, shade)
        if (shape.withImage) {
            // Превью той же ширины и формы, что в настоящем посте: четыре в ряд, зазор 6 dp, углы 8 dp.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MEDIA_GAP)) {
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .testTag(SKELETON_IMAGE_TAG)
                        .background(shade, RoundedCornerShape(IMAGE_RADIUS)),
                )
                repeat(SKELETON_MEDIA_COLUMNS - 1) { Spacer(Modifier.weight(1f)) }
            }
        }
        shape.lines.forEach { fraction -> SkeletonBar(fraction, shade) }
    }
}

@Composable
private fun SkeletonBar(
    fraction: Float,
    shade: Color,
) {
    Box(Modifier.fillMaxWidth(fraction).height(LINE_HEIGHT).background(shade, RoundedCornerShape(3.dp)))
}

/** Неравномерные, но постоянные посты: через один с картинкой, от одной до четырёх строк, последняя короче. */
private val SKELETON_POSTS =
    List(SKELETON_POST_COUNT) { index ->
        val lines = 1 + (index * SKELETON_LINE_STEP) % SKELETON_MAX_LINES
        SkeletonShape(
            withImage = index % 2 == 0,
            lines = List(lines) { line -> if (line == lines - 1) SKELETON_LAST_LINE else 1f },
        )
    }

private const val SKELETON_POST_COUNT = 6
private const val SKELETON_MAX_LINES = 4
private const val SKELETON_LINE_STEP = 3
private const val SKELETON_LAST_LINE = 0.6f
private const val SKELETON_ALPHA = 0.08f
private const val HEADER_FRACTION = 0.4f
private val LINE_HEIGHT = 10.dp

/** Поля поста и зазор между его частями, как у настоящего поста в треде. */
private val POST_PADDING = 8.dp
private val POST_GAP = 6.dp

/** Сетка превью та же, что у PostAttachments: столько же колонок, тот же зазор и скругление. */
private const val SKELETON_MEDIA_COLUMNS = 4
private val MEDIA_GAP = 6.dp
private val IMAGE_RADIUS = 8.dp

/** Тег превью заглушки: по нему тест меряет его ширину. */
const val SKELETON_IMAGE_TAG = "skeleton-image"
