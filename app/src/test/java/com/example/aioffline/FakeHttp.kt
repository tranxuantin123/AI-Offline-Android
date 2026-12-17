package com.example.aioffline

import java.net.InetAddress
import java.net.ServerSocket

/** A tiny HTTP/1.1 server on 127.0.0.1 (one request per connection), enough for HttpURLConnection in JVM tests. */
class FakeHttp(private val route: (key: String, body: String) -> Pair<Int, String>) {
    private val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    val calls = mutableListOf<String>()
    val bodies = mutableMapOf<String, String>()
    val auth = mutableListOf<String>()
    val base get() = "http://127.0.0.1:${server.localPort}"

    init {
        Thread {
            while (!server.isClosed) {
                val sock = runCatching { server.accept() }.getOrNull() ?: break
                sock.use { so ->
                    val input = so.getInputStream().buffered()
                    fun line(): String {
                        val b = java.io.ByteArrayOutputStream()
                        while (true) { val c = input.read(); if (c < 0 || c == '\n'.code) break; if (c != '\r'.code) b.write(c) }
                        return b.toString("UTF-8")
                    }
                    val (method, target) = line().split(" ").let { it[0] to it[1] }
                    var length = 0
                    while (true) {
                        val h = line(); if (h.isEmpty()) break
                        val name = h.substringBefore(':').trim().lowercase(); val value = h.substringAfter(':').trim()
                        if (name == "content-length") length = value.toInt()
                        if (name == "authorization") synchronized(auth) { auth += value }
                    }
                    val body = ByteArray(length).also { var r = 0; while (r < length) { val n = input.read(it, r, length - r); if (n < 0) break; r += n } }
                    val key = "$method $target"
                    val text = String(body, Charsets.UTF_8)
                    synchronized(calls) { calls += key; if (length > 0) bodies[key] = text }
                    val (code, out) = route(key, text)
                    val bytes = out.toByteArray()
                    so.getOutputStream().apply {
                        write("HTTP/1.1 $code X\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
                        write(bytes); flush()
                    }
                }
            }
        }.apply { isDaemon = true }.start()
    }

    fun close() = server.close()
}
