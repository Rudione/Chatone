package io.rudione.chatone.presentation.chat.platform

import io.rudione.chatone.domain.model.EmoteProvider
import io.rudione.chatone.domain.model.GenericEmote
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.emote.PlatformEmote

internal fun nativeEmoteProvider(platform: PlatformId): EmoteProvider? = when (platform) {
    PlatformId.Kick -> EmoteProvider.KICK
    else -> null
}

internal fun PlatformEmote.toGenericEmote(provider: EmoteProvider, author: String): GenericEmote = GenericEmote(
    id = id,
    code = code,
    url1x = imageUrl,
    url2x = imageUrl,
    url3x = imageUrl,
    provider = provider,
    authorName = author
)
