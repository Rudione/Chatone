package io.rudione.chatone.data.chat.core

internal object ChannelKey {
    private val pattern = Regex("^[a-z0-9_]{1,25}$")

    fun of(channel: String): String? = channel.removePrefix("#").lowercase().takeIf(pattern::matches)
}
