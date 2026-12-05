package io.rudione.chatone.presentation.components.channel.picker

import androidx.compose.runtime.Immutable
import io.rudione.chatone.domain.model.PlatformId

@Immutable
internal data class ChannelPickerEntry(
    val key: String,
    val name: String,
    val avatarUrl: String,
    val live: Boolean,
    val taken: Boolean,
    val platform: PlatformId? = null
)
