package com.solthariel.pawchan.media.video

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.media.R

/**
 * Neutral placeholder of a video page: while its thumbnail loads, on missing URLs and after both loaders fail.
 * The viewer keeps no frame of a video that was left, so no other picture can appear here.
 */
@Composable
internal fun VideoPosterFallback() {
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.thumbnail_pending),
            contentDescription = stringResource(R.string.video_loading),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(POSTER_PLACEHOLDER_SIZE.dp),
        )
    }
}

private const val POSTER_PLACEHOLDER_SIZE = 48
