package io.rudione.chatone.data.remote.pubsub

internal data class PubSubWatch(
    val accessToken: String,
    val userId: String,
    val channelId: String,
    val isMod: Boolean
)

internal data class PlannedGroup(val key: String, val topics: Map<String, TopicTokens>)

internal object PubSubPlanner {
    const val TOPICS_PER_CONNECTION = 50

    fun groups(watches: Collection<PubSubWatch>, channelEventsToken: (String) -> String): List<PlannedGroup> {
        val channels = LinkedHashMap<String, PubSubWatch>()
        val users = LinkedHashMap<String, PubSubWatch>()
        watches.forEach { watch ->
            val key = "${watch.channelId}:${watch.userId}"
            val previous = channels[key]
            channels[key] = if (previous == null) watch else watch.copy(isMod = watch.isMod || previous.isMod)
            users[watch.userId] = watch
        }
        val channelGroups = channels.values.map { watch ->
            plan(PubSubTopics.channelGroup(watch.channelId, watch.userId, watch.isMod), watch.accessToken, channelEventsToken)
        }
        val userGroups = users.values.map { watch ->
            plan(PubSubTopics.userGroup(watch.userId), watch.accessToken, channelEventsToken)
        }
        return userGroups + channelGroups
    }

    fun assign(groups: List<PlannedGroup>, previous: Map<String, Int>, capacity: Int = TOPICS_PER_CONNECTION): Map<String, Int> {
        val load = HashMap<Int, Int>()
        val result = LinkedHashMap<String, Int>()
        val pending = ArrayList<PlannedGroup>()
        groups.forEach { group ->
            val shard = previous[group.key]
            if (shard != null && (load[shard] ?: 0) + group.topics.size <= capacity) {
                result[group.key] = shard
                load[shard] = (load[shard] ?: 0) + group.topics.size
            } else {
                pending += group
            }
        }
        pending.forEach { group ->
            val size = group.topics.size
            val shard = load.keys.sorted().firstOrNull { (load[it] ?: 0) + size <= capacity } ?: nextShard(load.keys)
            result[group.key] = shard
            load[shard] = (load[shard] ?: 0) + size
        }
        return result
    }

    private fun nextShard(used: Set<Int>): Int {
        var shard = 0
        while (shard in used) shard++
        return shard
    }

    private fun plan(group: TopicGroup, accountToken: String, channelEventsToken: (String) -> String): PlannedGroup {
        val eventsToken = channelEventsToken(accountToken).ifEmpty { accountToken }
        return PlannedGroup(
            key = group.key,
            topics = group.topics.associate { topic ->
                topic.name to when (topic.auth) {
                    TopicAuth.ACCOUNT -> TopicTokens(accountToken, null)
                    TopicAuth.CHANNEL_EVENTS -> TopicTokens(eventsToken, accountToken.takeIf { it != eventsToken })
                }
            }
        )
    }
}
