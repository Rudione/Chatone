package io.rudione.chatone.domain.drops

import androidx.compose.runtime.Immutable

enum class DropRewardKind { BADGE, EMOTE, IN_GAME, OTHER }

@Immutable
data class DropReward(
    val id: String,
    val name: String,
    val imageUrl: String?,
    val kind: DropRewardKind
)

@Immutable
data class TimedDrop(
    val id: String,
    val name: String,
    val requiredMinutes: Int,
    val requiredSubs: Int,
    val startsAtMs: Long,
    val endsAtMs: Long,
    val rewards: List<DropReward>,
    val preconditionIds: List<String>
)

@Immutable
data class DropCampaign(
    val id: String,
    val name: String,
    val gameName: String?,
    val gameArtUrl: String?,
    val imageUrl: String?,
    val detailsUrl: String?,
    val accountLinkUrl: String?,
    val startsAtMs: Long,
    val endsAtMs: Long,
    val drops: List<TimedDrop>
)

@Immutable
data class DropProgress(
    val watchedMinutes: Int = 0,
    val subs: Int = 0,
    val claimed: Boolean = false,
    val instanceId: String? = null,
    val preconditionsMet: Boolean = true
)

enum class DropStage { UPCOMING, LOCKED, IN_PROGRESS, CLAIMABLE, CLAIMED, EXPIRED }

enum class DropGoal { WATCH, SUBSCRIBE, COLLECT }

@Immutable
data class DropStatus(
    val drop: TimedDrop,
    val stage: DropStage,
    val goal: DropGoal,
    val fraction: Float,
    val done: Int,
    val total: Int,
    val minutesLeft: Int
)

interface DropsLedger {
    val campaigns: List<DropCampaign>
    val progress: Map<String, DropProgress>
    val progressKnown: Boolean
}

@Immutable
data class DropsSnapshot(
    val channelId: String,
    override val campaigns: List<DropCampaign> = emptyList(),
    override val progress: Map<String, DropProgress> = emptyMap(),
    override val progressKnown: Boolean = false,
    val loadedAtMs: Long = 0L
) : DropsLedger

@Immutable
data class DropRewardEvent(
    val channelId: String,
    val dropId: String,
    val campaignName: String,
    val rewards: List<DropReward>,
    val ready: Boolean
)

enum class DropClaimFailure { NOT_READY, NEEDS_ACCOUNT_LINK, NO_ACCESS, NETWORK }

sealed interface DropClaimResult {
    data object Claimed : DropClaimResult
    data class Failed(val reason: DropClaimFailure) : DropClaimResult
}
