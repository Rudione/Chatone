package io.rudione.chatone.platform.kick.chat

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

internal class KickSendLimiter(private val nowMs: () -> Long) {
    private val lock = SynchronizedObject()
    private val windows = LinkedHashMap<String, ArrayDeque<Long>>()

    fun acquire(key: String, privileged: Boolean): Long? = synchronized(lock) {
        val now = nowMs()
        val sent = windows.remove(key) ?: ArrayDeque()
        windows[key] = sent
        if (windows.size > MAX_KEYS) windows.remove(windows.keys.first())
        while (sent.isNotEmpty() && now - sent.first() >= WINDOW_MS) sent.removeFirst()
        val burst = if (privileged) PRIVILEGED_BURST else BURST
        val gap = if (privileged) PRIVILEGED_GAP_MS else GAP_MS
        val last = sent.lastOrNull()
        when {
            last != null && now - last < gap -> gap - (now - last)
            sent.size >= burst -> WINDOW_MS - (now - sent.first())
            else -> {
                sent.addLast(now)
                null
            }
        }
    }

    private companion object {
        const val WINDOW_MS = 5_000L
        const val BURST = 5
        const val PRIVILEGED_BURST = 20
        const val GAP_MS = 100L
        const val PRIVILEGED_GAP_MS = 50L
        const val MAX_KEYS = 64
    }
}
