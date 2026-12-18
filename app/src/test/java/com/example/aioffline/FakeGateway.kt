package com.example.aioffline

import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import java.util.concurrent.Executors

/** A05.42: a stand-in Termux gateway on 127.0.0.1:18787; /chat answers [reply] for each request body (kept in [asked]). */
internal class FakeGateway(private val reply: (String) -> String) : AutoCloseable {
    val asked: MutableList<String> = Collections.synchronizedList(mutableListOf())
    private val server = runCatching { ServerSocket(18787, 16, InetAddress.getByName("127.0.0.1")) }.getOrNull()
    /** False when the port is taken (a real gateway runs here): the test is skipped. */
    val ok get() = server != null
    private val pool = Executors.newFixedThreadPool(4)
    private val acceptor = server?.let { s ->
        Thread {
            while (!s.isClosed) {
                val socket = runCatching { s.accept() }.getOrNull() ?: break
                pool.execute { runCatching { answer(socket) } }
            }
        }.apply { isDaemon = true; start() }
    }

    private fun json(text: String) = "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "") + "\""

    private fun answer(socket: Socket) = socket.use { s ->
        val input = s.getInputStream().buffered()
        fun line(): String {
            val b = java.io.ByteArrayOutputStream()
            while (true) { val c = input.read(); if (c < 0 || c == '\n'.code) break; if (c != '\r'.code) b.write(c) }
            return b.toString("UTF-8")
        }
        val path = line().split(' ').getOrElse(1) { "/" }
        var length = 0
        while (true) {
            val h = line()
            if (h.isEmpty()) break
            if (h.startsWith("Content-Length:", ignoreCase = true)) length = h.substringAfter(':').trim().toInt()
        }
        val body = ByteArray(length).also { var n = 0; while (n < length) { val r = input.read(it, n, length - n); if (r < 0) break; n += r } }
            .toString(Charsets.UTF_8)
        val out = when (path) {
            "/status" -> """{"ok":true,"local_ready":true,"gpt_configured":true,"run_enabled":false}"""
            "/chat-stream", "/chat" -> { asked += body; """{"ok":true,"text":${json(reply(body))}}""" }
            else -> """{"ok":false}"""
        }
        val bytes = (out + "\n").toByteArray()
        s.getOutputStream().apply {
            write("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
            write(bytes); flush()
        }
    }

    override fun close() {
        server?.close()
        acceptor?.join(2000)
        pool.shutdownNow()
    }
}
