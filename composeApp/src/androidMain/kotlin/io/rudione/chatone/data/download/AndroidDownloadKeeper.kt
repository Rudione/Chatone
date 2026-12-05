package io.rudione.chatone.data.download

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import io.rudione.chatone.domain.download.DownloadKeeper
import io.rudione.chatone.domain.download.MediaDownload

class AndroidDownloadKeeper(context: Context) : DownloadKeeper {
    private val context = context.applicationContext

    @Volatile
    private var started = false

    override fun update(active: List<MediaDownload>) {
        val intent = Intent(context, MediaDownloadService::class.java)
        if (active.isEmpty()) {
            if (started) runCatching { context.stopService(intent) }
            started = false
            DownloadNotifications.clear(context)
            return
        }
        val notification = DownloadNotifications.build(context, active)
        if (started) {
            DownloadNotifications.post(context, notification)
            return
        }
        started = runCatching { ContextCompat.startForegroundService(context, intent) }.isSuccess
    }
}
