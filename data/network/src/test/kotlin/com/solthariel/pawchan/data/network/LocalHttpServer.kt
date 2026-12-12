package com.solthariel.pawchan.data.network

import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.CopyOnWriteArrayList

/** Сервер на локальном сокете: на каждое соединение один ответ, заголовки запросов сохраняются. */
internal class LocalHttpServer(
    private val respond: (Map<String, String>, Int) -> String,
) : AutoCloseable {
    private val socket = ServerSocket(0, BACKLOG, InetAddress.getLoopbackAddress())
    val requests = CopyOnWriteArrayList<Map<String, String>>()
    val port: Int = socket.localPort
    val url: String = "http://127.0.0.1:$port/b/res/1.json"

    init {
        Thread {
            while (!socket.isClosed) {
                try {
                    socket.accept().use(::serve)
                } catch (_: IOException) {
                    break
                }
            }
        }.apply {
            isDaemon = true
            start()
        }
    }

    private fun serve(connection: Socket) {
        val reader = connection.getInputStream().bufferedReader(Charsets.ISO_8859_1)
        if (reader.readLine() == null) return
        val headers = mutableMapOf<String, String>()
        while (true) {
            val line = reader.readLine()
            if (line.isNullOrEmpty()) break
            val colon = line.indexOf(':')
            headers[line.substring(0, colon).lowercase()] = line.substring(colon + 1).trim()
        }
        requests += headers
        val output = connection.getOutputStream()
        output.write(respond(headers, requests.size).toByteArray(Charsets.ISO_8859_1))
        output.flush()
    }

    override fun close() = socket.close()
}

internal fun answer(
    body: String,
    vararg headers: String,
): String =
    "HTTP/1.1 200 OK\r\n" +
        headers.joinToString("") { "$it\r\n" } +
        "Content-Length: ${body.length}\r\nConnection: close\r\n\r\n$body"

internal fun httpDate(millis: Long): String =
    SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("GMT") }
        .format(Date(millis))

private const val BACKLOG = 8
