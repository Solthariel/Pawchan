package com.solthariel.pawchan.diagnostics

import java.io.File
import java.io.IOException

/** Отчёт на диске: время сбоя, процесс и вид берутся из имени файла, читать сам файл для списка не нужно. */
internal data class CrashReportFile(
    val file: File,
    val timeMillis: Long,
    val pid: Int,
    val kind: CrashKind,
)

/**
 * Отчёты о сбоях в своей папке приложения: только на телефоне, в сеть они не уходят, делится ими сам человек.
 * Хранится не больше [MAX_REPORTS] последних, каждый не больше [MAX_REPORT_BYTES]. Запись синхронная и без
 * корутин: её зовёт обработчик падения, когда процессу осталось жить считаные мгновения.
 */
internal class CrashReportStore(
    val directory: File,
) {
    /** Пишет отчёт через временный файл, чтобы убитый посреди записи процесс не оставил половину. */
    fun write(
        kind: CrashKind,
        timeMillis: Long,
        pid: Int,
        text: String,
    ): File? =
        try {
            directory.mkdirs()
            val target = File(directory, "$PREFIX$timeMillis-$pid-${kind.code}$SUFFIX")
            val temporary = File(directory, target.name + TEMPORARY)
            temporary.writeBytes(fitBytes(text, MAX_REPORT_BYTES))
            val moved = temporary.renameTo(target)
            if (!moved) temporary.delete()
            prune()
            target.takeIf { moved }
        } catch (_: IOException) {
            null
        }

    /** Отчёты, новые первыми; чужие и временные файлы в папке не считаются. */
    fun reports(): List<CrashReportFile> =
        directory
            .listFiles()
            .orEmpty()
            .mapNotNull(::reportFile)
            .sortedWith(compareByDescending<CrashReportFile> { it.timeMillis }.thenByDescending { it.file.name })

    fun read(report: CrashReportFile): String? =
        try {
            report.file.readText()
        } catch (_: IOException) {
            null
        }

    fun delete(report: CrashReportFile) {
        report.file.delete()
    }

    fun deleteAll() {
        reports().forEach { it.file.delete() }
    }

    /** Есть ли уже отчёт об этом процессе: системная запись о падении Java тогда лишняя. */
    fun hasReportFor(pid: Int): Boolean = reports().any { it.pid == pid }

    /** Файл журнала, которым делятся по кнопке; он один и каждый раз переписывается. */
    fun journalFile(): File = File(directory, JOURNAL)

    private fun prune() {
        reports().drop(MAX_REPORTS).forEach { it.file.delete() }
    }
}

private fun reportFile(file: File): CrashReportFile? {
    val match = REPORT_NAME.matchEntire(file.name)?.destructured
    val kind = match?.let { CrashKind.of(it.component3()) }
    val time = match?.component1()?.toLongOrNull()
    val pid = match?.component2()?.toIntOrNull()
    return if (kind != null && time != null && pid != null) CrashReportFile(file, time, pid, kind) else null
}

/** UTF-8 текста не длиннее [limit] байт: лишнее срезается с конца и помечается. */
internal fun fitBytes(
    text: String,
    limit: Int,
): ByteArray {
    var bytes = text.toByteArray()
    var kept = text
    while (bytes.size > limit) {
        val share = kept.length.toLong() * (limit - CUT_TAIL.length) / bytes.size
        kept = kept.take(share.toInt().coerceAtLeast(0))
        bytes = (kept + CUT_TAIL).toByteArray()
    }
    return bytes
}

internal const val MAX_REPORTS = 10
internal const val MAX_REPORT_BYTES = 64 * 1024
internal const val CRASH_REPORTS_DIRECTORY = "crash-reports"
private const val PREFIX = "crash-"
private const val SUFFIX = ".txt"
private const val TEMPORARY = ".tmp"
private const val JOURNAL = "pawchan-log.txt"
private const val CUT_TAIL = "\n[cut]\n"
private val REPORT_NAME = Regex("""crash-(\d+)-(\d+)-([a-z-]+)\.txt""")
