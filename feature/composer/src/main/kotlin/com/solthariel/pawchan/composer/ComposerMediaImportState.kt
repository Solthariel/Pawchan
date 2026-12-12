package com.solthariel.pawchan.composer

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import coil3.ImageLoader
import com.solthariel.pawchan.domain.posting.PostingRules
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import java.lang.ref.Reference
import com.solthariel.pawchan.feature.composer.R.string as L

private val nextImport =
    java.util.concurrent.atomic
        .AtomicLong()

internal data class ComposerMediaImportState(
    val receive: (List<Uri>, Any?) -> Unit,
    val error: String?,
    /** Файл автоприкрепления: тот же импорт, но черновик в том же изменении получает отметку «предлагали». */
    val receiveAuto: (Uri) -> Unit = { receive(listOf(it), null) },
)

/** Shared, bounded import for the system picker, clipboard and keyboard content. */
@Composable
internal fun rememberComposerMediaImporter(
    draft: ComposerDraftState,
    rules: PostingRules?,
    enabled: Boolean,
    onChange: (ComposerDraftState) -> Unit,
    imageLoader: ImageLoader,
): ComposerMediaImportState {
    val res = LocalResources.current

    val latest = rememberUpdatedState(draft)
    val change = rememberUpdatedState(onChange)
    val context = LocalContext.current
    val defaults = LocalComposerPreferences.current.attachments
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    val start: (List<Uri>, Any?, Boolean) -> Unit = { uris, permission, auto ->
        val current = latest.value.let { if (auto) it.withAutoAttachOffered() else it }
        if (uris.isNotEmpty()) {
            val rejection = importRejection(importing || !enabled || current.inputBlocked, rules, current)
            when {
                rejection != null || rules == null -> {
                    error = res.getString(rejection ?: L.ui_sending_parameters_have_not_loaded)
                }

                else -> {
                    importing = true
                    error = null
                    val token = nextImport.incrementAndGet()
                    change.value(current.withImportId(token, ComposerDraftActivity.LOADING_FILES))
                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        var completed = false
                        try {
                            val result =
                                importComposerAttachments(context, uris, current.attachments, rules, defaults)
                            if (result is ComposerAttachmentImport.Success) {
                                prepareComposerThumbnails(
                                    context,
                                    result.files.drop(current.attachments.size),
                                    imageLoader,
                                )
                            }
                            if (latest.value.resetId == current.resetId) {
                                change.value(latest.value.afterImport(result) { error = it }.withImportId(token))
                                completed = true
                            }
                        } finally {
                            val retained = latest.value
                            if (!completed && retained.resetId == current.resetId) {
                                change.value(retained.withImportId(token, ComposerDraftActivity.IDLE))
                            }
                            importing = false
                            // Keep the IME's temporary URI permission alive until asynchronous reading completes.
                            Reference.reachabilityFence(permission)
                        }
                    }
                }
            }
        }
    }
    return ComposerMediaImportState(
        receive = { uris, permission -> start(uris, permission, false) },
        error = error,
        receiveAuto = { start(listOf(it), null, true) },
    )
}

/** Почему файл сейчас не принять: идёт другая работа, правила не загружены или вложений уже предел. */
private fun importRejection(
    busy: Boolean,
    rules: PostingRules?,
    draft: ComposerDraftState,
): Int? =
    when {
        busy -> L.ui_wait_until_the_current_operation
        rules == null -> L.ui_sending_parameters_have_not_loaded
        !canAttachComposerMedia(draft, rules) -> L.ui_attachment_limit_reached
        else -> null
    }

private fun ComposerDraftState.afterImport(
    result: ComposerAttachmentImport,
    failed: (String) -> Unit,
): ComposerDraftState =
    when (result) {
        is ComposerAttachmentImport.Success -> {
            copy(attachments = result.files, activity = ComposerDraftActivity.IDLE)
        }

        is ComposerAttachmentImport.Failure -> {
            failed(result.message ?: "Не удалось прочитать вложение")
            copy(activity = ComposerDraftActivity.IDLE)
        }
    }
