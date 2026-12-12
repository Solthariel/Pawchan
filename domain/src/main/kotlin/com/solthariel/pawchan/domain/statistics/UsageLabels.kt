package com.solthariel.pawchan.domain.statistics

fun UsageMetric.usageLabel(): String = requireNotNull(USAGE_LABELS[this])

/** Значение счётчика текстом: время в приложении — «3 ч 5 мин», остальные счётчики — число. */
fun usageValueText(
    metric: UsageMetric,
    value: Long,
): String = if (metric == UsageMetric.TIME_IN_APP) usageDuration(value) else value.toString()

/** Секунды как «N ч M мин»; меньше часа — только минуты. */
fun usageDuration(seconds: Long): String {
    val minutes = seconds / SECONDS_IN_MINUTE
    val hours = minutes / MINUTES_IN_HOUR
    return if (hours == 0L) "$minutes мин" else "$hours ч ${minutes % MINUTES_IN_HOUR} мин"
}

private val USAGE_LABELS =
    mapOf(
        UsageMetric.THREADS_OPENED to "Открыто тредов",
        UsageMetric.POSTS_SENT to "Отправлено постов",
        UsageMetric.THREADS_CREATED to "Создано тредов",
        UsageMetric.REPLIES_RECEIVED to "Получено ответов",
        UsageMetric.IMAGES_OPENED to "Открыто изображений",
        UsageMetric.VIDEOS_OPENED to "Открыто видео",
        UsageMetric.FILES_DOWNLOADED to "Скачано файлов",
        UsageMetric.REPORTS_SENT to "Отправлено жалоб",
        UsageMetric.TIME_IN_APP to "Время в приложении",
    )

private const val SECONDS_IN_MINUTE = 60L
private const val MINUTES_IN_HOUR = 60L
