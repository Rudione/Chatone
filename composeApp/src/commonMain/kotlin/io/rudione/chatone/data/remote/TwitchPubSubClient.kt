package io.rudione.chatone.data.remote

import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.rudione.chatone.data.remote.pubsub.PubSubConnection
import io.rudione.chatone.data.remote.pubsub.PubSubEventRouter
import io.rudione.chatone.data.remote.pubsub.PubSubPlanner
import io.rudione.chatone.data.remote.pubsub.PubSubWatch
import io.rudione.chatone.data.remote.pubsub.TopicTokens
import io.rudione.chatone.domain.model.IrcEvent
import io.rudione.chatone.util.network.NetworkMonitor
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class TwitchPubSubClient(
    private val httpClient: HttpClient,
    private val scope: CoroutineScope,
    private val channelEventsToken: (String) -> String = { it },
    private val networkMonitor: NetworkMonitor = NetworkMonitor(scope)
) {
    private val _events = MutableSharedFlow<IrcEvent>(
        extraBufferCapacity = 512,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val events: SharedFlow<IrcEvent> = _events

    private val lock = SynchronizedObject()
    private val watches = LinkedHashMap<String, PubSubWatch>()
    private val reconcileLock = Mutex()
    private val connections = HashMap<Int, PubSubConnection>()
    private var assignment: Map<String, Int> = emptyMap()

    fun watch(owner: String, accessToken: String, userId: String, channelId: String, isMod: Boolean = false) {
        if (owner.isEmpty() || accessToken.isEmpty() || userId.isEmpty() || channelId.isEmpty()) return
        val next = PubSubWatch(accessToken, userId, channelId, isMod)
        val changed = synchronized(lock) { watches.put(owner, next) != next }
        if (changed) reconcile()
    }

    fun release(owner: String) {
        val removed = synchronized(lock) { watches.remove(owner) }
        if (removed != null) reconcile()
    }

    fun disconnect() {
        synchronized(lock) { watches.clear() }
        reconcile()
    }

    fun refreshTokens() {
        reconcile()
    }

    private fun reconcile() {
        scope.launch {
            reconcileLock.withLock {
                val snapshot = synchronized(lock) { watches.values.toList() }
                val groups = PubSubPlanner.groups(snapshot, channelEventsToken)
                assignment = PubSubPlanner.assign(groups, assignment)
                val perShard = HashMap<Int, HashMap<String, TopicTokens>>()
                groups.forEach { group ->
                    val shard = assignment[group.key] ?: return@forEach
                    perShard.getOrPut(shard) { HashMap() }.putAll(group.topics)
                }
                (connections.keys - perShard.keys).forEach { shard ->
                    connections.remove(shard)?.update(emptyMap())
                }
                perShard.forEach { (shard, topics) ->
                    connections.getOrPut(shard) { PubSubConnection(httpClient, scope, networkMonitor, ::dispatch) }.update(topics)
                }
                Napier.d("PubSub topics: ${perShard.values.sumOf { it.size }} on ${perShard.size} socket(s)", tag = TAG)
            }
        }
    }

    private fun dispatch(topic: String, payload: String) {
        val event = PubSubEventRouter.route(topic, payload) ?: return
        _events.tryEmit(event)
    }

    private companion object {
        const val TAG = "TwitchPubSub"
    }
}
