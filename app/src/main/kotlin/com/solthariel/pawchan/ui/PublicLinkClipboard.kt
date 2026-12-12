package com.solthariel.pawchan.ui

import android.content.Context
import com.solthariel.pawchan.core.ui.copyTextToClipboard
import com.solthariel.pawchan.R.string as PlatformStrings

/** Копирует ссылку; до Android 13 показывает «Скопировано в буфер обмена.», дальше это делает система. */
internal fun Context.copyPublicLink(link: String) {
    copyTextToClipboard(this, getString(PlatformStrings.platform_link), link)
}
