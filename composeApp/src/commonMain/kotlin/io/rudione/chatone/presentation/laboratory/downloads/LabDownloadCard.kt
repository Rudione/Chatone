package io.rudione.chatone.presentation.laboratory.downloads

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.lab_downloads_audio
import chatone.composeapp.generated.resources.lab_downloads_cancel
import chatone.composeapp.generated.resources.lab_downloads_delete
import chatone.composeapp.generated.resources.lab_downloads_failed_interrupted
import chatone.composeapp.generated.resources.lab_downloads_failed_network
import chatone.composeapp.generated.resources.lab_downloads_failed_source
import chatone.composeapp.generated.resources.lab_downloads_failed_storage
import chatone.composeapp.generated.resources.lab_downloads_part
import chatone.composeapp.generated.resources.lab_downloads_processing
import chatone.composeapp.generated.resources.lab_downloads_queued
import chatone.composeapp.generated.resources.lab_downloads_retry
import coil3.compose.AsyncImage
import io.rudione.chatone.domain.download.DownloadFailure
import io.rudione.chatone.domain.download.DownloadFormat
import io.rudione.chatone.domain.download.DownloadStatus
import io.rudione.chatone.domain.download.MediaDownload
import io.rudione.chatone.icons.lucide.Headphones
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.RefreshCw
import io.rudione.chatone.icons.lucide.Trash2
import io.rudione.chatone.icons.lucide.X
import io.rudione.chatone.presentation.components.ChatoneIconButton
import io.rudione.chatone.presentation.media.byteSizeText
import io.rudione.chatone.presentation.profile.formatDuration
import io.rudione.chatone.presentation.text.shortDateTime
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LabDownloadCard(download: MediaDownload, send: (LabDownloadsEvent) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(CardShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(enabled = download.playable) { send(LabDownloadsEvent.Open(download.id)) }
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Thumbnail(download)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                download.title.ifBlank { download.channelName },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                listOfNotNull(download.channelName, (download.airedAtMs ?: download.savedAtMs).let(::shortDateTime)).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            StatusLine(download)
        }
        Actions(download, send)
    }
}

@Composable
private fun Thumbnail(download: MediaDownload) {
    Box(
        Modifier.width(ThumbWidth).aspectRatio(16f / 9f).clip(ThumbShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    ) {
        AsyncImage(
            model = download.thumbnailPath?.let { FILE_SCHEME + it } ?: download.thumbnailUrl.ifBlank { null },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (download.format == DownloadFormat.AUDIO) {
            Icon(
                Lucide.Headphones,
                contentDescription = stringResource(Res.string.lab_downloads_audio),
                tint = Color.White,
                modifier = Modifier.align(Alignment.TopStart).padding(5.dp).size(16.dp)
            )
        }
        if (download.durationSeconds > 0) {
            Text(
                formatDuration(download.durationSeconds),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                    .clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
private fun StatusLine(download: MediaDownload) {
    when (download.status) {
        DownloadStatus.DONE -> Text(
            listOfNotNull(
                if (download.format == DownloadFormat.AUDIO) stringResource(Res.string.lab_downloads_audio) else download.quality.ifBlank { null },
                download.startSeconds.takeIf { it > 0 }?.let { stringResource(Res.string.lab_downloads_part, formatDuration(it)) },
                byteSizeText(download.sizeBytes)
            ).joinToString(" · "),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        DownloadStatus.FAILED -> Text(
            stringResource(failureText(download.failure)),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.error
        )
        else -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val label = when (download.status) {
                DownloadStatus.QUEUED -> stringResource(Res.string.lab_downloads_queued)
                DownloadStatus.PROCESSING -> stringResource(Res.string.lab_downloads_processing)
                else -> "${(download.progress * 100).toInt()}%"
            }
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            AnimatedVisibility(visible = download.status == DownloadStatus.RUNNING) {
                LinearProgressIndicator(
                    progress = { download.progress },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                )
            }
            if (download.status == DownloadStatus.PROCESSING || download.status == DownloadStatus.QUEUED) {
                LinearProgressIndicator(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)))
            }
        }
    }
}

@Composable
private fun Actions(download: MediaDownload, send: (LabDownloadsEvent) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        when {
            download.status.isActive -> ActionIcon(Lucide.X, stringResource(Res.string.lab_downloads_cancel)) { send(LabDownloadsEvent.Cancel(download.id)) }
            download.status == DownloadStatus.FAILED -> {
                ActionIcon(Lucide.RefreshCw, stringResource(Res.string.lab_downloads_retry)) { send(LabDownloadsEvent.Retry(download.id)) }
                ActionIcon(Lucide.Trash2, stringResource(Res.string.lab_downloads_delete)) { send(LabDownloadsEvent.AskDelete(download.id)) }
            }
            else -> ActionIcon(Lucide.Trash2, stringResource(Res.string.lab_downloads_delete)) { send(LabDownloadsEvent.AskDelete(download.id)) }
        }
    }
}

@Composable
private fun ActionIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    ChatoneIconButton(onClick = onClick) {
        Icon(icon, description, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

private fun failureText(failure: DownloadFailure?) = when (failure) {
    DownloadFailure.STORAGE -> Res.string.lab_downloads_failed_storage
    DownloadFailure.SOURCE -> Res.string.lab_downloads_failed_source
    DownloadFailure.INTERRUPTED -> Res.string.lab_downloads_failed_interrupted
    DownloadFailure.NETWORK, null -> Res.string.lab_downloads_failed_network
}

private const val FILE_SCHEME = "file://"
private val CardShape = RoundedCornerShape(topStart = 20.dp, topEnd = 8.dp, bottomEnd = 20.dp, bottomStart = 8.dp)
private val ThumbShape = RoundedCornerShape(12.dp)
private val ThumbWidth = 120.dp
