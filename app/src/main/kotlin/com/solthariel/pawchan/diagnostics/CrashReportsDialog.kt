package com.solthariel.pawchan.diagnostics

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.ui.ActionMenuItem
import com.solthariel.pawchan.core.ui.AppAlertDialogWithNeutral
import com.solthariel.pawchan.core.ui.AppMenuDialog
import com.solthariel.pawchan.core.ui.AppMenuTitle
import com.solthariel.pawchan.core.ui.DialogNeutralButton
import com.solthariel.pawchan.core.ui.UiIconKind
import com.solthariel.pawchan.core.ui.copyTextToClipboard
import com.solthariel.pawchan.core.ui.rememberCompactNotifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.solthariel.pawchan.R.string as L

/** Список отчётов: строка на отчёт (время и вид), по нажатию отчёт целиком; внизу «Удалить все». */
@Composable
internal fun CrashReportsDialog(
    reports: CrashReports,
    onClose: () -> Unit,
) {
    val res = LocalResources.current
    val list = rememberCrashReportList(reports)
    var opened by remember { mutableStateOf<CrashReportFile?>(null) }
    val current = opened
    if (current != null) {
        CrashReportDialog(reports, current) { opened = null }
        return
    }
    AppMenuDialog(onClose) {
        AppMenuTitle(res.getString(L.ui_crash_reports))
        if (list.isEmpty()) {
            Text(
                res.getString(L.ui_crash_reports_none),
                Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag(CRASH_REPORTS_EMPTY_TAG),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        list.forEach { report ->
            val label = crashReportLabel(report) { id -> res.getString(id) }
            ActionMenuItem(label, { opened = report }, icon = UiIconKind.INFO)
        }
        if (list.isNotEmpty()) {
            ActionMenuItem(
                res.getString(L.ui_crash_reports_delete_all),
                {
                    reports.deleteAll()
                    onClose()
                },
                icon = UiIconKind.DELETE,
            )
        }
    }
}

/** Отчёт целиком, как он уйдёт при отправке: видно, что в нём нет ничего лишнего. */
@Composable
private fun CrashReportDialog(
    reports: CrashReports,
    report: CrashReportFile,
    onClose: () -> Unit,
) {
    val res = LocalResources.current
    val context = LocalContext.current
    val notify = rememberCompactNotifier()
    val text by produceState<String?>(null, report) {
        value = withContext(Dispatchers.IO) { reports.store.read(report) }
    }
    val title = crashReportLabel(report) { id -> res.getString(id) }
    val save = rememberReportSave(report)
    AppAlertDialogWithNeutral(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            // Текст выделяется: долгое нажатие даёт «Выделить все» и «Копировать» от системы.
            SelectionContainer {
                Text(
                    previewOf(text),
                    Modifier.testTag(CRASH_REPORT_TEXT_TAG),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        neutralButton = {
            DialogNeutralButton(onClick = {
                reports.delete(report)
                onClose()
            }) { Text(res.getString(L.ui_delete)) }
        },
        confirmButton = {
            // «Копировать» кладёт отчёт целиком, а не только показанное начало.
            TextButton(onClick = { text?.let { copyTextToClipboard(context, title, it) } }) {
                Text(res.getString(L.ui_crash_report_copy))
            }
            TextButton(onClick = save) { Text(res.getString(L.ui_save)) }
            TextButton(onClick = {
                val shared = context.shareDiagnosticFile(report.file, title)
                if (!shared) notify(res.getString(L.ui_crash_report_share_failed))
            }) { Text(res.getString(L.ui_share)) }
        },
    )
}

/** Сохраняет отчёт в файл, место выбирает человек в системном окне: разрешения не нужны. */
@Composable
private fun rememberReportSave(report: CrashReportFile): () -> Unit {
    val context = LocalContext.current
    val res = LocalResources.current
    val notify = rememberCompactNotifier()
    val scope = rememberCoroutineScope()
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
            if (uri != null) {
                scope.launch {
                    val saved = withContext(Dispatchers.IO) { copyReportTo(context, report.file, uri) }
                    if (!saved) notify(res.getString(L.ui_crash_report_save_failed))
                }
            }
        }
    return {
        try {
            picker.launch("Pawchan_${report.file.nameWithoutExtension}.txt")
        } catch (_: ActivityNotFoundException) {
            notify(res.getString(L.ui_crash_report_save_failed))
        }
    }
}

private fun copyReportTo(
    context: Context,
    file: File,
    uri: Uri,
): Boolean =
    try {
        val stream = context.contentResolver.openOutputStream(uri)
        stream?.use { out -> file.inputStream().use { it.copyTo(out) } }
        stream != null
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }

@Composable
internal fun rememberCrashReportList(reports: CrashReports): List<CrashReportFile> {
    val revision by reports.revision.collectAsState()
    val list by produceState(emptyList<CrashReportFile>(), revision) {
        value = withContext(Dispatchers.IO) { reports.store.reports() }
    }
    return list
}

/** Окно не держит весь отчёт: длинный показывается началом, а при отправке уходит файл целиком. */
private fun previewOf(text: String?): String =
    when {
        text == null -> ""
        text.length <= MAX_PREVIEW_CHARS -> text
        else -> text.take(MAX_PREVIEW_CHARS) + "\n…"
    }

/** «10.12 15:03 · Сбой»: время сбоя и вид словами. */
internal fun crashReportLabel(
    report: CrashReportFile,
    zone: ZoneId = ZoneId.systemDefault(),
    string: (Int) -> String,
): String {
    val time = LABEL_TIME.format(Instant.ofEpochMilli(report.timeMillis).atZone(zone))
    return "$time · ${string(kindLabel(report.kind))}"
}

internal fun kindLabel(kind: CrashKind): Int =
    when (kind) {
        CrashKind.JAVA, CrashKind.JAVA_EXIT -> L.ui_crash_kind_java
        CrashKind.NATIVE -> L.ui_crash_kind_native
        CrashKind.ANR -> L.ui_crash_kind_anr
    }

internal const val CRASH_REPORT_TEXT_TAG = "crash-report-text"
internal const val CRASH_REPORTS_EMPTY_TAG = "crash-reports-empty"
private const val MAX_PREVIEW_CHARS = 16_000
private val LABEL_TIME = DateTimeFormatter.ofPattern("dd.MM HH:mm", Locale.ROOT)
