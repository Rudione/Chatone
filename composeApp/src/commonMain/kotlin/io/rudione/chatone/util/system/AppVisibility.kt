package io.rudione.chatone.util.system

import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

internal expect val appVisible: StateFlow<Boolean>

internal suspend fun awaitAppVisible() {
    if (!appVisible.value) appVisible.first { it }
}
