package com.solthariel.pawchan.diagnostics

/**
 * Нативное падение текстом из tombstone, который система отдаёт с Android 12 (схема tombstone.proto из AOSP).
 * Берутся только сигнал, сообщение abort, причины и стек упавшего потока: в tombstone лежат ещё дампы памяти,
 * регистры, открытые файлы и журнал процесса, а их без маски из телефона выпускать нельзя. Строки проходят ту же
 * маску, что и остальной отчёт. Если файл не разобрался или упавшего потока в нём нет, вернётся null.
 */
internal fun tombstoneText(bytes: ByteArray): String? {
    val tombstone = parseProto(bytes)
    val crashed = tombstone?.let(::crashedThread)
    if (tombstone == null || crashed == null) return null
    return buildString {
        tombstone.messages(TOMBSTONE_SIGNAL).firstOrNull()?.let { append("${signalLine(it)}\n") }
        tombstone.string(TOMBSTONE_ABORT)?.let { append("Abort: ${DiagnosticMask.message(it)}\n") }
        tombstone.messages(TOMBSTONE_CAUSES).mapNotNull { it.string(CAUSE_TEXT) }.forEach {
            append("Cause: ${DiagnosticMask.message(it)}\n")
        }
        append("Thread: ${DiagnosticMask.line(crashed.string(THREAD_NAME).orEmpty())}")
        append(" (tid ${tombstone.long(TOMBSTONE_TID) ?: 0L})\n")
        crashed.strings(THREAD_NOTES).forEach { append("${DiagnosticMask.line(it)}\n") }
        crashed.messages(THREAD_BACKTRACE).take(MAX_NATIVE_FRAMES).forEachIndexed { index, frame ->
            append("${frameLine(index, frame)}\n")
        }
    }
}

private fun crashedThread(tombstone: ProtoMessage): ProtoMessage? {
    val tid = tombstone.long(TOMBSTONE_TID)
    return tombstone
        .messages(TOMBSTONE_THREADS)
        .firstOrNull { it.long(MAP_KEY) == tid }
        ?.messages(MAP_VALUE)
        ?.firstOrNull()
}

private fun signalLine(signal: ProtoMessage): String {
    val name = signal.string(SIGNAL_NAME) ?: "signal ${signal.long(SIGNAL_NUMBER) ?: 0L}"
    val code = signal.string(SIGNAL_CODE_NAME)?.let { " ($it)" }.orEmpty()
    val fault = signal.long(SIGNAL_FAULT_ADDRESS)?.takeIf { signal.long(SIGNAL_HAS_FAULT) == 1L }
    return "Signal: $name$code" + fault?.let { ", fault address 0x${hex(it)}" }.orEmpty()
}

/** Кадр как в logcat: «#00 pc 000000000004a1b4  <apk>/lib/arm64/libmpv.so (mpv_render+52) (BuildId: …)». */
private fun frameLine(
    index: Int,
    frame: ProtoMessage,
): String {
    val pc = hex(frame.long(FRAME_REL_PC)).padStart(PC_DIGITS, '0')
    val function =
        frame.string(FRAME_FUNCTION)?.takeIf { it.isNotEmpty() }?.let { " ($it+${frame.long(FRAME_OFFSET) ?: 0L})" }
    val build = frame.string(FRAME_BUILD_ID)?.takeIf { it.isNotEmpty() }?.let { " (BuildId: $it)" }
    val file = DiagnosticMask.line(frame.string(FRAME_FILE).orEmpty())
    return "#" + index.toString().padStart(2, '0') + " pc $pc  $file" + function.orEmpty() + build.orEmpty()
}

private fun hex(value: Long?): String = (value ?: 0L).toString(HEX_RADIX)

private const val HEX_RADIX = 16
private const val TOMBSTONE_TID = 6
private const val TOMBSTONE_SIGNAL = 10
private const val TOMBSTONE_ABORT = 14
private const val TOMBSTONE_CAUSES = 15
private const val TOMBSTONE_THREADS = 16
private const val MAP_KEY = 1
private const val MAP_VALUE = 2
private const val CAUSE_TEXT = 1
private const val THREAD_NAME = 2
private const val THREAD_BACKTRACE = 4
private const val THREAD_NOTES = 7
private const val SIGNAL_NUMBER = 1
private const val SIGNAL_NAME = 2
private const val SIGNAL_CODE_NAME = 4
private const val SIGNAL_HAS_FAULT = 8
private const val SIGNAL_FAULT_ADDRESS = 9
private const val FRAME_REL_PC = 1
private const val FRAME_FUNCTION = 4
private const val FRAME_OFFSET = 5
private const val FRAME_FILE = 6
private const val FRAME_BUILD_ID = 8
private const val PC_DIGITS = 16
private const val MAX_NATIVE_FRAMES = 64
