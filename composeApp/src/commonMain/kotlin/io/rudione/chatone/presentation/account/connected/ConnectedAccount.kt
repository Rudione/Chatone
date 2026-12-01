package io.rudione.chatone.presentation.account.connected

import androidx.compose.runtime.Immutable
import io.rudione.chatone.domain.model.AccountRef
import io.rudione.chatone.domain.model.PlatformId

@Immutable
data class ConnectedAccount(
    val ref: AccountRef,
    val login: String,
    val displayName: String,
    val avatarUrl: String,
    val active: Boolean,
    val needsReauth: Boolean = false
) {
    val platform: PlatformId get() = ref.platform
    val key: String get() = ref.key
    val label: String get() = displayName.ifBlank { login }
}
