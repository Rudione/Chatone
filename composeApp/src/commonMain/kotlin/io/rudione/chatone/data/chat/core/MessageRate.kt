package io.rudione.chatone.data.chat.core

import kotlin.math.exp

internal class MessageRate(private val horizonMs: Double = DEFAULT_HORIZON_MS) {
    private var intensity = 0.0
    private var lastAt = NEVER

    fun record(at: Long) {
        if (lastAt != NEVER) intensity *= exp(-(at - lastAt).coerceAtLeast(0L) / horizonMs)
        intensity += 1.0 / horizonMs
        lastAt = at
    }

    fun expectedWithin(durationMs: Long): Double = intensity * durationMs.coerceAtLeast(0L)

    private companion object {
        const val DEFAULT_HORIZON_MS = 60_000.0
        const val NEVER = Long.MIN_VALUE
    }
}
