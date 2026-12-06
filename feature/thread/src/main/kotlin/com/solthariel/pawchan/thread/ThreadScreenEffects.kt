package com.solthariel.pawchan.thread

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalResources
import com.solthariel.pawchan.core.ui.rememberCompactNotifier
import com.solthariel.pawchan.feature.thread.R

@Composable
internal fun BindThreadScreenEffects(
    memory: ThreadScreenMemory,
    content: ThreadUiState.Content?,
    actions: ThreadActions,
    exports: ThreadExportActions,
) {
    val notify = rememberCompactNotifier()
    val tools = memory.tools
    val resources = LocalResources.current
    LaunchedEffect(content?.address, content?.presentation?.missingThreadNotice) {
        if ((content?.presentation?.missingThreadNotice ?: 0) > 0) {
            notify(resources.getString(R.string.thread_not_exists))
        }
    }
    DisposableEffect(tools) { onDispose { tools.cancel() } }
    LaunchedEffect(content, tools.flag, tools.searchOpen) {
        if (tools.searchOpen) tools.search(content)
    }
    LaunchedEffect(tools.notice) {
        when (val notice = tools.notice) {
            ARCHIVE_REQUEST -> {
                tools.notice = null
                if (content != null) exports.archive(content)
            }

            null -> {}

            else -> {
                notify(shotNotice(resources, notice))
                tools.notice = null
            }
        }
    }
    BackHandler {
        val target =
            threadBackTarget(
                memory.opened != null,
                tools.dialog != ThreadDialog.NONE,
                tools.selecting,
                tools.searchOpen,
            )
        when (target) {
            ThreadBackTarget.MEDIA -> memory.opened = null
            ThreadBackTarget.DIALOG -> tools.dialog = ThreadDialog.NONE
            ThreadBackTarget.SELECTION -> tools.clearSelection()
            ThreadBackTarget.SEARCH -> tools.closeSearch()
            ThreadBackTarget.ROUTE -> actions.onBack()
        }
    }
}

private fun shotNotice(
    resources: android.content.res.Resources,
    notice: String,
): String =
    when (notice) {
        SHOT_MISSING -> resources.getString(R.string.shot_capture_missing)
        SHOT_WIDTH_CHANGED -> resources.getString(R.string.shot_width_changed)
        SHOT_TOO_LARGE -> resources.getString(R.string.shot_too_large)
        else -> notice
    }
