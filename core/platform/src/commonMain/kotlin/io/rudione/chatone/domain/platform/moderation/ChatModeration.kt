package io.rudione.chatone.domain.platform.moderation

import io.rudione.chatone.domain.model.AccountRef
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.platform.PlatformOutcome

interface ChatModeration {
    val maxTimeoutSeconds: Int

    suspend fun apply(channel: ChannelRef, actor: AccountRef, action: ModerationAction): PlatformOutcome<Unit>
}
