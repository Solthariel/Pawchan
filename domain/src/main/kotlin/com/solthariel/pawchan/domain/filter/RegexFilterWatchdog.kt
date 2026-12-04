package com.solthariel.pawchan.domain.filter

import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicReference

/**
 * The platform regex engine cannot be interrupted, so a search runs on a spare thread and the caller stops
 * waiting after [REGEX_SEARCH_TIMEOUT_MILLIS]. An expression that ran away is skipped until restart: its
 * thread may still be busy, and starting the search again would only add more of them.
 */
internal object RegexFilterWatchdog {
    private val runaway = ConcurrentHashMap.newKeySet<String>()
    private val threads =
        Executors.newCachedThreadPool { task ->
            Thread(task, "regex-filter").apply { isDaemon = true }
        }

    fun isRunaway(key: String): Boolean = key in runaway

    /** Null when the search ran away, failed inside the engine, or [key] is already switched off. */
    fun <T : Any> search(
        key: String,
        timeoutMillis: Long = REGEX_SEARCH_TIMEOUT_MILLIS,
        block: () -> T,
    ): T? {
        if (key in runaway) return null
        val worker = AtomicReference<Thread?>()
        val pending =
            threads.submit(
                Callable {
                    worker.set(Thread.currentThread().apply { priority = Thread.NORM_PRIORITY })
                    block()
                },
            )
        return try {
            val found = pending.awaitInSlices(timeoutMillis)
            if (found == null) abandon(key, pending, worker.get())
            found
        } catch (_: ExecutionException) {
            null
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            null
        }
    }

    private fun abandon(
        key: String,
        pending: Future<*>,
        worker: Thread?,
    ) {
        runaway += key
        pending.cancel(true)
        // The engine goes on searching; at least it no longer competes with the rest of the app for the processor.
        worker?.priority = Thread.MIN_PRIORITY
    }
}

/**
 * Ten short waits instead of a long one. A process frozen in the background stretches a single wait far beyond
 * its length; such a wait is taken from a spare allowance and not from the time given to the search.
 */
private fun <T : Any> Future<T>.awaitInSlices(timeoutMillis: Long): T? {
    val slice = (timeoutMillis / WATCH_SLICES).coerceAtLeast(1L)
    var left = WATCH_SLICES
    var spare = WATCH_SLICES
    var result: T? = null
    while (result == null && left > 0) {
        val started = System.nanoTime()
        try {
            result = get(slice, TimeUnit.MILLISECONDS)
        } catch (_: TimeoutException) {
            val stretched = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started) > slice * STRETCHED_WAIT
            if (stretched && spare > 0) spare -= 1 else left -= 1
        }
    }
    return result
}

internal const val REGEX_SEARCH_TIMEOUT_MILLIS = 1_000L
private const val WATCH_SLICES = 10
private const val STRETCHED_WAIT = 2
