package io.rudione.chatone.data.download

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import io.rudione.chatone.domain.download.MediaDownloads
import org.koin.android.ext.android.inject

class MediaDownloadService : Service() {

    private val downloads: MediaDownloads by inject()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            downloads.items.value.filter { it.status.isActive }.forEach { downloads.cancel(it.id) }
            return START_NOT_STICKY
        }
        val entered = runCatching {
            val notification = DownloadNotifications.latest ?: DownloadNotifications.fallback(this)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    DownloadNotifications.NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(DownloadNotifications.NOTIFICATION_ID, notification)
            }
        }.isSuccess
        if (!entered) stopSelf()
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopSelf()
    }

    companion object {
        const val ACTION_CANCEL = "io.rudione.chatone.action.CANCEL_DOWNLOADS"
    }
}
