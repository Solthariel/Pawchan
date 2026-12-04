package com.solthariel.pawchan.domain.statistics

/**
 * Время на экране: от показа приложения до ухода с него. За один запуск и день копится одна запись с растущим
 * весом, поэтому повторное сохранение не удваивает время, а записи разных запусков и дней складываются.
 */
class UsageTimeTracker(
    private val session: String,
    private val now: () -> Long,
    private val day: () -> Long,
    private val record: (seconds: Long, identity: String) -> Unit,
) {
    private var startedAt: Long? = null
    private var countedDay = Long.MIN_VALUE
    private var countedMillis = 0L
    private var recordedSeconds = 0L

    fun started() {
        if (startedAt == null) startedAt = now()
    }

    /** Сохраняет накопленное, не прерывая отсчёт. */
    fun flush() {
        val from = startedAt ?: return
        val moment = now()
        startedAt = moment
        add(moment - from)
    }

    fun stopped() {
        flush()
        startedAt = null
    }

    private fun add(millis: Long) {
        val today = day()
        if (today != countedDay) {
            countedDay = today
            countedMillis = 0L
            recordedSeconds = 0L
        }
        countedMillis += millis.coerceAtLeast(0L)
        val seconds = countedMillis / MILLIS_IN_SECOND
        if (seconds > recordedSeconds) {
            recordedSeconds = seconds
            record(seconds, "time|$session|$today")
        }
    }
}

private const val MILLIS_IN_SECOND = 1000L
