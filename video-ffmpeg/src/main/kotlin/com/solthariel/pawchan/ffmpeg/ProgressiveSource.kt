package com.solthariel.pawchan.ffmpeg

import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Two bounded workers: one sequential GET and one cancellable tail/range GET.
 * Native code sees only published, actually written ranges of a session-owned file.
 * Cookies, redirects and HTTPS policy remain with the application's OkHttp client.
 *
 * With a [store], a video downloaded in full before is served from it without the network, and a download that
 * reached its end is handed to it instead of being deleted. Anything cut short is still deleted.
 */
class ProgressiveSource(
    private val client: OkHttpClient,
    private val directory: File,
    private val url: String,
    private val listener: Listener,
    private val timing: TimingProbe,
    private val store: DownloadedVideoStore? = null,
) : ProgressiveReadCallback,
    AutoCloseable {
    constructor(client: OkHttpClient, directory: File, url: String, listener: Listener) :
        this(client, directory, url, listener, TimingProbe.disabled())

    interface Listener {
        fun onFile(file: File)

        fun onError(error: IOException)

        /**
         * Asked on the download thread while nothing has reached the player: the pause before the first GET
         * is repeated, or null to report [error]. [waitedMillis] is the time already spent in such pauses.
         */
        fun retryAfterMillis(
            error: IOException,
            waitedMillis: Long,
        ): Long? = null
    }

    // A stopped writer signals termination; removal never waits on the mpv worker.
    private val sequential =
        object : ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS, LinkedBlockingQueue<Runnable>(1)) {
            override fun terminated() {
                try {
                    sequentialStopped.set(true)
                    maybeDeleteFile()
                } finally {
                    super.terminated()
                }
            }
        }
    private val ranges =
        RangeFetcher(
            client,
            url,
            timing,
            closed = { closed },
            written = { start, end -> sink?.takeUnless { closed }?.publishTail(start, end) },
            unavailable = {
                rangesAllowed = false
                publishProgress()
            },
            onTerminated = {
                rangesStopped.set(true)
                maybeDeleteFile()
            },
        )

    @Volatile private var primaryCall: Call? = null

    @Volatile private var sink: ProgressiveInputSink? = null

    @Volatile var file: File? = null
        private set

    @Volatile var progress = 0L
        private set

    @Volatile private var total = -1L

    @Volatile private var tag = EntityTag(null, null)

    @Volatile private var closed = false

    /** The file belongs to the store: serving it never deletes it. */
    @Volatile private var borrowed = false

    /** Download thread only: the player already has the file, so the first GET is never repeated. */
    private var handedOver = false

    private val sequentialStopped = AtomicBoolean(false)
    private val rangesStopped = AtomicBoolean(false)
    private val readerReleased = AtomicBoolean(false)
    private val deletionStarted = AtomicBoolean(false)

    @Volatile var isComplete = false
        private set

    @Volatile var failed = false
        private set

    @Volatile private var rangesAllowed = true

    fun start() {
        timing.mark(TimingProbe.Event.GET_START, 0)
        sequential.execute(::download)
    }

    fun bind(sink: ProgressiveInputSink?) {
        this.sink = sink
    }

    override fun onReadReady() {
        publishProgress()
    }

    private fun download() {
        try {
            val stored = store?.find(url)
            if (stored != null) {
                // A stored video looks like a download that has just finished: the player reads it from the first byte.
                file = stored
                borrowed = true
                handedOver = true
                total = stored.length()
                progress = total
                isComplete = true
                if (!closed) listener.onFile(stored)
                publishProgress()
                return
            }
            val next = File.createTempFile(VIDEO_TEMP_PREFIX, VIDEO_TEMP_SUFFIX, directory)
            file = next
            var waited = 0L
            var pause = firstGet(next, waited)
            while (pause != null) {
                awaitRetry(pause)
                waited += pause
                pause = firstGet(next, waited)
            }
        } catch (error: IOException) {
            timing.mark(TimingProbe.Event.GET_ERROR, if (closed) 1 else 0)
            if (!closed) {
                failed = true
                listener.onError(error)
            }
        } finally {
            primaryCall = null
        }
    }

    /** One sequential GET. Returns the pause the listener asked for before the next attempt, null when done. */
    @Throws(IOException::class)
    private fun firstGet(
        target: File,
        waited: Long,
    ): Long? {
        val call = client.newCall(mediaRequest(url).get().build())
        primaryCall = call
        return try {
            if (closed) call.cancel() else call.execute().use { receive(it, target) }
            null
        } catch (error: IOException) {
            // Nothing has reached the player yet, so a refused start can be repeated on the same file.
            val pause = if (closed || handedOver) null else listener.retryAfterMillis(error, waited)
            pause?.coerceAtLeast(MIN_RETRY_PAUSE_MILLIS) ?: throw error
        }
    }

    @Throws(IOException::class)
    private fun receive(
        response: Response,
        target: File,
    ) {
        timing.mark(TimingProbe.Event.GET_HEADERS, response.code.toLong())
        val body = checkedPrimaryBody(response)
        total = body.contentLength()
        timing.mark(TimingProbe.Event.GET_LENGTH, total)
        if (total > MAX_MEDIA_BYTES) throw IOException("Video exceeds 1 GiB safety limit")
        tag = EntityTag.of(response)
        handedOver = true
        if (!closed) listener.onFile(target)
        copyBody(body.byteStream(), target, 0, total, { !closed }) { previous, end ->
            if (previous == 0L) timing.mark(TimingProbe.Event.GET_FIRST_BYTES, end)
            progress = end
            publishProgress()
        }
        if (progress == 0L || (total >= 0 && progress != total)) throw IOException("Incomplete video GET")
        total = progress
        isComplete = true
        timing.mark(TimingProbe.Event.GET_COMPLETE, progress)
        ranges.cancel()
        publishProgress()
    }

    private fun publishProgress() {
        val active = sink
        if (active != null && !closed) active.publish(progress, total)
    }

    override fun requestPartFromPosition(position: Long) {
        ranges.cancel()
        val target = file
        val unavailable = closed || isComplete || !rangesAllowed || target == null
        val outside = position <= progress || total < 0 || position >= total
        when {
            unavailable || outside -> {
                publishProgress()
            }

            tag.ifRange == null -> {
                timing.mark(TimingProbe.Event.RANGE_NO_VALIDATOR, position)
                rangesAllowed = false
                publishProgress()
            }

            else -> {
                timing.mark(TimingProbe.Event.RANGE_REQUEST, position)
                ranges.request(RangeJob(position, checkNotNull(target), total, tag))
            }
        }
    }

    override fun close() {
        timing.mark(TimingProbe.Event.SOURCE_CLOSE, progress)
        closed = true
        sink = null
        primaryCall?.cancel()
        ranges.shutdown()
        sequential.shutdownNow()
    }

    /** Called after mpv has destroyed the native reader. Does not wait for cancelled HTTP I/O. */
    fun deleteFile() {
        readerReleased.set(true)
        maybeDeleteFile()
    }

    /** Last writer to terminate removes the file, but only after the native reader is gone. */
    private fun maybeDeleteFile() {
        val readyForDeletion = readerReleased.get() && sequentialStopped.get() && rangesStopped.get()
        val target = file
        if (!readyForDeletion || target == null || !deletionStarted.compareAndSet(false, true)) return
        if (borrowed) {
            store?.release(url)
        } else {
            val kept = isComplete && store?.retain(url, target) == true
            if (!kept && !target.delete() && target.exists()) target.deleteOnExit()
        }
    }
}

/** A wait cut short by [ProgressiveSource.close] ends the download like any cancelled request. */
@Throws(IOException::class)
private fun awaitRetry(millis: Long) {
    try {
        Thread.sleep(millis)
    } catch (interrupted: InterruptedException) {
        Thread.currentThread().interrupt()
        throw InterruptedIOException("Video start wait interrupted").apply { initCause(interrupted) }
    }
}

private const val MIN_RETRY_PAUSE_MILLIS = 200L
