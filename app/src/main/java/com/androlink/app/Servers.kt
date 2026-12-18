package com.androlink.app

/** Port 8899: padanan androlink_ui.py (matriks 8x8 + engine). */
class PatchbayServer(port: Int, private val html: String) : MiniServer(port) {
    private val m = Array(8) { r -> FloatArray(8) { c -> if (r == c) 1f else 0f } }

    // Tulis ke file sementara lalu mv, supaya engine tidak pernah membaca file setengah jadi.
    private fun save() {
        val sb = StringBuilder("(")
        for (i in 0 until 8) {
            for (o in 0 until 8) {
                val g = m[i][o]
                if (g > 0f) sb.append("echo '$i $o $g';")
            }
        }
        sb.append(":) > ${Paths.CFG}.tmp && mv -f ${Paths.CFG}.tmp ${Paths.CFG}")
        RootShell.exec(sb.toString())
    }

    fun init() {
        synchronized(this) { save() }
    }

    override fun handle(path: String, q: Map<String, String>): Resp {
        return when (path) {
            "/" -> Resp.html(html)
            "/state" -> synchronized(this) {
                Resp.json(m.joinToString(",", "[", "]") { row -> row.joinToString(",", "[", "]") })
            }
            "/toggle" -> {
                val r = q["r"]?.toIntOrNull()
                val c = q["c"]?.toIntOrNull()
                val v = q["v"]?.toFloatOrNull()
                if (r == null || c == null || v == null || r !in 0..7 || c !in 0..7 || v.isNaN()) {
                    Resp.bad()
                } else {
                    synchronized(this) {
                        m[r][c] = v.coerceIn(0f, 4f)
                        save()
                    }
                    Resp.ok()
                }
            }
            "/ctrl" -> when (q["a"]) {
                "start" -> {
                    synchronized(this) { save() }
                    RootShell.exec(
                        "killall androlink_engine 2>/dev/null; : > ${Paths.LOG_PATCHBAY}; " +
                            "${Paths.BIN}/androlink_engine ${Paths.CFG} > ${Paths.LOG_PATCHBAY} 2>&1 < /dev/null &"
                    )
                    Resp.ok()
                }
                "stop" -> {
                    RootShell.exec(
                        "killall androlink_engine 2>/dev/null; echo '[ENGINE DIMATIKAN]' >> ${Paths.LOG_PATCHBAY}"
                    )
                    Resp.ok()
                }
                "clear" -> {
                    synchronized(this) {
                        for (row in m) row.fill(0f)
                        save()
                    }
                    Resp.ok()
                }
                else -> Resp.bad()
            }
            "/log" -> {
                val t = RootShell.exec("[ -f ${Paths.LOG_PATCHBAY} ] && cat ${Paths.LOG_PATCHBAY} || echo __NOFILE__")
                Resp.text(if (t.trim() == "__NOFILE__") "Menunggu START ENGINE..." else t)
            }
            else -> Resp.notFound()
        }
    }
}

/** Port 8898: padanan app.py (router 2 kanal + monitor mixer). */
class RouterServer(port: Int, private val html: String) : MiniServer(port) {
    private fun num(s: String?): Int? {
        val v = s?.toIntOrNull()
        return if (v != null && v in 0..99) v else null
    }

    override fun handle(path: String, q: Map<String, String>): Resp {
        return when (path) {
            "/" -> Resp.html(html)
            "/run" -> {
                val kill = "killall router monitor_mixer 2>/dev/null; : > ${Paths.LOG_ROUTER}; "
                if (q["cmd"] == "route") {
                    val ic = num(q["ic"])
                    val idv = num(q["id"])
                    val oc = num(q["oc"])
                    val od = num(q["od"])
                    if (ic == null || idv == null || oc == null || od == null) {
                        Resp.bad()
                    } else {
                        RootShell.exec(
                            kill + "${Paths.BIN}/router $ic $idv $oc $od > ${Paths.LOG_ROUTER} 2>&1 < /dev/null &"
                        )
                        Resp.ok()
                    }
                } else {
                    RootShell.exec(
                        kill + "${Paths.BIN}/monitor_mixer 0 > ${Paths.LOG_ROUTER} 2>&1 < /dev/null &"
                    )
                    Resp.ok()
                }
            }
            "/stop" -> {
                RootShell.exec(
                    "killall router monitor_mixer 2>/dev/null; printf '\\n[DIHENTIKAN]\\n' >> ${Paths.LOG_ROUTER}"
                )
                Resp.ok()
            }
            "/log" -> {
                val t = RootShell.exec("[ -f ${Paths.LOG_ROUTER} ] && cat ${Paths.LOG_ROUTER} || echo __NOFILE__")
                Resp.text(if (t.trim() == "__NOFILE__") "Menunggu perintah..." else t)
            }
            else -> Resp.notFound()
        }
    }
}
