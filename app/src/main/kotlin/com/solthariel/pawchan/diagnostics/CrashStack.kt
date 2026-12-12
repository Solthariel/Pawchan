package com.solthariel.pawchan.diagnostics

import java.util.Collections
import java.util.IdentityHashMap

/**
 * Стек ошибки как у printStackTrace, но с маской сообщений: класс и кадры остаются, текст сообщений проходит
 * [DiagnosticMask.message]. Цепочка причин и подавленные ошибки ограничены, петли в причинах не зацикливают.
 */
internal fun crashStackText(error: Throwable): String =
    buildString {
        val seen = Collections.newSetFromMap(IdentityHashMap<Throwable, Boolean>())
        appendThrowable(error, "", seen, 0)
    }

private fun StringBuilder.appendThrowable(
    error: Throwable,
    prefix: String,
    seen: MutableSet<Throwable>,
    depth: Int,
) {
    if (!seen.add(error)) {
        append("$prefix[CIRCULAR REFERENCE ${error.javaClass.name}]\n")
        return
    }
    append(prefix).append(throwableTitle(error)).append('\n')
    val frames = error.stackTrace
    frames.take(MAX_FRAMES).forEach { append("\tat $it\n") }
    if (frames.size > MAX_FRAMES) append("\t... ").append(frames.size - MAX_FRAMES).append(" more\n")
    if (depth >= MAX_DEPTH) return
    error.suppressed.take(MAX_SUPPRESSED).forEach { appendThrowable(it, "Suppressed: ", seen, depth + 1) }
    error.cause?.let { appendThrowable(it, "Caused by: ", seen, depth + 1) }
}

/** Отчёт о падении Java: поток, стек под маской и журнал процесса до падения. */
internal fun javaCrashParts(
    thread: String,
    error: Throwable,
    timeMillis: Long,
    pid: Int,
    environment: CrashEnvironment,
    logcat: List<String>?,
): CrashReportParts =
    CrashReportParts(
        CrashKind.JAVA,
        timeMillis,
        pid,
        environment,
        thread = thread,
        sections = listOf(headSection("Stack", crashStackText(error)), logSection("Log before the crash", logcat)),
    )

/** Класс ошибки и замаскированное сообщение, как у Throwable.toString. */
internal fun throwableTitle(error: Throwable): String {
    val message = DiagnosticMask.message(error.message)
    return if (message == null) error.javaClass.name else "${error.javaClass.name}: $message"
}

private const val MAX_FRAMES = 48
private const val MAX_DEPTH = 8
private const val MAX_SUPPRESSED = 4
