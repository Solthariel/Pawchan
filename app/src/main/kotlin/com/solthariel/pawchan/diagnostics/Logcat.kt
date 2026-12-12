package com.solthariel.pawchan.diagnostics

import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Команда logcat для одного процесса: приложению без особых разрешений система и так отдаёт только его строки,
 * а [pid] сужает их до нужного процесса, в том числе уже умершего, пока его строки не вытеснены из буфера.
 */
internal fun logcatCommand(
    pid: Int,
    lines: Int,
): List<String> = listOf("logcat", "-d", "-v", "threadtime", "-t", lines.toString(), "--pid=$pid")

/** Строки журнала процесса или null, если журнал недоступен. */
internal fun readLogcat(
    pid: Int,
    scratch: File,
    timeoutMillis: Long,
    lines: Int = LOG_LINES,
): List<String>? =
    readProcessLines(logcatCommand(pid, lines), scratch, timeoutMillis)
        ?.filterNot { it.startsWith(LOG_DIVIDER) }
        ?.takeIf { it.isNotEmpty() }

/**
 * Запускает команду с выводом в файл и ждёт её не дольше [timeoutMillis]: чтение из трубы могло бы повиснуть,
 * а файл читается тем, что успело записаться. Пустой вывод и любая ошибка дают null.
 */
internal fun readProcessLines(
    command: List<String>,
    scratch: File,
    timeoutMillis: Long,
): List<String>? =
    try {
        scratch.parentFile?.mkdirs()
        val builder = ProcessBuilder(command).redirectErrorStream(true)
        val process = builder.redirectOutput(scratch).start()
        if (!process.waitFor(timeoutMillis, TimeUnit.MILLISECONDS)) process.destroy()
        scratch.readLines().takeIf { it.isNotEmpty() }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: InterruptedException) {
        Thread.currentThread().interrupt()
        null
    } finally {
        scratch.delete()
    }

internal const val LOG_LINES = 400
private const val LOG_DIVIDER = "--------- "
