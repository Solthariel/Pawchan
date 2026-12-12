package com.solthariel.pawchan.diagnostics

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import java.io.IOException

/** Записи системы о завершённых процессах приложения (Android 11 и новее, minSdk их и так требует). */
internal fun systemExits(context: Context): List<ExitRecord> {
    val manager = context.getSystemService(ActivityManager::class.java) ?: return emptyList()
    val infos =
        try {
            manager.getHistoricalProcessExitReasons(null, 0, MAX_EXITS)
        } catch (_: RuntimeException) {
            emptyList()
        }
    return infos.map { info ->
        ExitRecord(info.timestamp, info.pid, exitReason(info.reason), info.description) { exitTrace(info) }
    }
}

private fun exitReason(reason: Int): ExitReason =
    when (reason) {
        ApplicationExitInfo.REASON_CRASH -> ExitReason.CRASH
        ApplicationExitInfo.REASON_CRASH_NATIVE -> ExitReason.CRASH_NATIVE
        ApplicationExitInfo.REASON_ANR -> ExitReason.ANR
        else -> ExitReason.OTHER
    }

/** Трасса зависания текстом есть с Android 11, tombstone нативного падения только с Android 12. */
private fun exitTrace(info: ApplicationExitInfo): ByteArray? {
    val nativeTraceMissing =
        info.reason == ApplicationExitInfo.REASON_CRASH_NATIVE && Build.VERSION.SDK_INT < Build.VERSION_CODES.S
    if (nativeTraceMissing) return null
    return try {
        info.traceInputStream?.use { readAtMost(it, MAX_TRACE_BYTES) }
    } catch (_: IOException) {
        null
    }
}

private const val MAX_EXITS = 16
private const val MAX_TRACE_BYTES = 512 * 1024
