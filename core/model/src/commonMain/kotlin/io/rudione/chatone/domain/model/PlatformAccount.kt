package io.rudione.chatone.domain.model

data class PlatformAccount(
    val ref: AccountRef,
    val login: String,
    val displayName: String,
    val avatarUrl: String,
    val needsReauth: Boolean = false
)
