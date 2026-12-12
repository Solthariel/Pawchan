package com.solthariel.pawchan.composer

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.rememberUpdatedState
import com.solthariel.pawchan.domain.posting.PostingRules

/**
 * Узкая дверь для автоприкрепления: приложение знает папки и порядок, форма только просит «следующий файл»
 * и сообщает, какие файлы сейчас лежат в черновике.
 */
interface ComposerAutoAttach {
    /** Следующий файл или `null`, если автоприкрепление выключено или брать нечего. */
    suspend fun next(): Uri?

    /**
     * Имена файлов черновика сейчас; предложенный файл, которого среди них нет, при отправке курсор не двигает.
     * Имя, а не адрес: у картинки из восстановленного черновика адрес другой (своя копия), имя то же.
     */
    fun attached(names: Set<String>)
}

val LocalComposerAutoAttach = compositionLocalOf<ComposerAutoAttach?> { null }

/**
 * Один раз на черновик, когда форма открыта и свободна: просит файл и отдаёт его в обычный импорт вложений,
 * то есть с теми же именем, хешем, очисткой данных и пределами доски. Вручную выбранный файл сильнее.
 * Отметка «уже предлагали» живёт в самом черновике, поэтому не зависит от номера черновика и пересоздания экрана.
 */
@Composable
internal fun ComposerAutoAttachEffect(
    draft: ComposerDraftState,
    rules: PostingRules?,
    enabled: Boolean,
    attach: (Uri) -> Unit,
) {
    val auto = LocalComposerAutoAttach.current
    val latestAttach = rememberUpdatedState(attach)
    val ready = autoAttachReady(draft, rules, enabled)
    LaunchedEffect(auto, ready) {
        if (auto != null && ready) auto.next()?.let { latestAttach.value(it) }
    }
    val names = draft.attachedFileNames
    LaunchedEffect(auto, names, draft.filesLoading) {
        if (auto != null && !draft.filesLoading) auto.attached(names)
    }
}

/** Имена файлов черновика: одинаковы у только что выбранного файла и у того же файла после восстановления. */
internal val ComposerDraftState.attachedFileNames: Set<String> get() = attachments.map { it.source.fileName }.toSet()

/** Форма свободна, файлов нет, ещё не предлагали и доска вообще принимает файлы (на текстовых досках молчим). */
internal fun autoAttachReady(
    draft: ComposerDraftState,
    rules: PostingRules?,
    enabled: Boolean,
): Boolean =
    enabled && rules != null && canAttachComposerMedia(draft, rules) &&
        !draft.inputBlocked && draft.attachments.isEmpty() && !draft.autoAttachOffered
