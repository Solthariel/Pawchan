package com.solthariel.pawchan.update

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import java.io.File

internal object UpdateInstaller {
    fun launch(
        context: Context,
        apk: File,
    ): Boolean {
        val allowed = context.packageManager.canRequestPackageInstalls()
        context.startActivity(if (allowed) installIntent(context, apk) else permissionIntent(context))
        return allowed
    }

    fun permissionIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            "package:${context.packageName}".toUri(),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun installIntent(
        context: Context,
        apk: File,
    ): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.update-files", apk)
        return Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, APK_MIME_TYPE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    internal const val APK_MIME_TYPE = "application/vnd.android.package-archive"
}
