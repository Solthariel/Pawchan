package com.solthariel.pawchan.watch

import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.domain.settings.AutomationPreferences

/** Периодический фоновый проход нужен, только если он включён и в нём есть что проверять. */
internal fun backgroundChecksWanted(settings: AppSettings): Boolean {
    val automation = settings.behavior.client.automation
    return automation.background.enabled &&
        (automation.favorites || automation.replies || settings.behavior.updateSavedCopies)
}

/** Пауза между проверками, пока приложение открыто; значение вне списка заменяется безопасным по умолчанию. */
internal fun liveCheckDelayMillis(automation: AutomationPreferences?): Long {
    val minutes =
        automation
            ?.background
            ?.liveMinutes
            ?.takeIf { it in AutomationPreferences.LIVE_INTERVALS }
            ?: AutomationPreferences.DEFAULT_LIVE_MINUTES
    return minutes * MILLIS_PER_MINUTE
}

private const val MILLIS_PER_MINUTE = 60_000L
