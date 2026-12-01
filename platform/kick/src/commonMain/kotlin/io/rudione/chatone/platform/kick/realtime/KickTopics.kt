package io.rudione.chatone.platform.kick.realtime

internal object KickTopics {
    private const val CHAT_PREFIX = "chatrooms."
    private const val CHAT_SUFFIX = ".v2"

    fun forChannel(roomId: Long, channelId: Long): Set<String> = linkedSetOf(
        "$CHAT_PREFIX$roomId$CHAT_SUFFIX",
        "$CHAT_PREFIX$roomId",
        "channel_$channelId",
        "channel.$channelId",
        "predictions-channel-$channelId"
    )

    fun isChatTopic(topic: String): Boolean = topic.startsWith(CHAT_PREFIX) && topic.endsWith(CHAT_SUFFIX)
}
