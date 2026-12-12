package com.solthariel.pawchan.thread

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.ui.ActionMenuItem
import com.solthariel.pawchan.core.ui.AppDialog
import com.solthariel.pawchan.core.ui.CompactNotifier
import com.solthariel.pawchan.core.ui.UiIconKind
import com.solthariel.pawchan.core.ui.copyTextToClipboard
import com.solthariel.pawchan.core.ui.modelLabel
import com.solthariel.pawchan.core.ui.rememberCompactNotifier
import com.solthariel.pawchan.domain.model.PostLink
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.media.MediaSaveQueue
import com.solthariel.pawchan.media.rememberMediaSaveActions
import kotlinx.coroutines.launch
import com.solthariel.pawchan.feature.thread.R.string as L

internal val LocalPostLinkAddress = staticCompositionLocalOf<ThreadAddress?> { null }

/** Long pressing a link is independent of posting, and never invokes a share/send action. */
@Composable
internal fun PostLinkMenu(
    target: PostLinkTarget?,
    onDismiss: () -> Unit,
) {
    val res = LocalResources.current
    val router = LocalPostPreview.current
    // У каждого окна свой хост плашек, и окно меню закрывается вместе с подсказкой «пост не найден»:
    // плашку нужно взять здесь, в слое экрана, иначе она уйдёт вместе с окном.
    val notify = rememberCompactNotifier()
    if (target == null) return
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val bindings = LocalPostLinks.current
    AppDialog(onDismiss, Modifier.testTag("post-link-menu")) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(8.dp)) {
            LinkMenuRow(res.getString(L.ui_copy_link), UiIconKind.LINK) {
                copyTextToClipboard(context, "Ссылка", target.url)
                onDismiss()
            }
            LinkMenuRow(res.getString(L.ui_open_in_browser), UiIconKind.GLOBE) {
                uri.openUri(target.url)
                onDismiss()
            }
            bindings?.saves?.let { queue ->
                target.attachment?.let { LinkDownloadAction(it, queue, onDismiss) }
            }
            bindings?.findFilePost?.let { find ->
                target.fileThread?.let { FileLinkRow(target, it, find, notify, onDismiss) }
            }
            target.thread?.let { address ->
                if (router != null || bindings?.onOpenThread != null) {
                    LinkMenuRow(modelLabel(target.openLabel(address)), UiIconKind.FORUM) {
                        onDismiss()
                        target.openInPreview(router) { bindings?.onOpenThread?.invoke(address, target.postId) }
                    }
                }
            }
        }
    }
}

/**
 * Пост по прямой ссылке на файл ищется, пока меню остаётся открытым: строка недоступна, затемнение страницы не
 * пропадает на время поиска. Меню закрывается вместе с результатом, и затемнение переходит к превью без просвета.
 * Подсказку «пост не найден» показывает [notify] слоя экрана: плашка окна меню ушла бы вместе с ним.
 */
@Composable
private fun FileLinkRow(
    target: PostLinkTarget,
    thread: ThreadAddress,
    find: suspend (ThreadAddress, String) -> FilePostLookup,
    notify: CompactNotifier,
    onDismiss: () -> Unit,
) {
    val res = LocalResources.current
    val scope = rememberCoroutineScope()
    var searching by remember { mutableStateOf(false) }
    val router = LocalPostPreview.current
    val navigate = LocalPostLinks.current?.onOpenThread
    val missing = res.getString(L.ui_file_post_missing)
    LinkMenuRow(res.getString(L.ui_open_post), UiIconKind.FORUM, enabled = !searching) {
        searching = true
        scope.launch {
            when (val outcome = find(thread, target.url).outcome(thread)) {
                is FileLinkOutcome.Preview -> outcome.openPost(router, navigate)
                FileLinkOutcome.Missing -> notify(missing)
                is FileLinkOutcome.OpenThread -> navigate?.invoke(outcome.address, null)
            }
            onDismiss()
        }
    }
}

/** Пост открывается поверх экрана, как «>>N», без перехода; переход остаётся запасным, если превью нет. */
internal fun PostLinkTarget.openInPreview(
    router: ((PostLink.Reference) -> Unit)?,
    navigate: () -> Unit,
) {
    val reference = previewReference()
    if (router != null && reference != null) router(reference) else navigate()
}

@Composable
private fun LinkDownloadAction(
    attachment: com.solthariel.pawchan.media.MediaAttachmentUi,
    queue: MediaSaveQueue,
    onDismiss: () -> Unit,
) {
    val res = LocalResources.current

    val save = rememberMediaSaveActions(queue)
    LinkMenuRow(res.getString(L.ui_download_file), UiIconKind.SAVE) { save.request(attachment) }
    // Keep the launcher composed until the document picker has returned.
    androidx.compose.runtime.LaunchedEffect(save.status) {
        if (save.status !is com.solthariel.pawchan.media.MediaSaveStatus.Idle) onDismiss()
    }
}

@Composable
private fun LinkMenuRow(
    label: String,
    icon: UiIconKind,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    ActionMenuItem(label, onClick, enabled = enabled, icon = icon)
}

/** Ссылка на пост (не ОП) ведёт к посту, на тред или ОП-пост — к треду. */
internal fun PostLinkTarget.openLabel(address: ThreadAddress): String =
    if (postId != null && postId != address.thread.value) "Открыть пост" else "Открыть тред"
