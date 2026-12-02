package io.rudione.chatone.presentation.components

import androidx.compose.runtime.compositionLocalOf
import io.rudione.chatone.domain.streamer.StreamerModeState

val LocalStreamerPrivacy = compositionLocalOf { StreamerModeState() }
