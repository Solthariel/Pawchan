package com.solthariel.pawchan.composer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import com.solthariel.pawchan.core.ui.skeletonShade
import com.solthariel.pawchan.domain.posting.EmojiCaptchaOption
import com.solthariel.pawchan.feature.composer.R
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed

@Composable
internal fun ComposerCaptcha(
    state: ComposerCaptchaState,
    progress: ComposerProgressState,
    imageLoader: ImageLoader,
    actions: NewThreadCaptchaActions,
) {
    val expired = rememberCaptchaRemainingSeconds(state) == 0L
    if (state.challenge != null) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(CAPTCHA_SECTION_GAP)) {
            val selecting = progress.captchaSelecting || expired
            ComposerEmojiChallenge(
                ComposerCaptchaPresentation(state, progress.copy(captchaSelecting = selecting)),
                imageLoader,
                actions.onEmojiSelected,
            )
        }
    }
}

/**
 * A still skeleton with the exact geometry of a challenge. It stands in whenever the challenge is missing
 * (loading, refreshing, rejected, waiting for the answer), so the dialog never changes size and nothing blinks.
 */
@Composable
internal fun ComposerCaptchaPlaceholder(rows: Int = CAPTCHA_MIN_ROWS) {
    val shade = skeletonShade()
    val description = stringResource(R.string.ui_loading_captcha)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .testTag(CAPTCHA_PLACEHOLDER_TAG)
            .semantics { contentDescription = description },
    ) {
        // Read once here: nested Column and Box scopes cannot see the maxWidth of this BoxWithConstraints.
        val width = maxWidth
        Column(verticalArrangement = Arrangement.spacedBy(CAPTCHA_SECTION_GAP)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(captchaImageHeight(width))
                    .background(shade, RoundedCornerShape(CAPTCHA_IMAGE_CORNER)),
            )
            Column(
                Modifier.fillMaxWidth().height(captchaGridHeight(width, rows)),
                verticalArrangement = Arrangement.spacedBy(CAPTCHA_GAP_DP.dp),
            ) {
                repeat(rows) { CaptchaPlaceholderRow(shade) }
            }
        }
    }
}

@Composable
private fun CaptchaPlaceholderRow(shade: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CAPTCHA_GAP_DP.dp)) {
        repeat(CAPTCHA_COLUMNS) {
            Box(Modifier.weight(1f).aspectRatio(1f).background(shade, RoundedCornerShape(CAPTCHA_CELL_CORNER)))
        }
    }
}

/** Rows of the option grid; a challenge is at least two rows tall even when the server sends fewer options. */
internal fun captchaRows(options: Int): Int {
    val needed = (options + CAPTCHA_COLUMNS - 1) / CAPTCHA_COLUMNS
    return needed.coerceAtLeast(CAPTCHA_MIN_ROWS)
}

private fun captchaImageHeight(width: Dp): Dp = (width / CAPTCHA_IMAGE_ASPECT).coerceAtMost(CAPTCHA_IMAGE_MAX_HEIGHT)

private fun captchaGridHeight(
    width: Dp,
    rows: Int,
): Dp {
    val gap = CAPTCHA_GAP_DP.dp
    val cell = (width - gap * (CAPTCHA_COLUMNS - 1)) / CAPTCHA_COLUMNS
    return cell * rows + gap * (rows - 1).coerceAtLeast(0)
}

@Composable
private fun ComposerEmojiChallenge(
    state: ComposerCaptchaPresentation,
    imageLoader: coil3.ImageLoader,
    onEmojiSelected: (Int) -> Unit,
) {
    val captcha = requireNotNull(state.captcha)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        AsyncImage(
            model = captcha.taskImage,
            imageLoader = imageLoader,
            contentDescription = stringResource(R.string.captcha_image),
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().height(captchaImageHeight(maxWidth)),
        )
    }
    CaptchaOptionsGrid(state.data.keyboard, imageLoader, !state.selectionEnabled, onEmojiSelected)
}

@Composable
private fun CaptchaOptionsGrid(
    options: List<EmojiCaptchaOption?>,
    imageLoader: ImageLoader,
    selecting: Boolean,
    onEmojiSelected: (Int) -> Unit,
) {
    val colors = CardDefaults.cardColors()
    val stableColors =
        colors.copy(disabledContainerColor = colors.containerColor, disabledContentColor = colors.contentColor)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val rows = captchaRows(options.size)
        val gap = CAPTCHA_GAP_DP.dp
        LazyVerticalGrid(
            columns = GridCells.Fixed(CAPTCHA_COLUMNS),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(captchaGridHeight(maxWidth, rows)),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalArrangement = Arrangement.spacedBy(gap),
            userScrollEnabled = false,
        ) {
            gridItemsIndexed(
                items = options,
                key = { index, _ -> index },
                contentType = { _, option -> if (option == null) "empty" else "emoji" },
            ) { index, option ->
                if (option == null) {
                    Spacer(Modifier.fillMaxWidth().aspectRatio(1f))
                } else {
                    Card(
                        onClick = { onEmojiSelected(option.number) },
                        enabled = !selecting,
                        colors = stableColors,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    ) {
                        EmojiImage(
                            option.image,
                            imageLoader,
                            stringResource(R.string.captcha_emoji_option, index + 1),
                            Modifier.fillMaxSize().padding(4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmojiImage(
    image: ByteArray,
    imageLoader: coil3.ImageLoader,
    description: String,
    modifier: Modifier = Modifier,
) {
    AsyncImage(
        model = image,
        imageLoader = imageLoader,
        contentDescription = description,
        modifier = modifier,
    )
}

internal const val CAPTCHA_PLACEHOLDER_TAG = "captcha-placeholder"
private const val CAPTCHA_COLUMNS = 4
private const val CAPTCHA_MIN_ROWS = 2
private const val CAPTCHA_GAP_DP = 8
private val CAPTCHA_SECTION_GAP = 12.dp
private val CAPTCHA_IMAGE_MAX_HEIGHT = 160.dp
private val CAPTCHA_IMAGE_CORNER = 8.dp
private val CAPTCHA_CELL_CORNER = 12.dp

private const val CAPTCHA_IMAGE_ASPECT = 3f
