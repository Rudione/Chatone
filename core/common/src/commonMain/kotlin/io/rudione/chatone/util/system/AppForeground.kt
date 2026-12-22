package io.rudione.chatone.util.system

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

expect val appForeground: StateFlow<Boolean>

fun isAppInForeground(): Boolean = appForeground.value

suspend fun delayUntilForeground(millis: Long, foreground: StateFlow<Boolean> = appForeground) {
    delay(millis)
    foreground.first { it }
}
