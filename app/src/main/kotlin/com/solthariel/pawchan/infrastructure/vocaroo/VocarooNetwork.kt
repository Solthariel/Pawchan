package com.solthariel.pawchan.infrastructure.vocaroo

import com.solthariel.pawchan.thread.vocaroo.OkHttpVocarooTransport
import com.solthariel.pawchan.thread.vocaroo.VocarooRequest
import com.solthariel.pawchan.thread.vocaroo.VocarooTransport
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.io.File
import java.time.Duration

/**
 * Сеть Vocaroo принадлежит [com.solthariel.pawchan.infrastructure.AppNetworkStack]: свой диспетчер
 * (запись не ждёт в очереди за миниатюрами) и журнал попыток. Соединение переиспользуется
 * между попытками и записями, пока живёт стек. Все попытки идут через OkHttp и его маршруты
 * прокси: Google Play Services и Cronet в приложении не используются.
 */
internal class VocarooNetwork(
    contentClient: OkHttpClient,
) : VocarooTransport,
    AutoCloseable {
    private val client =
        contentClient
            .newBuilder()
            .dispatcher(Dispatcher())
            .eventListenerFactory(::VocarooEventLog)
            .connectTimeout(CONNECT_TIMEOUT)
            .readTimeout(READ_TIMEOUT)
            .callTimeout(CALL_TIMEOUT)
            .build()
    private val okHttp = OkHttpVocarooTransport(client)

    override suspend fun download(
        request: VocarooRequest,
        target: File,
        onProgress: (Float?) -> Unit,
    ) = okHttp.download(request, target, onProgress)

    override fun close() {
        client.dispatcher.cancelAll()
        client.dispatcher.executorService.shutdown()
    }
}

private const val CONNECT_TIMEOUT_SECONDS = 5L
private const val READ_TIMEOUT_SECONDS = 10L
private const val CALL_TIMEOUT_SECONDS = 20L
private val CONNECT_TIMEOUT: Duration = Duration.ofSeconds(CONNECT_TIMEOUT_SECONDS)
private val READ_TIMEOUT: Duration = Duration.ofSeconds(READ_TIMEOUT_SECONDS)
private val CALL_TIMEOUT: Duration = Duration.ofSeconds(CALL_TIMEOUT_SECONDS)
