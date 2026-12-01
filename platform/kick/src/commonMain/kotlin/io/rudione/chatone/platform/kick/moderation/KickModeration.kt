package io.rudione.chatone.platform.kick.moderation

import io.rudione.chatone.domain.model.AccountRef
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.PlatformFailure
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.domain.platform.auth.AccessTokens
import io.rudione.chatone.domain.platform.moderation.ChatModeration
import io.rudione.chatone.domain.platform.moderation.ModerationAction
import io.rudione.chatone.platform.kick.KickIds
import io.rudione.chatone.platform.kick.api.KickPublicApi
import io.rudione.chatone.platform.kick.channel.KickChannelResolver
import io.rudione.chatone.platform.kick.chat.KickMessageEncoder

internal class KickModeration(
    private val resolver: KickChannelResolver,
    private val api: KickPublicApi,
    private val tokens: AccessTokens
) : ChatModeration {

    override val maxTimeoutSeconds: Int = MAX_TIMEOUT_MINUTES * 60

    override suspend fun apply(channel: ChannelRef, actor: AccountRef, action: ModerationAction): PlatformOutcome<Unit> {
        if (channel.platform != PlatformId.Kick || actor.platform != PlatformId.Kick || !action.isValid()) {
            return PlatformOutcome.Failure(PlatformFailure.InvalidInput)
        }
        val broadcaster = when (val outcome = resolver.resolve(channel.slug)) {
            is PlatformOutcome.Success -> outcome.value.userId
            is PlatformOutcome.Failure -> return outcome
        }
        val token = tokens.forAccount(actor) ?: return PlatformOutcome.Failure(PlatformFailure.Unauthorized)
        return when (action) {
            is ModerationAction.Ban -> api.ban(token, broadcaster, target(action.userId), null, reason(action.reason))
            is ModerationAction.Timeout -> api.ban(token, broadcaster, target(action.userId), minutesOf(action.seconds), reason(action.reason))
            is ModerationAction.Unban -> api.unban(token, broadcaster, target(action.userId))
            is ModerationAction.DeleteMessage -> api.deleteMessage(token, action.messageId)
        }
    }

    private fun ModerationAction.isValid(): Boolean = when (this) {
        is ModerationAction.Ban -> KickIds.parseUser(userId) != null
        is ModerationAction.Timeout -> KickIds.parseUser(userId) != null && seconds > 0
        is ModerationAction.Unban -> KickIds.parseUser(userId) != null
        is ModerationAction.DeleteMessage -> KickIds.MESSAGE_ID.matches(messageId)
    }

    private fun target(userId: String): Long = KickIds.parseUser(userId) ?: 0

    private fun reason(text: String?): String? = KickMessageEncoder.cleanReason(text, MAX_REASON)

    private fun minutesOf(seconds: Int): Int = ((seconds + 59) / 60).coerceIn(1, MAX_TIMEOUT_MINUTES)

    private companion object {
        const val MAX_TIMEOUT_MINUTES = 10_080
        const val MAX_REASON = 300
    }
}
