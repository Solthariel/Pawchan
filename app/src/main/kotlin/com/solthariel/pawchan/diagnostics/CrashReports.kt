package com.solthariel.pawchan.diagnostics

import android.content.Context
import android.os.Build
import android.os.Process
import com.solthariel.pawchan.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/**
 * Отчёты о сбоях приложения целиком: обработчик падений Java, разбор записей системы при запуске (нативные
 * падения и зависания), список для экрана и журнал по кнопке. Всё лежит в папке приложения и никуда не
 * отправляется само: поделиться отчётом может только человек, сам и после просмотра.
 */
internal class CrashReports(
    context: Context,
) {
    private val application = context.applicationContext
    val store = CrashReportStore(File(application.filesDir, CRASH_REPORTS_DIRECTORY))
    val stamps = CrashReportStamps(store.directory)
    private val environment by lazy { androidCrashEnvironment() }
    private val mutableRevision = MutableStateFlow(0)
    private val mutableCollected = MutableStateFlow(false)

    /** Растёт, когда список отчётов изменился: экраны перечитывают его. */
    val revision: StateFlow<Int> = mutableRevision

    /** Записи системы о прошлом запуске разобраны: можно решать, показывать ли плашку. */
    val collected: StateFlow<Boolean> = mutableCollected

    /** Ставится первым делом в Application.onCreate, чтобы ловить и падения при запуске. */
    fun install() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        val logcat = { pid: Int -> readLogcat(pid, scratch("crash"), CRASH_LOGCAT_TIMEOUT_MILLIS) }
        val capture = CrashCapture(store, { environment }, previous, Process::myPid, logcat)
        Thread.setDefaultUncaughtExceptionHandler(capture)
    }

    /** В фоне после запуска: новые записи системы о нативных падениях, зависаниях и падениях без отчёта. */
    fun collectExits() {
        try {
            val plan = planExits(systemExits(application), stamps.processedExitsUntil(), store::hasReportFor)
            plan.reports.forEach { record ->
                val logcat = readLogcat(record.pid, scratch("exit"), EXIT_LOGCAT_TIMEOUT_MILLIS)
                val parts = exitReportParts(record, environment, logcat)
                store.write(parts.kind, parts.timeMillis, parts.pid, crashReportText(parts))
            }
            stamps.rememberExits(plan.processedUntil)
        } finally {
            mutableCollected.value = true
            changed()
        }
    }

    fun delete(report: CrashReportFile) {
        store.delete(report)
        changed()
    }

    fun deleteAll() {
        store.deleteAll()
        changed()
    }

    /** Снимок журнала этого процесса для кнопки «Поделиться журналом»; null, если система журнал не дала. */
    fun journal(): File? {
        val scratch = scratch("journal")
        val lines = readLogcat(Process.myPid(), scratch, JOURNAL_TIMEOUT_MILLIS, JOURNAL_LINES) ?: return null
        val file = store.journalFile()
        val text = journalText(System.currentTimeMillis(), environment, lines)
        return file.takeIf { runCatching { file.writeBytes(fitBytes(text, MAX_JOURNAL_BYTES)) }.isSuccess }
    }

    private fun changed() {
        mutableRevision.value += 1
    }

    private fun scratch(name: String): File = File(application.cacheDir, "$SCRATCH_PREFIX$name.tmp")
}

private fun androidCrashEnvironment(): CrashEnvironment =
    CrashEnvironment(
        version = BuildConfig.VERSION_NAME,
        versionCode = BuildConfig.VERSION_CODE.toLong(),
        buildType = BuildConfig.BUILD_TYPE,
        android = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        device = "${Build.MANUFACTURER} ${Build.MODEL}",
        abis = Build.SUPPORTED_ABIS.joinToString(),
    )

private const val CRASH_LOGCAT_TIMEOUT_MILLIS = 2_000L
private const val EXIT_LOGCAT_TIMEOUT_MILLIS = 3_000L
private const val JOURNAL_TIMEOUT_MILLIS = 5_000L
private const val JOURNAL_LINES = 2_000
private const val MAX_JOURNAL_BYTES = 512 * 1024
private const val SCRATCH_PREFIX = "logcat-"
