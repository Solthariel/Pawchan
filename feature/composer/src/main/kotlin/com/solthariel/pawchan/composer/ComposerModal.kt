package com.solthariel.pawchan.composer

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.solthariel.pawchan.core.ui.AppDialogStyle
import com.solthariel.pawchan.core.ui.KeepWindowBounds
import com.solthariel.pawchan.core.ui.ModalWindow
import com.solthariel.pawchan.core.ui.focusedWindowKeyboardInset
import com.solthariel.pawchan.core.ui.focusedWindowNavigationPadding
import com.solthariel.pawchan.core.ui.modalLayerSurface

@Composable
internal fun ComposerModal(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    ModalWindow(
        onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        KeepWindowBounds()
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.matchParentSize().pointerInput(onDismiss) { detectTapGestures { onDismiss() } })
            Box(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .focusedWindowNavigationPadding()
                    .padding(AppDialogStyle.screenPadding),
            ) {
                Surface(
                    Modifier
                        .centeredAboveKeyboard(focusedWindowKeyboardInset())
                        .widthIn(max = AppDialogStyle.maxWidth)
                        .fillMaxWidth()
                        .testTag("composer-modal-surface")
                        .modalLayerSurface(AppDialogStyle.shape),
                    shape = AppDialogStyle.shape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 1f),
                    shadowElevation = 6.dp,
                ) {
                    Column(
                        Modifier
                            .verticalScroll(rememberScrollState(), overscrollEffect = null)
                            .pointerInput(Unit) { detectTapGestures { } },
                    ) { content() }
                }
            }
        }
    }
}
