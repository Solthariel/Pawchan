package com.solthariel.pawchan.domain.thread

import com.solthariel.pawchan.domain.model.ThreadAddress

interface ThreadDeletionStore {
    suspend fun contains(address: ThreadAddress): Boolean

    suspend fun markDeleted(address: ThreadAddress)

    /** Снимает метку «удалён»: тред оказался жив. */
    suspend fun clear(address: ThreadAddress) = Unit

    /** Удаляет метки, изменённые раньше момента [olderThanMillis], кроме адресов из [keep]. */
    suspend fun prune(
        keep: Set<ThreadAddress>,
        olderThanMillis: Long,
    ) = Unit
}
