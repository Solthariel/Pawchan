package com.solthariel.pawchan.core.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/** С Android 13 подтверждение копирования показывает система: вторая плашка поверх неё не нужна. */
fun appConfirmsCopy(sdk: Int = Build.VERSION.SDK_INT): Boolean = sdk < Build.VERSION_CODES.TIRAMISU

/** Текст для плашки приложения «Скопировано в буфер обмена.»; null, если подтверждение уже показывает система. */
@Composable
fun copiedNotice(): String? = if (appConfirmsCopy()) stringResource(R.string.core_ui_copied) else null

/** Копирует текст; до Android 13 сам показывает «Скопировано в буфер обмена.», дальше это делает система. */
fun copyTextToClipboard(
    context: Context,
    label: String,
    text: String,
) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(label, text))
    if (appConfirmsCopy()) {
        Toast.makeText(context, context.getString(R.string.core_ui_copied), Toast.LENGTH_SHORT).show()
    }
}
