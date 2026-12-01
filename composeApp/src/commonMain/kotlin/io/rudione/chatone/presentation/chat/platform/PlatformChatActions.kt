package io.rudione.chatone.presentation.chat.platform

import io.rudione.chatone.domain.model.PlatformAccount
import io.rudione.chatone.data.repository.PlatformAccountRepository
import io.rudione.chatone.domain.model.AccountRef
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.ChatMessage
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.PlatformFailure
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.domain.platform.PlatformRegistry
import io.rudione.chatone.domain.platform.chat.OutgoingMessage
import io.rudione.chatone.domain.platform.moderation.ModerationAction
import kotlinx.coroutines.flow.StateFlow

class PlatformChatActions(
    private val registry: PlatformRegistry,
    private val accounts: PlatformAccountRepository
) {
    data class OwnRoles(val moderator: Boolean = false, val vip: Boolean = false, val broadcaster: Boolean = false) {
        val privileged: Boolean get() = moderator || broadcaster || vip
    }

    val activeAccounts: StateFlow<Map<PlatformId, AccountRef>> get() = accounts.active

    fun actorFor(channel: ChannelRef): AccountRef? = accounts.active.value[channel.platform]

    fun identity(platform: PlatformId): PlatformAccount? = accounts.activeAccount(platform)

    fun canSend(channel: ChannelRef): Boolean = registry[channel.platform]?.sender != null && actorFor(channel) != null

    fun hasSender(channel: ChannelRef): Boolean = registry[channel.platform]?.sender != null

    fun maxTimeoutSeconds(channel: ChannelRef): Int? = registry[channel.platform]?.moderation?.maxTimeoutSeconds

    fun canManageRewards(channel: ChannelRef, channelId: String): Boolean =
        registry[channel.platform]?.rewards != null && isOwner(channel, channelId)

    suspend fun send(
        channel: ChannelRef,
        text: String,
        replyToMessageId: String?,
        emoteIds: Map<String, String>,
        privileged: Boolean
    ): PlatformOutcome<Unit> {
        val sender = registry[channel.platform]?.sender ?: return PlatformOutcome.Failure(PlatformFailure.Unsupported)
        val actor = actorFor(channel) ?: return PlatformOutcome.Failure(PlatformFailure.Unauthorized)
        return sender.send(channel, actor, OutgoingMessage(text, replyToMessageId, emoteIds, privileged))
    }

    suspend fun moderate(channel: ChannelRef, action: ModerationAction): PlatformOutcome<Unit> {
        val moderation = registry[channel.platform]?.moderation ?: return PlatformOutcome.Failure(PlatformFailure.Unsupported)
        val actor = actorFor(channel) ?: return PlatformOutcome.Failure(PlatformFailure.Unauthorized)
        return moderation.apply(channel, actor, action)
    }

    fun ownRolesFrom(channel: ChannelRef, message: ChatMessage): OwnRoles? {
        val actor = actorFor(channel) ?: return null
        if (message.userId != actor.key) return null
        return OwnRoles(moderator = message.isModerator, vip = message.isVip, broadcaster = message.isBroadcaster)
    }

    fun isOwner(channel: ChannelRef, platformUserId: String): Boolean {
        val actor = actorFor(channel) ?: return false
        return platformUserId == actor.key
    }
}
