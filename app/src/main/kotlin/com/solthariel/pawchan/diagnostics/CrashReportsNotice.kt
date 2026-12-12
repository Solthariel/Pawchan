package com.solthariel.pawchan.diagnostics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.solthariel.pawchan.PawchanApplication
import com.solthariel.pawchan.core.ui.NoticeAction
import com.solthariel.pawchan.core.ui.rememberCompactNotifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.solthariel.pawchan.R.string as L

/** Отчёты приложения; null вне приложения (например, в тестах экрана со своим Application). */
@Composable
internal fun rememberCrashReports(): CrashReports? {
    val application = LocalContext.current.applicationContext
    return (application as? PawchanApplication)?.crashReports
}

/**
 * Плашка при запуске, если с прошлого раза появились отчёты: «Прошлый запуск завершился сбоем» и «Отчёт», который
 * открывает список. Ждёт разбора записей системы, чтобы нативные падения и зависания тоже попали в эту плашку;
 * про каждый отчёт она говорит один раз.
 */
@Composable
internal fun CrashReportsNotice() {
    val reports = rememberCrashReports() ?: return
    val res = LocalResources.current
    val notify = rememberCompactNotifier()
    var open by remember { mutableStateOf(false) }
    val collected by reports.collected.collectAsState()
    LaunchedEffect(collected) {
        if (!collected) return@LaunchedEffect
        val fresh =
            withContext(Dispatchers.IO) {
                reports.store
                    .reports()
                    .notShown(reports.stamps.shownUntil())
                    .firstOrNull()
                    ?.also { reports.stamps.rememberShown(it.timeMillis) }
            }
        if (fresh != null) {
            val action = NoticeAction(res.getString(L.ui_crash_notice_action)) { open = true }
            notify(res.getString(L.ui_crash_notice), action)
        }
    }
    if (open) CrashReportsDialog(reports) { open = false }
}
