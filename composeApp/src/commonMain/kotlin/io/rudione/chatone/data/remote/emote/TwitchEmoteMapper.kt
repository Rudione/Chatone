package io.rudione.chatone.data.remote.emote

import io.rudione.chatone.data.remote.dto.UserEmoteData
import io.rudione.chatone.domain.model.EmoteProvider
import io.rudione.chatone.domain.model.GenericEmote

internal fun UserEmoteData.toGenericEmote(template: String, author: String): GenericEmote {
    fun url(scale: String): String = if (template.isNotEmpty()) {
        template
            .replace("{{id}}", id)
            .replace("{{format}}", "default")
            .replace("{{theme_mode}}", "dark")
            .replace("{{scale}}", scale)
    } else {
        "https://static-cdn.jtvnw.net/emoticons/v2/$id/default/dark/$scale"
    }
    return GenericEmote(
        id = id,
        code = name,
        url1x = url("1.0"),
        url2x = url("2.0"),
        url3x = url("3.0"),
        provider = EmoteProvider.TWITCH,
        authorName = author
    )
}
