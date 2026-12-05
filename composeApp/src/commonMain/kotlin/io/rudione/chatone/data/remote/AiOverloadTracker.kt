package io.rudione.chatone.data.remote

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlin.time.Clock

class AiOverloadTracker(
    private val cooldownMs: Long = DEFAULT_COOLDOWN_MS,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) {
    private val lock = SynchronizedObject()
    private val coolingUntil = mutableMapOf<String, Long>()

    fun isCooling(endpoint: String, model: String): Boolean = synchronized(lock) {
        val key = keyOf(endpoint, model)
        val deadline = coolingUntil[key] ?: return false
        if (now() < deadline) return true
        coolingUntil.remove(key)
        false
    }

    fun markOverloaded(endpoint: String, model: String) {
        synchronized(lock) { coolingUntil[keyOf(endpoint, model)] = now() + cooldownMs }
    }

    private fun keyOf(endpoint: String, model: String) = "$endpoint|${model.lowercase()}"

    companion object {
        const val DEFAULT_COOLDOWN_MS = 5 * 60_000L
    }
}
