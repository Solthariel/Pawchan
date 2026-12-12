package com.solthariel.pawchan.diagnostics

import java.io.ByteArrayOutputStream
import java.io.InputStream

/** Почему система завершила процесс; остальные причины (выход, нехватка памяти, обновление) не сбои. */
internal enum class ExitReason { CRASH, CRASH_NATIVE, ANR, OTHER }

/** Запись системы о завершённом процессе. [trace] читается только для тех записей, что станут отчётом. */
internal class ExitRecord(
    val timestamp: Long,
    val pid: Int,
    val reason: ExitReason,
    val description: String?,
    val trace: () -> ByteArray?,
)

/** Что делать с записями системы: какие станут отчётами и до какого времени всё разобрано. */
internal data class ExitPlan(
    val reports: List<ExitRecord>,
    val processedUntil: Long,
)

/**
 * Разбор записей системы. Берутся только новые (позже [processedUntil]): нативные падения, зависания и падения
 * Java, о которых наш обработчик не оставил отчёта. Без отметки (первый запуск) отчётов нет, только отметка:
 * старые записи остались от прежней версии приложения.
 */
internal fun planExits(
    records: List<ExitRecord>,
    processedUntil: Long?,
    hasReportFor: (Int) -> Boolean,
): ExitPlan {
    val newest = records.maxOfOrNull { it.timestamp } ?: 0L
    if (processedUntil == null) return ExitPlan(emptyList(), newest)
    val fresh = records.filter { it.timestamp > processedUntil && it.reported(hasReportFor) }
    return ExitPlan(fresh.sortedBy { it.timestamp }.takeLast(MAX_REPORTS), maxOf(processedUntil, newest))
}

private fun ExitRecord.reported(hasReportFor: (Int) -> Boolean): Boolean =
    when (reason) {
        ExitReason.CRASH_NATIVE, ExitReason.ANR -> true
        ExitReason.CRASH -> !hasReportFor(pid)
        ExitReason.OTHER -> false
    }

/** Отчёт по записи системы: её пояснение, трасса (если система её дала) и журнал умершего процесса. */
internal fun exitReportParts(
    record: ExitRecord,
    environment: CrashEnvironment,
    logcat: List<String>?,
): CrashReportParts {
    val kind =
        when (record.reason) {
            ExitReason.CRASH_NATIVE -> CrashKind.NATIVE
            ExitReason.ANR -> CrashKind.ANR
            else -> CrashKind.JAVA_EXIT
        }
    val sections = listOfNotNull(exitTraceSection(kind, record.trace), logSection("Log before the exit", logcat))
    return CrashReportParts(kind, record.timestamp, record.pid, environment, null, record.description, sections)
}

private fun exitTraceSection(
    kind: CrashKind,
    trace: () -> ByteArray?,
): CrashSection? =
    when (kind) {
        CrashKind.ANR -> {
            headSection("System ANR trace", trace()?.let(::masked) ?: TRACE_UNAVAILABLE)
        }

        CrashKind.NATIVE -> {
            headSection("Native crash", trace()?.let(::tombstoneText) ?: NATIVE_TRACE_UNAVAILABLE)
        }

        else -> {
            null
        }
    }

private fun masked(b: ByteArray) = b.toString(Charsets.UTF_8).lines().joinToString("\n") { DiagnosticMask.line(it) }

/** Не больше [limit] байт из потока: трасса зависания бывает в мегабайты, а отчёт ограничен. */
internal fun readAtMost(
    stream: InputStream,
    limit: Int,
): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(READ_BUFFER)
    while (out.size() < limit) {
        val read = stream.read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (read < 0) break
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}

internal const val TRACE_UNAVAILABLE = "[the system kept no trace]"
internal const val NATIVE_TRACE_UNAVAILABLE =
    "[no native trace: Android 11 keeps only the reason, or the system trace could not be read]"
private const val READ_BUFFER = 8 * 1024
