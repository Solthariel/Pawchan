package com.solthariel.pawchan.diagnostics

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Вид сбоя; [code] стоит в имени файла и в заголовке отчёта. */
internal enum class CrashKind(
    val code: String,
) {
    /** Падение Java или Kotlin, записанное нашим обработчиком. */
    JAVA("java"),

    /** Падение в нативном коде (mpv, ffmpeg): обработчика нет, причина берётся у системы при следующем запуске. */
    NATIVE("native"),

    /** Зависание: система убила процесс, причина и трасса берутся у неё при следующем запуске. */
    ANR("anr"),

    /** Падение Java, после которого наш обработчик ничего не оставил: есть только запись системы. */
    JAVA_EXIT("java-exit"),
    ;

    companion object {
        fun of(code: String): CrashKind? = entries.firstOrNull { it.code == code }
    }
}

/** Что известно о приложении и телефоне; без идентификаторов устройства и аккаунтов. */
internal data class CrashEnvironment(
    val version: String,
    val versionCode: Long,
    val buildType: String,
    val android: String,
    val device: String,
    val abis: String,
)

/** Одна часть отчёта под своим заголовком: стек, трасса системы или журнал. */
internal data class CrashSection(
    val title: String,
    val body: String,
)

/** Всё для текста отчёта. [description] это пояснение системы, [thread] поток, в котором упало приложение. */
internal data class CrashReportParts(
    val kind: CrashKind,
    val timeMillis: Long,
    val pid: Int,
    val environment: CrashEnvironment,
    val thread: String? = null,
    val description: String? = null,
    val sections: List<CrashSection> = emptyList(),
)

/**
 * Текст отчёта: заголовок с версией и телефоном, затем части. Подписи на английском и не переводятся: отчёт читает
 * разработчик, а одинаковые ключи легче искать. Каждая часть ограничена [MAX_SECTION_CHARS]; у журнала остаётся
 * конец, у стека и трассы начало.
 */
internal fun crashReportText(
    parts: CrashReportParts,
    zone: ZoneId = ZoneId.systemDefault(),
): String =
    buildString {
        append("Pawchan crash report ").append(REPORT_FORMAT).append('\n')
        append("Kind: ").append(parts.kind.code).append('\n')
        appendEnvironment(parts.timeMillis, parts.environment, zone)
        append("Process: ").append(parts.pid)
        parts.thread?.let { append(", thread: ").append(DiagnosticMask.line(it)) }
        append('\n')
        parts.description?.let { append("Description: ").append(DiagnosticMask.message(it)).append('\n') }
        parts.sections.forEach { appendSection(it) }
    }

/** Журнал по кнопке «Поделиться журналом»: тот же заголовок, что у отчёта, и строки процесса под маской. */
internal fun journalText(
    timeMillis: Long,
    environment: CrashEnvironment,
    lines: List<String>,
    zone: ZoneId = ZoneId.systemDefault(),
): String =
    buildString {
        append("Pawchan log ").append(REPORT_FORMAT).append('\n')
        appendEnvironment(timeMillis, environment, zone)
        appendSection(logSection("Log", lines))
    }

private fun StringBuilder.appendEnvironment(
    timeMillis: Long,
    environment: CrashEnvironment,
    zone: ZoneId,
) {
    append("Time: ").append(reportTime(timeMillis, zone)).append('\n')
    append("App: ${environment.version} (${environment.versionCode}) ${environment.buildType}\n")
    append("Android: ").append(environment.android).append('\n')
    append("Device: ${environment.device}, ABI: ${environment.abis}\n")
}

private fun StringBuilder.appendSection(section: CrashSection) {
    append("\n--- ").append(section.title).append(" ---\n")
    append(section.body.trimEnd()).append('\n')
}

/** Журнал в отчёт: каждая строка под маской, остаётся конец, ближайший к сбою. */
internal fun logSection(
    title: String,
    lines: List<String>?,
): CrashSection {
    if (lines.isNullOrEmpty()) return CrashSection(title, LOG_UNAVAILABLE)
    val body = lines.joinToString("\n") { DiagnosticMask.line(it) }
    val kept = if (body.length <= MAX_SECTION_CHARS) body else CUT_MARK + body.takeLast(MAX_SECTION_CHARS)
    return CrashSection(title, kept)
}

/** Стек или трасса в отчёт: остаётся начало, там причина. */
internal fun headSection(
    title: String,
    body: String,
): CrashSection {
    val kept = if (body.length <= MAX_SECTION_CHARS) body else body.take(MAX_SECTION_CHARS) + CUT_MARK
    return CrashSection(title, kept)
}

internal fun reportTime(
    timeMillis: Long,
    zone: ZoneId,
): String = REPORT_TIME.format(Instant.ofEpochMilli(timeMillis).atZone(zone))

internal const val REPORT_FORMAT = "v1"
internal const val MAX_SECTION_CHARS = 24_000
internal const val LOG_UNAVAILABLE = "[log unavailable]"
private const val CUT_MARK = "\n[cut]\n"
private val REPORT_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS xxx", Locale.ROOT)
