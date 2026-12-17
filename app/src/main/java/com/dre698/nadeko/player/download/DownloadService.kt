package com.dre698.nadeko.player.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.dre698.nadeko.player.MainActivity
import com.dre698.nadeko.player.i18n.tr
import com.dre698.nadeko.player.nadeko
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Foreground service that only exists to keep downloads running (and visible) while the queue has songs. */
class DownloadService : Service() {
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, tr("Downloads"), NotificationManager.IMPORTANCE_LOW))
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val first = build(emptyList())
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, first, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else startForeground(ID, first)
        if (job == null) {
            val app = applicationContext.nadeko
            job = app.scope.launch {
                app.downloads.items.collect { list ->
                    if (list.isEmpty()) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        getSystemService(NotificationManager::class.java).notify(ID, build(list))
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        job?.cancel()
        job = null
        super.onDestroy()
    }

    private fun build(list: List<Downloads.Item>): Notification {
        val current = list.firstOrNull { it.percent >= 0 } ?: list.firstOrNull()
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val title = if (list.size > 1) "${tr("Downloading")} (${list.size})" else tr("Downloading")
        val builder = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        if (current != null) {
            builder.setContentText(current.song.title)
            builder.setProgress(100, current.percent.coerceAtLeast(0), current.percent < 0)
        }
        return builder.build()
    }

    private companion object {
        const val CHANNEL = "downloads"
        const val ID = 42
    }
}
