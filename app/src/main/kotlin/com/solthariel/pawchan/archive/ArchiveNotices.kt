package com.solthariel.pawchan.archive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.solthariel.pawchan.core.ui.rememberCompactNotifier

/** Итоги операций с копиями («Копия сохранена», «Копия обновлена»…) всплывают на любом экране. */
@Composable
internal fun BindArchiveNotices(controller: ArchiveController) {
    val notify = rememberCompactNotifier()
    val notice = controller.notice.collectAsStateWithLifecycle().value
    LaunchedEffect(notice) {
        if (notice != null) {
            notify(notice)
            controller.consumeNotice()
        }
    }
}
