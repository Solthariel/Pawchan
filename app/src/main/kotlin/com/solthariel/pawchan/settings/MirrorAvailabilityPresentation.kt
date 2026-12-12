package com.solthariel.pawchan.settings

import com.solthariel.pawchan.domain.network.MirrorAvailability
import com.solthariel.pawchan.domain.network.MirrorObservation
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Строка проверки зеркала. [problem] есть только когда что-то не так («Нестабильно», «Нет ответа вовремя»):
 * у рабочего зеркала говорят цифры, слово «Доступно» не повторяется в каждой строке.
 */
internal data class MirrorStatusRow(
    val host: String,
    val problem: String? = null,
    val responseMillis: Long? = null,
    val answered: Int? = null,
    val total: Int? = null,
)

internal data class MirrorAvailabilityPresentation(
    val rows: List<MirrorStatusRow> = emptyList(),
    val summary: String? = null,
)

internal fun mirrorAvailabilityPresentation(
    observations: List<MirrorObservation>,
    zone: ZoneId = ZoneId.systemDefault(),
): MirrorAvailabilityPresentation {
    val latest = observations.maxOfOrNull { it.checkedAtMillis }
    val checked =
        latest?.let { DateTimeFormatter.ofPattern("HH:mm:ss").withZone(zone).format(Instant.ofEpochMilli(it)) }
    return MirrorAvailabilityPresentation(
        observations.map { it.statusRow() },
        checked?.let {
            "Доступны ${observations.count { row -> row.availability == MirrorAvailability.AVAILABLE }} " +
                "из ${observations.size} — проверено в $it"
        },
    )
}

private fun MirrorObservation.statusRow(): MirrorStatusRow {
    val answered = successfulSamples
    val total = totalSamples
    val sampled = answered != null && total != null
    val unstable = answered != null && total != null && answered in 1 until total
    return MirrorStatusRow(
        host = host,
        problem =
            when {
                unstable -> "Нестабильно"
                availability != MirrorAvailability.AVAILABLE -> availability.mirrorCaption()
                else -> null
            },
        responseMillis = if (sampled) responseTimeMillis else responseTimeMillis?.takeIf { it >= 0 },
        answered = answered.takeIf { sampled },
        total = total.takeIf { sampled },
    )
}

internal fun activeMirrorCaption(
    preferred: String,
    active: String,
): String? = active.takeIf { it != preferred }?.let { "Сейчас используется: $it" }

private fun MirrorAvailability.mirrorCaption(): String =
    when (this) {
        MirrorAvailability.AVAILABLE -> "Доступно"
        MirrorAvailability.TIMEOUT -> "Нет ответа вовремя"
        MirrorAvailability.SERVER_ERROR -> "Ошибка сервера"
        MirrorAvailability.VERIFICATION -> "Нужна проверка или авторизация"
        MirrorAvailability.RATE_LIMITED -> "Слишком много запросов"
        MirrorAvailability.INVALID_RESPONSE -> "Некорректный ответ"
        MirrorAvailability.NETWORK_ERROR -> "Ошибка сети"
    }
