package com.solthariel.pawchan.composer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import com.solthariel.pawchan.core.ui.PageLoadingIndicator
import com.solthariel.pawchan.domain.posting.EmojiCaptchaOption
import com.solthariel.pawchan.feature.composer.R
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed

@Composable
internal fun ComposerCaptcha(
    state: ComposerCaptchaState,
    progress: ComposerProgressState,
    imageLoader: ImageLoader,
    actions: NewThreadCaptchaActions,
    snapshot: Boolean = false,
) {
    val expired = rememberCaptchaRemainingSeconds(state) == 0L
    val hideSnapshot = snapshot && (!progress.captchaLoading || expired)
    if (state.challenge != null) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .alpha(
                        if (hideSnapshot) {
                            0f
                        } else if (progress.captchaLoading) {
                            CAPTCHA_REFRESH_ALPHA
                        } else {
                            1f
                        },
                    ).then(if (hideSnapshot) Modifier.clearAndSetSemantics { } else Modifier),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ComposerEmojiChallenge(
                    ComposerCaptchaPresentation(
                        state,
                        progress.copy(captchaSelecting = progress.captchaSelecting || expired || snapshot),
                    ),
                    imageLoader,
                    actions.onEmojiSelected,
                )
            }
            if (progress.captchaLoading) {
                PageLoadingIndicator(description = stringResource(R.string.ui_loading_captcha), size = 32.dp)
            }
        }
    }
}

/** Keep the same geometry when the first load or a later request fails. */
@Composable
internal fun ComposerCaptchaPlaceholder(loading: Boolean) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val imageHeight = (maxWidth / CAPTCHA_IMAGE_ASPECT).coerceAtMost(160.dp)
        val gap = CAPTCHA_GAP_DP.dp
        val cell = (maxWidth - gap * (CAPTCHA_COLUMNS - 1)) / CAPTCHA_COLUMNS
        Box(
            Modifier.fillMaxWidth().height(imageHeight + 12.dp + cell * 2 + gap),
            contentAlignment = Alignment.Center,
        ) {
            if (loading) PageLoadingIndicator(description = stringResource(R.string.ui_loading_captcha), size = 32.dp)
        }
    }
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
            modifier = Modifier.fillMaxWidth().height((maxWidth / CAPTCHA_IMAGE_ASPECT).coerceAtMost(160.dp)),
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
        val rows = ((options.size + CAPTCHA_COLUMNS - 1) / CAPTCHA_COLUMNS).coerceAtLeast(2)
        val gap = CAPTCHA_GAP_DP.dp
        val cellSize = (maxWidth - gap * (CAPTCHA_COLUMNS - 1)) / CAPTCHA_COLUMNS
        LazyVerticalGrid(
            columns = GridCells.Fixed(CAPTCHA_COLUMNS),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(cellSize * rows + gap * (rows - 1).coerceAtLeast(0)),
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

private const val CAPTCHA_REFRESH_ALPHA = 0.4f
private const val CAPTCHA_COLUMNS = 4
private const val CAPTCHA_GAP_DP = 8

private const val CAPTCHA_IMAGE_ASPECT = 3f
