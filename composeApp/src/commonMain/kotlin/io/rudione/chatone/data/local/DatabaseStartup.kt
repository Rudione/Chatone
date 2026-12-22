package io.rudione.chatone.data.local

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class DatabaseStartup internal constructor(private val verify: suspend () -> Unit) {
    enum class State { Pending, Opening, Ready, Failed }

    private val current = MutableStateFlow(State.Pending)
    val state = current.asStateFlow()
    val isOpening: Boolean get() = current.value == State.Pending || current.value == State.Opening

    suspend fun open(): Boolean {
        val before = current.value
        if (before != State.Pending && before != State.Failed) return false
        if (!current.compareAndSet(before, State.Opening)) return false
        try {
            verify()
        } catch (cancelled: CancellationException) {
            current.value = State.Failed
            throw cancelled
        } catch (_: Exception) {
            current.value = State.Failed
            return false
        }
        current.value = State.Ready
        return true
    }
}
