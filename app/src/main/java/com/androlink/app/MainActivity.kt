package com.androlink.app

import android.app.Activity
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient

/** Pembungkus WebView saja. Logika tetap di server Python asli (127.0.0.1:8899). */
class MainActivity : Activity() {
    private lateinit var web: WebView

    private val pesan = """
        <html><body style="background:#0f1115;color:#eee;font-family:sans-serif;padding:20px">
        <h3 style="color:#00e676">Server belum jalan</h3>
        <p>Buka Termux, lalu jalankan:</p>
        <p><code>python androlink_ui.py</code></p>
        <p>(atau <code>python app.py</code> untuk Router)</p>
        <button style="width:100%;padding:14px;border:0;border-radius:6px;background:#00e676;font-weight:bold"
          onclick="location.href='http://127.0.0.1:8899/'">COBA LAGI</button>
        </body></html>
    """.trimIndent()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.webViewClient = object : WebViewClient() {
            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                if (request?.isForMainFrame == true) {
                    view?.loadDataWithBaseURL(null, pesan, "text/html", "utf-8", null)
                }
            }
        }
        web.webChromeClient = WebChromeClient()
        setContentView(web)
        web.loadUrl("http://127.0.0.1:8899/")
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }
}
