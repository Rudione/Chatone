package io.rudione.chatone.domain.platform

import io.rudione.chatone.domain.model.PlatformId

data class PlatformDescriptor(
    val id: PlatformId,
    val displayName: String,
    val brandColor: Long,
    val features: Set<PlatformFeature>,
    val maxMessageLength: Int
) {
    init {
        require(displayName.isNotBlank()) { "Platform name is required" }
        require(maxMessageLength > 0) { "Message length limit must be positive" }
    }

    fun supports(feature: PlatformFeature): Boolean = feature in features
}
