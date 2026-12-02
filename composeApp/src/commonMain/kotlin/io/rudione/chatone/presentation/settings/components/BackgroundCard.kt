package io.rudione.chatone.presentation.settings.components

import io.rudione.chatone.icons.lucide.Image
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.presentation.components.rows.SettingsMetrics
import io.rudione.chatone.presentation.components.rows.RowDivider
import io.rudione.chatone.presentation.components.rows.SettingsRowFrame
import io.rudione.chatone.presentation.components.rows.SliderRow
import io.rudione.chatone.presentation.components.ChatoneButtonTone
import io.rudione.chatone.presentation.components.ChatoneButton
import chatone.composeapp.generated.resources.images
import chatone.composeapp.generated.resources.settings_background_preview
import chatone.composeapp.generated.resources.settings_change_image
import chatone.composeapp.generated.resources.settings_chat_background_image
import chatone.composeapp.generated.resources.settings_choose_background_image
import chatone.composeapp.generated.resources.settings_overlay_opacity
import chatone.composeapp.generated.resources.settings_overlay_opacity_help
import chatone.composeapp.generated.resources.settings_supports_image_formats
import org.jetbrains.compose.resources.stringResource
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import io.rudione.chatone.icons.material.Icons
import io.rudione.chatone.icons.material.filled.*
import io.rudione.chatone.icons.material.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import coil3.compose.AsyncImage
import io.rudione.chatone.presentation.theme.LocalWallpaperController
import io.rudione.chatone.presentation.theme.applyChatBlurOverlay
import kotlin.math.roundToInt
import io.rudione.chatone.presentation.settings.SettingsState
import io.rudione.chatone.presentation.settings.SettingsEvent
import io.rudione.chatone.presentation.settings.SettingsViewModel
import io.rudione.chatone.util.media.pickImageFile
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import io.rudione.chatone.presentation.components.ChatoneIconButton

@Composable
internal fun BackgroundCard(state: SettingsState, vm: SettingsViewModel) {
    val wallpaperController = LocalWallpaperController.current
    val wallpaper by remember { derivedStateOf { wallpaperController.state } }
    val scope = rememberCoroutineScope()
    val hasImage = state.wallpaperPath.isNotBlank()
    SettingsGroup(stringResource(Res.string.settings_chat_background_image)) {
        if (hasImage) {
            AsyncImage(
                model = state.wallpaperPath,
                contentDescription = stringResource(Res.string.settings_background_preview),
                modifier = Modifier
                    .padding(horizontal = SettingsMetrics.rowHorizontal, vertical = 4.dp)
                    .fillMaxWidth()
                    .height(PreviewHeight)
                    .clip(PreviewShape)
                    .applyChatBlurOverlay(
                        type = wallpaper.blurType,
                        radius = wallpaper.blurRadius,
                        dominantColor = wallpaper.dominantColor,
                        overlayDimming = wallpaper.overlayDimming
                    ),
                contentScale = ContentScale.Crop
            )
        }
        SettingsRowFrame {
            Icon(
                painterResource(Res.drawable.images),
                null,
                modifier = Modifier.size(SettingsMetrics.icon),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(SettingsMetrics.controlGap))
            Text(
                if (hasImage) state.wallpaperPath.substringAfterLast("/").substringAfterLast("\\")
                else stringResource(Res.string.settings_supports_image_formats),
                style = MaterialTheme.typography.bodyMedium,
                color = if (hasImage) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(SettingsMetrics.controlGap))
            if (hasImage) {
                ChatoneIconButton(
                    onClick = { vm.sendEvent(SettingsEvent.OnWallpaperPathChanged("")) },
                    modifier = Modifier.size(SettingsMetrics.buttonHeight)
                ) {
                    Icon(Icons.Filled.Close, null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(4.dp))
            }
            ChatoneButton(
                text = stringResource(if (hasImage) Res.string.settings_change_image else Res.string.settings_choose_background_image),
                onClick = { scope.launch { pickImageFile()?.let { vm.sendEvent(SettingsEvent.OnWallpaperPathChanged(it)) } } },
                tone = ChatoneButtonTone.Neutral,
                icon = Lucide.Image,
                height = SettingsMetrics.buttonHeight
            )
        }
        RowDivider()
        SliderRow(
            label = stringResource(Res.string.settings_overlay_opacity),
            value = wallpaper.overlayDimming,
            valueRange = 0f..1f,
            steps = 0,
            valueLabel = "${(wallpaper.overlayDimming * 100).roundToInt()}%",
            help = stringResource(Res.string.settings_overlay_opacity_help)
        ) {
            wallpaperController.updateOverlayDimming(it)
            vm.sendEvent(SettingsEvent.OnWallpaperDisplayConfigChanged(wallpaperController.state.displayConfig))
        }
    }
}

private val PreviewHeight = if (SettingsMetrics.compact) 120.dp else 150.dp
private val PreviewShape = RoundedCornerShape(if (SettingsMetrics.compact) 10.dp else 14.dp)
