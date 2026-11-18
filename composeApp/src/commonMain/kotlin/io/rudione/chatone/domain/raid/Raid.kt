package io.rudione.chatone.domain.raid

enum class RaidPhase { COUNTDOWN, LAUNCHED, CANCELLED }

enum class RaidAccess { NONE, BROADCASTER, EDITOR }

enum class RaidAction { LAUNCH, CANCEL }

enum class RaidFailure { NO_ACCESS, SELF_RAID, NO_ACTIVE_RAID, TARGET_RESTRICTED, UNKNOWN }

class RaidException(val failure: RaidFailure, message: String?) : Exception(message)

data class RaidTarget(
    val id: String,
    val login: String,
    val displayName: String,
    val avatarUrl: String? = null
) {
    val label: String get() = displayName.ifBlank { login }

    fun isSameChannel(other: RaidTarget): Boolean =
        id == other.id || (login.isNotEmpty() && login.equals(other.login, ignoreCase = true))

    fun mergedWith(previous: RaidTarget): RaidTarget = copy(
        login = login.ifBlank { previous.login },
        displayName = displayName.ifBlank { previous.displayName },
        avatarUrl = avatarUrl ?: previous.avatarUrl
    )
}

data class RaidUpdate(
    val phase: RaidPhase,
    val raidId: String? = null,
    val target: RaidTarget? = null,
    val viewerCount: Int? = null,
    val countdownSeconds: Int? = null
)

data class ActiveRaid(
    val id: String?,
    val target: RaidTarget,
    val viewerCount: Int,
    val startedAtMs: Long,
    val endsAtMs: Long,
    val phase: RaidPhase = RaidPhase.COUNTDOWN,
    val pendingAction: RaidAction? = null,
    val finishedAtMs: Long? = null
) {
    val launchUnlocksAtMs: Long get() = startedAtMs + RaidLifecycle.LAUNCH_UNLOCK_MS
    val durationMs: Long get() = (endsAtMs - startedAtMs).coerceAtLeast(1L)
    val isCountingDown: Boolean get() = phase == RaidPhase.COUNTDOWN
    val lingerMs: Long get() = RaidLifecycle.lingerOf(phase)
}

object RaidLifecycle {
    const val DEFAULT_COUNTDOWN_SECONDS = 90
    const val LAUNCH_UNLOCK_MS = 10_000L
    const val SEND_GRACE_MS = 15_000L
    const val LAUNCHED_LINGER_MS = 4_000L
    const val CANCELLED_LINGER_MS = 2_500L
    private const val MIN_COUNTDOWN_SECONDS = 10
    private const val MAX_COUNTDOWN_SECONDS = 600

    fun reduce(current: ActiveRaid?, update: RaidUpdate, nowMs: Long): ActiveRaid? = when (update.phase) {
        RaidPhase.COUNTDOWN -> countdown(current, update, nowMs)
        RaidPhase.LAUNCHED, RaidPhase.CANCELLED -> finish(current, update, nowMs)
    }

    fun lingerOf(phase: RaidPhase): Long = when (phase) {
        RaidPhase.COUNTDOWN -> 0L
        RaidPhase.LAUNCHED -> LAUNCHED_LINGER_MS
        RaidPhase.CANCELLED -> CANCELLED_LINGER_MS
    }

    private fun isSameRaid(raid: ActiveRaid, update: RaidUpdate): Boolean = when {
        raid.id != null && update.raidId != null -> raid.id == update.raidId
        update.target != null -> raid.target.isSameChannel(update.target)
        else -> true
    }

    private fun countdown(current: ActiveRaid?, update: RaidUpdate, nowMs: Long): ActiveRaid? {
        val target = update.target ?: return current
        if (current != null && isSameRaid(current, update)) {
            if (!current.isCountingDown) return current
            return current.copy(
                id = current.id ?: update.raidId,
                target = target.mergedWith(current.target),
                viewerCount = update.viewerCount ?: current.viewerCount
            )
        }
        val seconds = (update.countdownSeconds ?: DEFAULT_COUNTDOWN_SECONDS)
            .coerceIn(MIN_COUNTDOWN_SECONDS, MAX_COUNTDOWN_SECONDS)
        return ActiveRaid(
            id = update.raidId,
            target = target,
            viewerCount = update.viewerCount ?: 0,
            startedAtMs = nowMs,
            endsAtMs = nowMs + seconds * 1_000L
        )
    }

    private fun finish(current: ActiveRaid?, update: RaidUpdate, nowMs: Long): ActiveRaid? {
        if (current == null || !current.isCountingDown || !isSameRaid(current, update)) return current
        return current.copy(phase = update.phase, pendingAction = null, finishedAtMs = nowMs)
    }
}
