package com.solthariel.pawchan.diagnostics

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Обработчик падений Java: пишет отчёт синхронно и отдаёт падение прежнему обработчику, то есть системе, а она
 * закрывает приложение как раньше. Пока пишется первый отчёт, второе падение (в другом потоке) отчёт не пишет.
 * Любая ошибка при записи глотается: падение всё равно должно дойти до системы.
 */
internal class CrashCapture(
    private val store: CrashReportStore,
    private val environment: () -> CrashEnvironment,
    private val previous: Thread.UncaughtExceptionHandler?,
    private val pid: () -> Int,
    private val logcat: (Int) -> List<String>?,
    private val clock: () -> Long = System::currentTimeMillis,
) : Thread.UncaughtExceptionHandler {
    private val writing = AtomicBoolean(false)

    override fun uncaughtException(
        thread: Thread,
        error: Throwable,
    ) {
        if (writing.compareAndSet(false, true)) record(thread, error)
        previous?.uncaughtException(thread, error)
    }

    private fun record(
        thread: Thread,
        error: Throwable,
    ) {
        try {
            val process = pid()
            val parts = javaCrashParts(thread.name, error, clock(), process, environment(), logcat(process))
            store.write(CrashKind.JAVA, parts.timeMillis, process, crashReportText(parts))
        } catch (_: Throwable) {
            // Отчёт не записался; запись о падении система сохранит сама, и её разберут при следующем запуске.
        }
    }
}
