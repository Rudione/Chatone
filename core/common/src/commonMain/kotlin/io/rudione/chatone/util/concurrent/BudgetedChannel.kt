package io.rudione.chatone.util.concurrent

import kotlinx.atomicfu.atomic
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow

/** Non-blocking producers. Bound both the entry count and the caller's estimated payload cost. */
class BudgetedChannel<T : Any>(capacity: Int, private val budget: Long) {
    init { require(capacity > 0 && budget > 0) }

    private class Entry<T>(val value: T, val cost: Long)

    private val reserved = atomic(0L)
    private val channel = Channel<Entry<T>>(capacity, onUndeliveredElement = { release(it) })

    internal val pendingCost: Long get() = reserved.value

    private fun release(entry: Entry<T>): T {
        reserved.addAndGet(-entry.cost)
        return entry.value
    }

    fun trySend(value: T, cost: Long): Boolean {
        require(cost > 0)
        while (true) {
            val current = reserved.value
            if (cost > budget - current) return false
            if (reserved.compareAndSet(current, current + cost)) break
        }
        val entry = Entry(value, cost)
        if (channel.trySend(entry).isSuccess) return true
        // trySend failure does not invoke onUndeliveredElement.
        release(entry)
        return false
    }

    suspend fun receiveOrNull(): T? = channel.receiveCatching().getOrNull()?.let(::release)

    fun tryReceive(): T? = channel.tryReceive().getOrNull()?.let(::release)

    fun asFlow(): Flow<T> = channel.receiveAsFlow().map { release(it) }

    fun close() { channel.close() }
    fun cancel() { channel.cancel() }
}
