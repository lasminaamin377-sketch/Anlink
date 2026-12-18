package com.androlink.app

import android.content.Context
import java.io.File
import java.util.concurrent.Executors

object Backend {
    private const val TMP = "/data/local/tmp"
    private val BINS = listOf("androlink_engine", "router", "monitor_mixer", "androlink_test")

    private lateinit var appCtx: Context
    private lateinit var logFile: File
    private lateinit var cfgFile: File
    private var installed = false

    private val worker = Executors.newSingleThreadExecutor()

    /** Tulis log segera (tombol terbukti jalan), lalu kerjakan di belakang layar. */
    fun post(label: String?, block: () -> Unit) {
        if (label != null) {
            try { logFile.writeText("") } catch (_: Exception) {}
            log("[TOMBOL DITEKAN] $label")
        }
        worker.execute {
            try { block() } catch (e: Exception) { log("[ERROR] ${e.message}") }
        }
    }

    val matrix = Array(8) { r -> DoubleArray(8) { c -> if (r == c) 1.0 else 0.0 } }

    fun init(ctx: Context) {
        appCtx = ctx.applicationContext
        logFile = File(appCtx.filesDir, "run.log")
        cfgFile = File(appCtx.filesDir, "matrix.cfg")
        if (!logFile.exists()) logFile.writeText("")
    }

    private fun su(cmd: String): Int = try {
        val p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
        p.inputStream.readBytes()
        p.waitFor()
    } catch (e: Exception) {
        log("[SU GAGAL] ${e.message} (HP harus root)")
        -1
    }

    private fun suBg(cmd: String) {
        try {
            ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
        } catch (e: Exception) {
            log("[SU GAGAL] ${e.message} (HP harus root)")
        }
    }

    private fun log(msg: String) {
        try { logFile.appendText(msg + "\n") } catch (_: Exception) {}
    }

    fun readLog(): String = try {
        val t = logFile.readText()
        if (t.isEmpty()) "Menunggu perintah..." else t
    } catch (_: Exception) { "Menunggu perintah..." }

    @Synchronized
    private fun installBins() {
        if (installed) return
        val dir = File(appCtx.filesDir, "bin").apply { mkdirs() }
        var ok = true
        for (name in BINS) {
            try {
                val dst = File(dir, name)
                appCtx.assets.open("bin/$name").use { i -> dst.outputStream().use { o -> i.copyTo(o) } }
                su("mkdir -p $TMP; cp '${dst.absolutePath}' $TMP/$name && chmod 755 $TMP/$name")
            } catch (e: Exception) {
                ok = false
                log("[BINER TIDAK ADA] $name: ${e.message}")
            }
        }
        installed = ok
    }

    private fun killAll() {
        su("killall androlink_engine router monitor_mixer androlink_test 2>/dev/null")
    }

    private fun suOut(cmd: String): String = try {
        val p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
        val t = p.inputStream.readBytes().toString(Charsets.UTF_8).trim()
        p.waitFor()
        t
    } catch (e: Exception) { "GAGAL: ${e.message}" }

    private fun launch(cmd: String) {
        log("[MEMULAI] $cmd")
        log("[ROOT] " + suOut("id"))
        killAll()
        installBins()
        suBg("$cmd >> '${logFile.absolutePath}' 2>&1")
    }

    fun saveMatrix() {
        val sb = StringBuilder()
        for (i in 0 until 8) for (o in 0 until 8) {
            if (matrix[i][o] > 0) sb.append("$i $o ${matrix[i][o]}\n")
        }
        cfgFile.writeText(sb.toString())
        su("cp '${cfgFile.absolutePath}' $TMP/matrix.cfg && chmod 644 $TMP/matrix.cfg")
    }

    fun toggle(r: Int, c: Int, v: Double) {
        matrix[r][c] = v
        saveMatrix()
    }

    fun clear() {
        for (r in 0 until 8) for (c in 0 until 8) matrix[r][c] = 0.0
        saveMatrix()
    }

    fun startEngine() {
        saveMatrix()
        launch("$TMP/androlink_engine $TMP/matrix.cfg")
    }

    fun startRoute(ic: Int, id: Int, oc: Int, od: Int) = launch("$TMP/router $ic $id $oc $od")
    fun startMonitor() = launch("$TMP/monitor_mixer 0")
    fun startTest() = launch("$TMP/androlink_test")

    fun stop() {
        killAll()
        log("[DIHENTIKAN]")
    }

    fun stateJson(): String =
        matrix.joinToString(",", "[", "]") { row -> row.joinToString(",", "[", "]") }
}
