package com.solthariel.pawchan.thread

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.solthariel.pawchan.core.ui.AppDialog
import com.solthariel.pawchan.core.ui.AppDialogStyle
import com.solthariel.pawchan.core.ui.DialogActions
import com.solthariel.pawchan.core.ui.TransientNotice
import com.solthariel.pawchan.feature.thread.R.string as L

@Composable
internal fun ThreadReportDialog(
    controller: ThreadReportController,
    ids: Set<Long>,
    onSent: (Int) -> Unit = {},
    onClose: () -> Unit,
) {
    val res = LocalResources.current

    var reason by rememberSaveable { mutableStateOf("") }
    val report by controller.state.collectAsStateWithLifecycle()
    val remaining = ids - report.sentIds
    // Всё принято сервером: окно не остаётся висеть, выбор снимается, итог показывает плашка.
    LaunchedEffect(report.sending, report.sent, remaining.isEmpty()) {
        if (!report.sending && report.sent > 0 && remaining.isEmpty()) onSent(report.sent)
    }
    val close = {
        controller.cancel()
        onClose()
    }
    AppDialog(close) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(AppDialogStyle.contentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                res.getString(L.ui_report_on_posts, ids.size),
                Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            OutlinedTextField(
                reason,
                { reason = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(res.getString(L.ui_reason)) },
                enabled = !report.sending,
                maxLines = 4,
            )
            ThreadReportStatus(report, ids.size)
            DialogActions(
                dismiss = { TextButton(onClick = close) { Text(res.getString(L.ui_cancel)) } },
                confirm = {
                    TextButton(
                        enabled = !report.sending && reason.isNotBlank() && remaining.isNotEmpty(),
                        onClick = { controller.submit(remaining.sorted(), reason) },
                    ) { Text(res.getString(L.ui_send)) }
                },
            )
        }
    }
}

@Composable
private fun ThreadReportStatus(
    report: ThreadReportState,
    total: Int,
) {
    val res = LocalResources.current

    val message =
        if (report.sending) {
            res.getString(L.ui_being_sent)
        } else {
            // Часть принята, остальное нет: видно и сколько ушло, и почему остановились; повтор шлёт только остаток.
            listOfNotNull(
                report.sent.takeIf { it > 0 }?.let { res.getString(L.ui_sent_of_total, it, total) },
                report.failure,
            ).joinToString("\n").ifEmpty { null }
        }
    TransientNotice(message)
}
