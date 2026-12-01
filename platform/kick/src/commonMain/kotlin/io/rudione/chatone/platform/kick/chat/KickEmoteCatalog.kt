package io.rudione.chatone.platform.kick.chat

import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.PlatformFailure
import io.rudione.chatone.domain.platform.PlatformOutcome
import io.rudione.chatone.domain.platform.emote.EmoteCatalog
import io.rudione.chatone.domain.platform.emote.PlatformEmote
import io.rudione.chatone.domain.platform.emote.PlatformEmotes
import io.rudione.chatone.platform.kick.KickUrls
import io.rudione.chatone.platform.kick.api.KickWebApi
import io.rudione.chatone.platform.kick.api.dto.KickEmoteDto
import io.rudione.chatone.platform.kick.api.dto.KickEmoteSetDto
import io.rudione.chatone.platform.kick.channel.KickChannelResolver

internal class KickEmoteCatalog(
    private val resolver: KickChannelResolver,
    private val api: KickWebApi
) : EmoteCatalog {

    override suspend fun emotes(channel: ChannelRef): PlatformOutcome<PlatformEmotes> {
        if (channel.platform != PlatformId.Kick) return PlatformOutcome.Failure(PlatformFailure.InvalidInput)
        val resolved = when (val outcome = resolver.resolve(channel.slug)) {
            is PlatformOutcome.Success -> outcome.value
            is PlatformOutcome.Failure -> return outcome
        }
        return when (val sets = api.emoteSets(resolved.ref.slug)) {
            is PlatformOutcome.Failure -> sets
            is PlatformOutcome.Success -> {
                val (own, shared) = sets.value.take(MAX_SETS).partition { it.isChannelSet() }
                PlatformOutcome.Success(PlatformEmotes(channel = own.toEmotes(), global = shared.toEmotes()))
            }
        }
    }

    private fun KickEmoteSetDto.isChannelSet(): Boolean = slug != null

    private fun List<KickEmoteSetDto>.toEmotes(): List<PlatformEmote> =
        asSequence()
            .flatMap { it.emotes.asSequence().take(MAX_EMOTES_PER_SET) }
            .mapNotNull { it.toPlatformEmote() }
            .distinctBy { it.id }
            .toList()

    private fun KickEmoteDto.toPlatformEmote(): PlatformEmote? {
        if (id <= 0 || !CODE.matches(name)) return null
        return PlatformEmote(
            id = id.toString(),
            code = name,
            imageUrl = KickUrls.emote(id.toString()),
            subscribersOnly = subscribersOnly
        )
    }

    private companion object {
        const val MAX_SETS = 16
        const val MAX_EMOTES_PER_SET = 1_000
        val CODE = Regex("[A-Za-z0-9_]{1,100}")
    }
}
