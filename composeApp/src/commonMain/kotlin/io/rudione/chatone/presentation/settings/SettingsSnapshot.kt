package io.rudione.chatone.presentation.settings

import kotlinx.atomicfu.atomic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class SettingsSnapshot(scope: CoroutineScope) {
    private class Cached(val generation: Long, val state: SettingsState)

    private val generation = atomic(0L)
    private val entry = atomic<Cached?>(null)

    init {
        scope.launch { SettingsViewModel.changeBroadcast.collect { generation.incrementAndGet() } }
    }

    fun current(): SettingsState {
        val wanted = generation.value
        entry.value?.takeIf { it.generation == wanted }?.let { return it.state }
        return SettingsViewModel.loadInitialState().also { entry.value = Cached(wanted, it) }
    }
}
