package io.rudione.chatone.data.remote.pubsub

import io.rudione.chatone.data.remote.RaidEventParser

internal enum class TopicAuth { ACCOUNT, CHANNEL_EVENTS }

internal data class PubSubTopic(val name: String, val auth: TopicAuth)

internal data class TopicGroup(val key: String, val topics: List<PubSubTopic>)

internal object PubSubTopics {
    const val PINNED = "pinned-chat-updates-v1."
    const val USER_POINTS = "community-points-user-v1."
    const val CHANNEL_POINTS = "community-points-channel-v1."
    const val POLLS = "polls."
    const val PREDICTIONS = "predictions-channel-v1."
    const val AUTOMOD = "automod-queue."
    const val MOD_ACTIONS = "chat_moderator_actions."
    const val USER_DROPS = "user-drop-events."
    const val BROADCAST_SETTINGS = "broadcast-settings-update."

    fun channelGroup(channelId: String, userId: String, isMod: Boolean): TopicGroup = TopicGroup(
        key = "channel:$channelId:$userId",
        topics = buildList {
            add(PubSubTopic("$PINNED$channelId", TopicAuth.ACCOUNT))
            add(PubSubTopic("$CHANNEL_POINTS$channelId", TopicAuth.CHANNEL_EVENTS))
            add(PubSubTopic("$POLLS$channelId", TopicAuth.ACCOUNT))
            add(PubSubTopic("$PREDICTIONS$channelId", TopicAuth.ACCOUNT))
            add(PubSubTopic("${RaidEventParser.TOPIC_PREFIX}$channelId", TopicAuth.ACCOUNT))
            add(PubSubTopic("$BROADCAST_SETTINGS$channelId", TopicAuth.ACCOUNT))
            if (isMod) {
                add(PubSubTopic("$AUTOMOD$userId.$channelId", TopicAuth.CHANNEL_EVENTS))
                add(PubSubTopic("$MOD_ACTIONS$userId.$channelId", TopicAuth.CHANNEL_EVENTS))
            }
        }
    )

    fun userGroup(userId: String): TopicGroup = TopicGroup(
        key = "user:$userId",
        topics = listOf(
            PubSubTopic("$USER_POINTS$userId", TopicAuth.CHANNEL_EVENTS),
            PubSubTopic("$USER_DROPS$userId", TopicAuth.CHANNEL_EVENTS)
        )
    )

    fun lastSegment(topic: String): String = topic.substringAfterLast('.')
}
