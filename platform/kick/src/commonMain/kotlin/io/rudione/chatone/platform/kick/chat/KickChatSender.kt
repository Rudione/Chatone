package io.rudione.chatone.platform.kick.chat

import io.rudione.chatone.domain.model.AccountRef
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.PlatformFailure
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.domain.platform.auth.AccessTokens
import io.rudione.chatone.domain.platform.chat.ChatSender
import io.rudione.chatone.domain.platform.chat.OutgoingMessage
import io.rudione.chatone.platform.kick.KickIds
import io.rudione.chatone.platform.kick.api.KickPublicApi
import io.rudione.chatone.platform.kick.channel.KickChannelResolver

internal class KickChatSender(
    private val resolver: KickChannelResolver,
    private val api: KickPublicApi,
    private val tokens: AccessTokens,
    private val limiter: KickSendLimiter
) : ChatSender {

    override suspend fun send(channel: ChannelRef, actor: AccountRef, message: OutgoingMessage): PlatformOutcome<Unit> {
        if (channel.platform != PlatformId.Kick || actor.platform != PlatformId.Kick) return invalid()
        val reply = message.replyToMessageId
        if (reply != null && !KickIds.MESSAGE_ID.matches(reply)) return invalid()
        val content = KickMessageEncoder.encode(message.text, message.emoteIds, MAX_LENGTH) ?: return invalid()
        val resolved = when (val outcome = resolver.resolve(channel.slug)) {
            is PlatformOutcome.Success -> outcome.value
            is PlatformOutcome.Failure -> return outcome
        }
        limiter.acquire("${actor.key}|${resolved.userId}", message.privileged)?.let { wait ->
            return PlatformOutcome.Failure(PlatformFailure.RateLimited(wait))
        }
        val token = tokens.forAccount(actor) ?: return PlatformOutcome.Failure(PlatformFailure.Unauthorized)
        return api.sendChat(token, resolved.userId, content, reply)
    }

    private fun invalid(): PlatformOutcome<Unit> = PlatformOutcome.Failure(PlatformFailure.InvalidInput)

    companion object {
        const val MAX_LENGTH = 500
    }
}
