package com.solthariel.pawchan.media

import androidx.compose.runtime.Composable
import com.solthariel.pawchan.core.ui.LocalPostDisplayPreferences

/** Applies to posts, previews and catalog; source lists stay intact for export. */
@Composable
fun visiblePostAttachments(display: PostMediaDisplay): List<MediaAttachmentUi> =
    display.visible(LocalPostDisplayPreferences.current.hideStickers)
