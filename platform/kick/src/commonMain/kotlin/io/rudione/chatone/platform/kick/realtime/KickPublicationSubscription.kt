package io.rudione.chatone.platform.kick.realtime

import io.github.aakira.napier.Napier
import io.rudione.chatone.util.concurrent.BudgetedChannel

internal class KickPublicationSubscription(
    internal val topics: Set<String>,
    private val unsubscribe: (KickPublicationSubscription) -> Unit
) {
    private val queue = BudgetedChannel<KickPublication>(CAPACITY, 24L * 1024 * 1024)
    val publications = queue.asFlow()

    // Access is serialized by the realtime client's subscriber lock.
    internal var rejectedCount = 0L
        private set

    internal fun publish(publication: KickPublication, estimatedCost: Long) {
        if (!queue.trySend(publication, estimatedCost)) {
            val rejected = ++rejectedCount
            if (rejected == 1L || rejected % 1024 == 0L) {
                Napier.w("Kick subscription buffer full, rejected=$rejected", tag = "KickRealtime")
            }
        }
    }

    internal fun cancelPending() = queue.cancel()

    fun close() = unsubscribe(this)

    internal companion object {
        const val CAPACITY = 16_384
    }
}
