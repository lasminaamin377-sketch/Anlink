package com.androlink.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import java.io.File
import kotlin.concurrent.thread

/** Memasang biner dari APK ke /data/local/tmp (lewat root), menggantikan salin manual. */
object Installer {
    private val names = listOf("androlink_engine", "router", "monitor_mixer", "androlink_test")

    fun run(ctx: Context) {
        val dir = ctx.applicationInfo.nativeLibraryDir
        for (n in names) {
            val src = "$dir/lib$n.so"
            if (!File(src).exists()) continue
            val dst = "${Paths.BIN}/$n"
            RootShell.exec("cp '$src' $dst.new && chmod 755 $dst.new && mv -f $dst.new $dst")
        }
    }
}

class AndroLinkService : Service() {
    private var servers: List<MiniServer> = emptyList()
    private var started = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("androlink", "AndroLink", NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, "androlink")
            .setContentTitle("AndroLink aktif")
            .setContentText("Patchbay :${Ports.PATCHBAY}  |  Router :${Ports.ROUTER}")
            .setSmallIcon(R.drawable.ic_launcher)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!started) {
            started = true
            val pb = PatchbayServer(Ports.PATCHBAY, readAsset("patchbay.html"))
            val rt = RouterServer(Ports.ROUTER, readAsset("router.html"))
            servers = listOf(pb, rt)
            servers.forEach { it.start() }
            thread(isDaemon = true) {
                Installer.run(this)
                pb.init()
            }
        }
        return START_STICKY
    }

    private fun readAsset(name: String): String =
        assets.open(name).bufferedReader().use { it.readText() }

    override fun onDestroy() {
        servers.forEach { it.stop() }
        super.onDestroy()
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == Intent.ACTION_BOOT_COMPLETED) {
            c.startForegroundService(Intent(c, AndroLinkService::class.java))
        }
    }
}
