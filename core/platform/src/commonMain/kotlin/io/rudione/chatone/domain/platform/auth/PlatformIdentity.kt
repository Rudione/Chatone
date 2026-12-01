package io.rudione.chatone.domain.platform.auth

data class PlatformIdentity(
    val userId: String,
    val login: String,
    val displayName: String,
    val avatarUrl: String
)
