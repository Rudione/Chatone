package io.rudione.chatone.presentation.media

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.media_download
import chatone.composeapp.generated.resources.media_download_audio
import chatone.composeapp.generated.resources.media_download_estimate
import chatone.composeapp.generated.resources.media_download_format
import chatone.composeapp.generated.resources.media_download_from_here
import chatone.composeapp.generated.resources.media_download_hour
import chatone.composeapp.generated.resources.media_download_length
import chatone.composeapp.generated.resources.media_download_minutes
import chatone.composeapp.generated.resources.media_download_part
import chatone.composeapp.generated.resources.media_download_start
import chatone.composeapp.generated.resources.media_download_to_end
import chatone.composeapp.generated.resources.media_download_unavailable
import chatone.composeapp.generated.resources.media_download_video
import chatone.composeapp.generated.resources.media_download_where
import chatone.composeapp.generated.resources.media_download_whole
import chatone.composeapp.generated.resources.media_quality
import io.rudione.chatone.domain.download.DownloadFormat
import io.rudione.chatone.domain.download.DownloadOptions
import io.rudione.chatone.domain.download.DownloadRange
import io.rudione.chatone.icons.lucide.Download
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.presentation.components.ChatoneChip
import io.rudione.chatone.presentation.components.expressive.PillButton
import io.rudione.chatone.presentation.components.expressive.PillSegmented
import io.rudione.chatone.presentation.profile.formatDuration
import org.jetbrains.compose.resources.stringResource

private val PART_LENGTHS = listOf(10 * 60, 30 * 60, 60 * 60)
private const val TO_END = -1
private const val DEFAULT_MAX_HEIGHT = 1080

@Composable
internal fun MediaDownloadSheet(
    sheet: DownloadSheetState?,
    landscape: Boolean,
    onEvent: (MediaViewerEvent) -> Unit
) {
    MediaPanel(
        visible = sheet != null,
        landscape = landscape,
        title = stringResource(Res.string.media_download),
        onDismiss = { onEvent(MediaViewerEvent.CloseDownload) }
    ) {
        when {
            sheet == null -> Unit
            sheet.loading -> Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(26.dp), strokeWidth = 2.5.dp)
            }
            sheet.options == null -> Text(
                stringResource(Res.string.media_download_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(14.dp)
            )
            else -> DownloadForm(sheet.options, sheet.positionSeconds, onEvent)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DownloadForm(options: DownloadOptions, positionSeconds: Int, onEvent: (MediaViewerEvent) -> Unit) {
    val defaultQuality = remember(options) {
        (options.qualities.firstOrNull { it.height in 1..DEFAULT_MAX_HEIGHT } ?: options.qualities.first()).id
    }
    var format by rememberSaveable { mutableStateOf(DownloadFormat.VIDEO) }
    var qualityId by rememberSaveable(options) { mutableStateOf(defaultQuality) }
    var fromHere by rememberSaveable { mutableStateOf(false) }
    var length by rememberSaveable { mutableStateOf(PART_LENGTHS[1]) }
    val canSplit = options.supportsRange && positionSeconds > 0 && positionSeconds < options.durationSeconds - 1
    val partial = fromHere && canSplit
    val start = if (partial) positionSeconds else 0
    val remaining = (options.durationSeconds - start).coerceAtLeast(0)
    val seconds = if (partial && length != TO_END) length.coerceAtMost(remaining) else remaining
    val quality = options.qualities.firstOrNull { it.id == qualityId } ?: options.qualities.first()
    val estimate = if (format == DownloadFormat.AUDIO) options.estimatedAudioBytes(seconds) else quality.estimatedBytes(seconds)

    if (options.audioAvailable) {
        PanelSectionTitle(stringResource(Res.string.media_download_format))
        PillSegmented(
            options = listOf(
                DownloadFormat.VIDEO to stringResource(Res.string.media_download_video),
                DownloadFormat.AUDIO to stringResource(Res.string.media_download_audio)
            ),
            selected = format,
            onSelect = { format = it },
            modifier = Modifier.padding(horizontal = 8.dp)
        )
    }
    AnimatedVisibility(visible = format == DownloadFormat.VIDEO) {
        Column {
            PanelSectionTitle(stringResource(Res.string.media_quality))
            ChipRow {
                options.qualities.forEach { option ->
                    ChatoneChip(option.label, { qualityId = option.id }, selected = option.id == quality.id, height = 36.dp)
                }
            }
        }
    }
    if (canSplit) {
        PanelSectionTitle(stringResource(Res.string.media_download_part))
        PillSegmented(
            options = listOf(
                false to stringResource(Res.string.media_download_whole),
                true to stringResource(Res.string.media_download_from_here, formatDuration(positionSeconds))
            ),
            selected = fromHere,
            onSelect = { fromHere = it },
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        AnimatedVisibility(visible = fromHere) {
            Column {
                PanelSectionTitle(stringResource(Res.string.media_download_length))
                ChipRow {
                    PART_LENGTHS.forEach { option ->
                        ChatoneChip(lengthLabel(option), { length = option }, selected = length == option, height = 36.dp)
                    }
                    ChatoneChip(stringResource(Res.string.media_download_to_end), { length = TO_END }, selected = length == TO_END, height = 36.dp)
                }
            }
        }
    }
    Column(Modifier.padding(horizontal = 10.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (estimate != null) {
            Text(
                stringResource(Res.string.media_download_estimate, byteSizeText(estimate), formatDuration(seconds)),
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Text(
            stringResource(Res.string.media_download_where),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    PillButton(
        text = stringResource(Res.string.media_download_start),
        icon = Lucide.Download,
        onClick = {
            val range = if (partial) DownloadRange(start, length.takeIf { it != TO_END }) else DownloadRange.Whole
            onEvent(MediaViewerEvent.StartDownload(format, quality.id, range))
        },
        height = 48.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) { content() }
}

@Composable
private fun lengthLabel(seconds: Int): String =
    if (seconds % 3600 == 0) stringResource(Res.string.media_download_hour, seconds / 3600)
    else stringResource(Res.string.media_download_minutes, seconds / 60)
