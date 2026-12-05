package io.rudione.chatone.data.chat.core

import kotlin.math.ceil

data class GapWindow(val from: Long, val expected: Double, val version: Int) {
    val limit: Int
        get() = (ceil(expected * SAFETY_FACTOR).toInt() + HEADROOM).coerceIn(MIN_LIMIT, MAX_LIMIT)

    internal companion object {
        const val MIN_LIMIT = 100
        const val MAX_LIMIT = 800
        private const val SAFETY_FACTOR = 1.5
        private const val HEADROOM = 50
    }
}
