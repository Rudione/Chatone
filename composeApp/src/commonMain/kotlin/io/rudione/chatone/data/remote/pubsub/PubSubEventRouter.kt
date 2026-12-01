package io.rudione.chatone.data.remote.pubsub

import io.rudione.chatone.data.remote.CommunityPointsParser
import io.rudione.chatone.data.remote.RaidEventParser
import io.rudione.chatone.data.remote.RewardRedemptionParser
import io.rudione.chatone.data.remote.drops.DropEventParser
import io.rudione.chatone.domain.model.IrcEvent

internal object PubSubEventRouter {

    fun route(topic: String, payload: String): IrcEvent? {
        val channelId = PubSubTopics.lastSegment(topic)
        return when {
            topic.startsWith(PubSubTopics.AUTOMOD) -> PubSubModerationParser.autoMod(channelId, payload)
            topic.startsWith(PubSubTopics.MOD_ACTIONS) -> PubSubModerationParser.modAction(channelId, payload)
            topic.startsWith(PubSubTopics.PINNED) -> PubSubLiveEventParser.pinned(channelId, payload)
            topic.startsWith(PubSubTopics.USER_POINTS) -> CommunityPointsParser.parse(payload)
            topic.startsWith(PubSubTopics.CHANNEL_POINTS) -> channelPoints(payload)
            topic.startsWith(PubSubTopics.POLLS) -> PubSubLiveEventParser.poll(channelId, payload)
            topic.startsWith(PubSubTopics.PREDICTIONS) -> PubSubLiveEventParser.prediction(channelId, payload)
            topic.startsWith(RaidEventParser.TOPIC_PREFIX) -> RaidEventParser.parse(topic, payload)
            topic.startsWith(PubSubTopics.USER_DROPS) -> DropEventParser.parse(payload)
            topic.startsWith(PubSubTopics.BROADCAST_SETTINGS) -> BroadcastSettingsParser.parse(channelId, payload)
            else -> null
        }
    }

    private fun channelPoints(payload: String): IrcEvent? {
        RewardRedemptionParser.statusChange(payload)?.let { (channelId, redemptionId) ->
            return IrcEvent.RedemptionResolved(channelId, redemptionId)
        }
        return RewardRedemptionParser.fromPubSub(payload)?.let(IrcEvent::RewardRedeemed)
    }
}
