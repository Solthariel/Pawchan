package com.solthariel.pawchan.diagnostics

import java.io.File
import java.io.IOException

/**
 * Две отметки рядом с отчётами: до какого времени разобраны записи системы о завершении процессов и до какого
 * времени отчёты уже показаны плашкой. Без отметки разбора (первый запуск с отчётами) старые записи не
 * разбираются: они от прежней версии, и заголовок отчёта врал бы о версии.
 */
internal class CrashReportStamps(
    private val directory: File,
) {
    fun processedExitsUntil(): Long? = readStamp(EXITS)

    fun rememberExits(until: Long) = writeStamp(EXITS, until)

    fun shownUntil(): Long = readStamp(SHOWN) ?: 0L

    fun rememberShown(until: Long) = writeStamp(SHOWN, until)

    private fun readStamp(name: String): Long? =
        try {
            val file = File(directory, name)
            if (file.isFile) file.readText().trim().toLongOrNull() else null
        } catch (_: IOException) {
            null
        }

    private fun writeStamp(
        name: String,
        value: Long,
    ) {
        try {
            directory.mkdirs()
            File(directory, name).writeText(value.toString())
        } catch (_: IOException) {
            // Отметка не записалась: в худшем случае плашка или разбор повторятся при следующем запуске.
        }
    }
}

/** Отчёты, которые ещё не показаны плашкой, новые первыми. */
internal fun List<CrashReportFile>.notShown(until: Long) = filter { it.timeMillis > until }

private const val EXITS = ".exits-processed"
private const val SHOWN = ".shown"
