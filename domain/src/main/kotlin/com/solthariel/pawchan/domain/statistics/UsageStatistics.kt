package com.solthariel.pawchan.domain.statistics

import kotlinx.coroutines.flow.Flow

enum class UsageMetric {
    THREADS_OPENED,
    POSTS_SENT,
    THREADS_CREATED,
    REPLIES_RECEIVED,
    IMAGES_OPENED,
    VIDEOS_OPENED,
    FILES_DOWNLOADED,
    REPORTS_SENT,
    TIME_IN_APP,
}

data class UsageDay(
    val epochDay: Long,
    val values: Map<UsageMetric, Long>,
    /** Hashed object IDs and weights; values includes these objects plus any legacy aggregate. */
    val objects: Map<UsageMetric, Map<String, Long>> = emptyMap(),
)

interface UsageStatisticsRepository {
    val days: Flow<List<UsageDay>>
    val available: Flow<Boolean>

    /** Positive records require an object identity; only time in the app may have a weight other than one. */
    suspend fun record(
        metric: UsageMetric,
        amount: Long = 1L,
        identity: String? = null,
    )

    suspend fun reset()
}
