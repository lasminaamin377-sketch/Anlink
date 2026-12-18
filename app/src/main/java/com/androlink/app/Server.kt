package com.androlink.app

import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import kotlin.concurrent.thread

class Resp(val code: Int, val type: String, val body: ByteArray) {
    companion object {
        fun text(s: String) = Resp(200, "text/plain; charset=utf-8", s.toByteArray())
        fun html(s: String) = Resp(200, "text/html; charset=utf-8", s.toByteArray())
        fun json(s: String) = Resp(200, "application/json", s.toByteArray())
        fun ok() = Resp(200, "text/plain", ByteArray(0))
        fun bad() = Resp(400, "text/plain", "bad request".toByteArray())
        fun notFound() = Resp(404, "text/plain", "not found".toByteArray())
    }
}

/** Server HTTP mini, hanya 127.0.0.1, satu port per instance. */
abstract class MiniServer(private val port: Int) {
    @Volatile private var sock: ServerSocket? = null

    abstract fun handle(path: String, q: Map<String, String>): Resp

    fun start() {
        thread(isDaemon = true, name = "srv-$port") {
            try {
                val s = ServerSocket()
                s.reuseAddress = true
                s.bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), port))
                sock = s
                while (!s.isClosed) {
                    val c = s.accept()
                    thread(isDaemon = true) { serve(c) }
                }
            } catch (e: Exception) {
            }
        }
    }

    fun stop() {
        try { sock?.close() } catch (e: Exception) { }
    }

    private fun serve(c: Socket) {
        try {
            c.soTimeout = 5000
            val rd = c.getInputStream().bufferedReader(Charsets.ISO_8859_1)
            val first = rd.readLine() ?: return
            while (true) {
                val h = rd.readLine() ?: break
                if (h.isEmpty()) break
            }
            val parts = first.split(" ")
            if (parts.size < 2 || parts[0] != "GET") {
                write(c, Resp.bad())
                return
            }
            val target = parts[1]
            val path = target.substringBefore('?')
            val query = target.substringAfter('?', "")
            val q = HashMap<String, String>()
            for (kv in query.split('&')) {
                if (kv.isEmpty()) continue
                q[kv.substringBefore('=')] = URLDecoder.decode(kv.substringAfter('=', ""), "UTF-8")
            }
            val resp = try {
                handle(path, q)
            } catch (e: Exception) {
                Resp(500, "text/plain", ("error: " + e.message).toByteArray())
            }
            write(c, resp)
        } catch (e: Exception) {
        } finally {
            try { c.close() } catch (e: Exception) { }
        }
    }

    private fun write(c: Socket, r: Resp) {
        val head = "HTTP/1.1 ${r.code} ${if (r.code == 200) "OK" else "ERR"}\r\n" +
            "Content-Type: ${r.type}\r\n" +
            "Content-Length: ${r.body.size}\r\n" +
            "Cache-Control: no-store\r\n" +
            "Connection: close\r\n\r\n"
        val o = c.getOutputStream()
        o.write(head.toByteArray(Charsets.ISO_8859_1))
        o.write(r.body)
        o.flush()
    }
}
