package com.solthariel.pawchan.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.solthariel.pawchan.core.ui.rememberCompactNotifier
import com.solthariel.pawchan.diagnostics.CrashReportsDialog
import com.solthariel.pawchan.diagnostics.rememberCrashReportList
import com.solthariel.pawchan.diagnostics.rememberCrashReports
import com.solthariel.pawchan.diagnostics.shareDiagnosticFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.solthariel.pawchan.R.string as L

/** «О программе → Диагностика»: отчёты о сбоях и журнал. Оба только на телефоне, делится ими сам человек. */
internal fun diagnosticsGroup(): SettingsGroup =
    SettingsGroup(
        "Диагностика",
        listOf(
            SettingsItem.Custom("Отчёты о сбоях") { CrashReportsRow() },
            SettingsItem.Custom("Поделиться журналом") { ShareJournalRow() },
        ),
    )

/** Число сохранённых отчётов серым; без отчётов строка не нажимается. */
@Composable
private fun CrashReportsRow() {
    val res = LocalResources.current
    val reports = rememberCrashReports() ?: return
    val count = rememberCrashReportList(reports).size
    var open by remember { mutableStateOf(false) }
    val none = res.getString(L.ui_crash_reports_none)
    val summary = if (count == 0) none else res.getString(L.ui_crash_reports_count, count)
    val click: (() -> Unit)? = if (count > 0) ({ open = true }) else null
    SettingsItemRow(SettingsItem.Action(res.getString(L.ui_crash_reports), summary, onClick = click))
    if (open) CrashReportsDialog(reports) { open = false }
}

/** Снимок журнала этого запуска под маской, сразу в выбор приложений; без журнала короткая плашка. */
@Composable
private fun ShareJournalRow() {
    val res = LocalResources.current
    val context = LocalContext.current
    val notify = rememberCompactNotifier()
    val scope = rememberCoroutineScope()
    val reports = rememberCrashReports() ?: return
    val title = res.getString(L.ui_share_journal)
    SettingsItemRow(
        SettingsItem.Action(title, res.getString(L.ui_share_journal_summary)) {
            scope.launch {
                val file = withContext(Dispatchers.IO) { reports.journal() }
                val shared = file != null && context.shareDiagnosticFile(file, title)
                if (!shared) notify(res.getString(L.ui_journal_unavailable))
            }
        },
    )
}
