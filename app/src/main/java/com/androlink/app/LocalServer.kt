package com.androlink.app

import android.content.Context
import android.net.Uri
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

object LocalServer {
    const val PORT = 8899
    private var started = false

    /** Mengembalikan null kalau sukses, atau pesan error. */
    @Synchronized
    fun start(ctx: Context): String? {
        if (started) return null
        return try {
            val ss = ServerSocket(PORT, 50, InetAddress.getByName("127.0.0.1"))
            started = true
            thread(isDaemon = true) {
                while (true) {
                    try {
                        val s = ss.accept()
                        thread(isDaemon = true) { handle(ctx, s) }
                    } catch (_: Exception) { break }
                }
            }
            null
        } catch (e: Exception) {
            e.message ?: "gagal buka port $PORT"
        }
    }

    private fun asset(ctx: Context, name: String): ByteArray =
        ctx.assets.open(name).use { it.readBytes() }

    private fun handle(ctx: Context, s: Socket) {
        try {
            s.use {
                val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                val line = reader.readLine() ?: return
                while (true) {
                    val h = reader.readLine() ?: break
                    if (h.isEmpty()) break
                }
                val target = line.split(" ").getOrNull(1) ?: "/"
                val uri = Uri.parse("http://localhost$target")
                val path = uri.path ?: "/"
                fun qi(k: String) = uri.getQueryParameter(k)?.toIntOrNull() ?: 0

                var type = "text/plain; charset=utf-8"
                var status = "200 OK"
                var body = ByteArray(0)

                when (path) {
                    "/" -> { type = "text/html; charset=utf-8"; body = asset(ctx, "web/patchbay.html") }
                    "/router" -> { type = "text/html; charset=utf-8"; body = asset(ctx, "web/router.html") }
                    "/state" -> {
                        type = "application/json"
                        body = Backend.stateJson().toByteArray()
                    }
                    "/toggle" -> {
                        val r = qi("r").coerceIn(0, 7)
                        val c = qi("c").coerceIn(0, 7)
                        val v = uri.getQueryParameter("v")?.toDoubleOrNull() ?: 0.0
                        Backend.post(null) { Backend.toggle(r, c, v) }
                    }
                    "/ctrl" -> when (uri.getQueryParameter("a")) {
                        "start" -> Backend.post("START ENGINE") { Backend.startEngine() }
                        "stop" -> Backend.post("STOP") { Backend.stop() }
                        "clear" -> Backend.post(null) { Backend.clear() }
                    }
                    "/run" -> when (uri.getQueryParameter("cmd")) {
                        "route" -> { val a = qi("ic"); val b = qi("id"); val c = qi("oc"); val d = qi("od"); Backend.post("START ROUTE $a $b -> $c $d") { Backend.startRoute(a, b, c, d) } }
                        "monitor" -> Backend.post("MONITOR SAKELAR") { Backend.startMonitor() }
                        "test" -> Backend.post("TES JALUR 8-KANAL") { Backend.startTest() }
                    }
                    "/stop" -> Backend.post("STOP") { Backend.stop() }
                    "/log" -> body = Backend.readLog().toByteArray()
                    else -> status = "404 Not Found"
                }

                val head = "HTTP/1.1 $status\r\nContent-Type: $type\r\n" +
                    "Content-Length: ${body.size}\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n"
                val out = s.getOutputStream()
                out.write(head.toByteArray())
                out.write(body)
                out.flush()
            }
        } catch (_: Exception) {
        }
    }
}
