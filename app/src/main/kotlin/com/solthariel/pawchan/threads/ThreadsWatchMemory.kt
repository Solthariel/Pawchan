package com.solthariel.pawchan.threads

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.solthariel.pawchan.domain.model.ThreadAddress
import kotlinx.coroutines.Job

/**
 * Что «Треды» помнят между заходами: счётчики, время последней проверки и саму проверку.
 * Без этого каждый заход на вкладку начинал с нулей и заново проверял все треды.
 */
internal class ThreadsWatchMemory {
    var counters by mutableStateOf<Map<ThreadAddress, ThreadCounter>>(emptyMap())

    /** Когда началась последняя проверка по часам [FavoriteThreadsWatch]; null — ещё не проверяли. */
    var checkedAt: Long? = null

    /** Идущая проверка: она доходит до конца списка, даже если с экрана ушли. */
    var job: Job? = null
}

/** Держит память «Тредов» дольше экрана: столько же, сколько живёт библиотека тредов. */
internal class ThreadsWatchViewModel : ViewModel() {
    val memory = ThreadsWatchMemory()
}
