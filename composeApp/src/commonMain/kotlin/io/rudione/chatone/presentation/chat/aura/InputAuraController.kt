package io.rudione.chatone.presentation.chat.aura

import io.rudione.chatone.presentation.chat.ChatState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Clock

enum class InputAuraKind(val durationMs: Long, val priority: Int) {
    MENTION(2_800L, 0),
    ROLE(4_200L, 1),
    GIFT(4_600L, 2),
    RAID(5_400L, 3)
}

data class InputAura(val kind: InputAuraKind, val startedAtMs: Long, val strength: Float)

internal class InputAuraController(
    private val scope: CoroutineScope,
    private val getState: () -> ChatState,
    private val update: ((ChatState) -> ChatState) -> Unit,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() }
) {
    private var clearJob: Job? = null

    fun trigger(kind: InputAuraKind, strength: Float = 1f) {
        val time = now()
        val current = getState().inputAura
        if (current != null && time - current.startedAtMs < current.kind.durationMs) {
            if (current.kind.priority > kind.priority) return
            if (current.kind == kind && time - current.startedAtMs < RETRIGGER_GAP_MS) return
        }
        val aura = InputAura(kind, time, strength.coerceIn(MIN_STRENGTH, 1f))
        update { it.copy(inputAura = aura) }
        clearJob?.cancel()
        clearJob = scope.launch {
            delay(kind.durationMs)
            update { if (it.inputAura == aura) it.copy(inputAura = null) else it }
        }
    }

    fun reset() {
        clearJob?.cancel()
        clearJob = null
    }

    companion object {
        private const val RETRIGGER_GAP_MS = 250L
        private const val MIN_STRENGTH = 0.35f

        fun raidStrength(viewers: Int): Float = when {
            viewers >= 1_000 -> 1f
            viewers >= 100 -> 0.85f
            viewers >= 10 -> 0.65f
            else -> 0.45f
        }
    }
}
