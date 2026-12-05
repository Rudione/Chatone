package io.rudione.chatone.data.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.download_notification_cancel
import chatone.composeapp.generated.resources.download_notification_more
import chatone.composeapp.generated.resources.download_notification_processing
import chatone.composeapp.generated.resources.download_notification_title
import chatone.composeapp.generated.resources.notification_channel_downloads
import io.rudione.chatone.domain.download.DownloadStatus
import io.rudione.chatone.domain.download.MediaDownload
import io.rudione.chatone.presentation.settings.SettingsViewModel
import io.rudione.chatone.shared.R
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import kotlin.math.roundToInt

internal object DownloadNotifications {
    const val NOTIFICATION_ID = 7302
    private const val CHANNEL = "chatone_downloads"

    @Volatile
    var latest: Notification? = null
        private set

    fun build(context: Context, active: List<MediaDownload>): Notification {
        ensureChannel(context)
        val current = active.firstOrNull { it.status != DownloadStatus.QUEUED } ?: active.first()
        val processing = current.status == DownloadStatus.PROCESSING
        val percent = (current.progress * 100).roundToInt().coerceIn(0, 100)
        val name = current.title.ifBlank { current.channelName }
        val detail = if (processing) text { getString(Res.string.download_notification_processing) }
        else "$percent%"
        val more = active.size - 1
        val body = if (more > 0) detail + " · " + text { getString(Res.string.download_notification_more, more) } else detail
        return NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.chatbubbles)
            .setContentTitle(text { getString(Res.string.download_notification_title, name) })
            .setContentText(body)
            .setProgress(100, percent, processing || current.status == DownloadStatus.QUEUED)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setContentIntent(openIntent(context))
            .addAction(0, text { getString(Res.string.download_notification_cancel) }, cancelIntent(context))
            .build()
            .also { latest = it }
    }

    fun fallback(context: Context): Notification {
        ensureChannel(context)
        return NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.chatbubbles)
            .setContentTitle(text { getString(Res.string.notification_channel_downloads) })
            .setProgress(0, 0, true)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    fun post(context: Context, notification: Notification) {
        runCatching {
            context.getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification)
        }
    }

    fun clear(context: Context) {
        latest = null
        runCatching { context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID) }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL) != null) return
            val channel = NotificationChannel(CHANNEL, text { getString(Res.string.notification_channel_downloads) }, NotificationManager.IMPORTANCE_LOW)
            channel.setShowBadge(false)
            manager.createNotificationChannel(channel)
        }
    }

    private fun openIntent(context: Context): PendingIntent? {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        return PendingIntent.getActivity(context, NOTIFICATION_ID, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun cancelIntent(context: Context): PendingIntent = PendingIntent.getService(
        context,
        NOTIFICATION_ID,
        Intent(context, MediaDownloadService::class.java).setAction(MediaDownloadService.ACTION_CANCEL),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun text(block: suspend () -> String): String {
        SettingsViewModel.currentLanguage()
        return runBlocking { block() }
    }
}
