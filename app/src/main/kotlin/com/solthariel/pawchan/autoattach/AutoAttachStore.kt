package com.solthariel.pawchan.autoattach

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Небольшой файл в личной папке приложения: читается один раз, пишется целиком и через временный файл. */
internal class AutoAttachStore(
    private val file: File,
) {
    private val mutable = MutableStateFlow(AutoAttachState())
    private val gate = Mutex()
    private var loaded = false

    val state: StateFlow<AutoAttachState> = mutable.asStateFlow()

    suspend fun ensureLoaded(): AutoAttachState = gate.withLock { load() }

    suspend fun update(transform: (AutoAttachState) -> AutoAttachState) {
        gate.withLock {
            val next = transform(load())
            mutable.value = next
            withContext(Dispatchers.IO) { write(next) }
        }
    }

    private suspend fun load(): AutoAttachState {
        if (!loaded) {
            mutable.value = withContext(Dispatchers.IO) { read() }
            loaded = true
        }
        return mutable.value
    }

    private fun read(): AutoAttachState =
        try {
            if (file.exists()) decodeAutoAttach(file.readText()) else AutoAttachState()
        } catch (_: IOException) {
            AutoAttachState()
        }

    private fun write(state: AutoAttachState) {
        val temporary = File(file.parentFile, file.name + ".tmp")
        try {
            temporary.writeText(encodeAutoAttach(state))
            if (!temporary.renameTo(file)) {
                file.delete()
                temporary.renameTo(file)
            }
        } catch (_: IOException) {
            // Состояние остаётся в памяти, следующая запись попробует снова.
        }
    }
}
