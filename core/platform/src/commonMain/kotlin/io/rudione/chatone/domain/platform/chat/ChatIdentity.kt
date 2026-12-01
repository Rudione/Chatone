package io.rudione.chatone.domain.platform.chat

import io.rudione.chatone.domain.model.AccountRef

sealed interface ChatIdentity {
    data object Anonymous : ChatIdentity
    data class Signed(val account: AccountRef) : ChatIdentity
}
