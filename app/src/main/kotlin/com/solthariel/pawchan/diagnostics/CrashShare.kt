package com.solthariel.pawchan.diagnostics

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/**
 * Делится файлом отчёта или журнала через общий выбор приложений. Файл отдаётся по ссылке провайдера с правом
 * только на чтение: доступ к папке приложения не открывается. false, если поделиться нечем.
 */
internal fun Context.shareDiagnosticFile(
    file: File,
    subject: String,
): Boolean =
    try {
        val uri = FileProvider.getUriForFile(this, "$packageName.media", file)
        val send =
            Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_SUBJECT, subject)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(subject, uri)
        startActivity(Intent.createChooser(send, subject))
        true
    } catch (_: IllegalArgumentException) {
        false
    } catch (_: ActivityNotFoundException) {
        false
    }
