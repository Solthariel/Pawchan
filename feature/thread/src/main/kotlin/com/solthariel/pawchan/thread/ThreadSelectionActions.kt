package com.solthariel.pawchan.thread

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalResources
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.solthariel.pawchan.feature.thread.R.string as L

@Composable
internal fun rememberThreadSelectionActions(
    content: ThreadUiState.Content?,
    tools: ThreadToolsState,
    actions: ThreadActions,
    presentation: ThreadPresentation,
    exports: ThreadExportActions,
): ThreadSelectionActions {
    val res = LocalResources.current

    val scope = rememberCoroutineScope()
    val quote: () -> Unit = {
        val selected = tools.selected.toSet()
        scope.launch {
            val text = withContext(Dispatchers.Default) { selected.sorted().joinToString("\n") { ">>$it" } }
            actions.onReplyTo("$text\n")
            tools.clearSelection()
        }
    }
    val report: (() -> Unit)? =
        presentation.reports?.takeIf { it.available }?.let { controller ->
            {
                controller.reset()
                tools.reportTargets = null
                tools.dialog =
                    ThreadDialog.REPORT
            }
        }
    val showHidden: (ThreadPostUi) -> Unit = { post ->
        scope.launch {
            if (post.metadata.contentFilterLabel != null) {
                presentation.postContext?.revealContentFilter?.invoke(post.id)
                return@launch
            }
            val changed =
                presentation.postContext
                    ?.preferences
                    ?.change(PostPreferenceAction.SHOW, post) == true
            if (!changed) tools.notice = res.getString(L.ui_failed_to_show_hidden_post)
        }
    }
    return ThreadSelectionActions(quote.takeIf { presentation.repliesEnabled && content?.closed == false }, {
        if (content !=
            null
        ) {
            exports.screenshot(content)
        }
    }, report, showHidden, hideSelectedAction(content, tools, presentation, scope, res))
}

internal data class ThreadSelectionActions(
    val quote: (() -> Unit)?,
    val screenshot: () -> Unit,
    val report: (() -> Unit)?,
    val showHidden: (ThreadPostUi) -> Unit = {},
    val hide: (() -> Unit)? = null,
)

/** «Скрыть» для всех выделенных постов: уже скрытые пропускаются, запись одна, выделение снимается. */
private fun hideSelectedAction(
    content: ThreadUiState.Content?,
    tools: ThreadToolsState,
    presentation: ThreadPresentation,
    scope: CoroutineScope,
    res: Resources,
): (() -> Unit)? =
    presentation.postContext?.preferences?.let { preferences ->
        {
            val ids = tools.selected.toSet()
            val posts = content?.posts.orEmpty().filter { it.id in ids && !it.metadata.hidden }
            if (posts.isEmpty()) {
                tools.clearSelection()
            } else {
                scope.launch {
                    if (preferences.changeAll(PostPreferenceAction.HIDE, posts)) {
                        tools.notice = res.getString(L.ui_posts_hidden, posts.size)
                        tools.clearSelection()
                    } else {
                        tools.notice = res.getString(L.ui_failed_to_hide_posts)
                    }
                }
            }
        }
    }
