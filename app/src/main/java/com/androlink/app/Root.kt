package com.androlink.app

import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter

object Ports {
    const val PATCHBAY = 8899
    const val ROUTER = 8898
}

object Paths {
    const val BIN = "/data/local/tmp"
    const val CFG = "$BIN/matrix.cfg"
    const val LOG_PATCHBAY = "$BIN/androlink.log"
    const val LOG_ROUTER = "$BIN/audio.log"
}

/** Satu shell root yang tetap hidup; semua perintah lewat sini (tanpa Termux). */
object RootShell {
    private var proc: Process? = null
    private var out: BufferedWriter? = null
    private var inp: BufferedReader? = null

    private fun ensure() {
        val p = proc
        if (p != null && p.isAlive) return
        val np = ProcessBuilder("su").redirectErrorStream(true).start()
        proc = np
        out = BufferedWriter(OutputStreamWriter(np.outputStream))
        inp = BufferedReader(InputStreamReader(np.inputStream))
    }

    @Synchronized
    fun exec(cmd: String): String {
        return try {
            ensure()
            val mark = "__END_" + System.nanoTime() + "__"
            val w = out!!
            w.write("{ " + cmd + "\n} 2>&1\n")
            w.write("printf '\\n%s\\n' " + mark + "\n")
            w.flush()
            val r = inp!!
            val sb = StringBuilder()
            while (true) {
                val line = r.readLine() ?: throw IOException("su ditutup")
                if (line == mark) break
                sb.append(line).append('\n')
            }
            if (sb.isNotEmpty()) sb.setLength(sb.length - 1)
            sb.toString()
        } catch (e: Exception) {
            try { proc?.destroy() } catch (x: Exception) { }
            proc = null
            "[root gagal: " + e.message + "]"
        }
    }
}
