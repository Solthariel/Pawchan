package com.solthariel.pawchan.domain.thread

import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadSnapshot

/** Прямая проверка треда в обход метки «удалён»: ответ сервера обновляет метку, а не берётся из неё. */
fun interface ThreadRecheck {
    suspend fun recheckThread(address: ThreadAddress): DomainOutcome<ThreadSnapshot>
}
