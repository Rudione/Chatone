package io.rudione.chatone.domain.drops

object DropsLogic {

    fun goalOf(drop: TimedDrop): DropGoal = when {
        drop.requiredSubs > 0 -> DropGoal.SUBSCRIBE
        drop.requiredMinutes <= 0 && drop.preconditionIds.isNotEmpty() -> DropGoal.COLLECT
        else -> DropGoal.WATCH
    }

    fun status(drop: TimedDrop, ledger: DropsLedger, nowMs: Long): DropStatus {
        val progress = ledger.progress[drop.id]
        val goal = goalOf(drop)
        val watched = progress?.watchedMinutes ?: 0
        val subs = progress?.subs ?: 0
        val collected = drop.preconditionIds.count { ledger.progress[it]?.claimed == true }
        val stage = when {
            progress?.claimed == true -> DropStage.CLAIMED
            drop.endsAtMs in 1 until nowMs -> DropStage.EXPIRED
            drop.startsAtMs > nowMs -> DropStage.UPCOMING
            progress?.instanceId != null -> DropStage.CLAIMABLE
            locked(drop, progress, ledger) -> DropStage.LOCKED
            else -> DropStage.IN_PROGRESS
        }
        val fraction = when (stage) {
            DropStage.CLAIMED, DropStage.CLAIMABLE -> 1f
            else -> when (goal) {
                DropGoal.WATCH -> ratio(watched, drop.requiredMinutes)
                DropGoal.SUBSCRIBE -> ratio(subs, drop.requiredSubs)
                DropGoal.COLLECT -> ratio(collected, drop.preconditionIds.size)
            }
        }
        val (done, total) = when (goal) {
            DropGoal.WATCH -> watched to drop.requiredMinutes
            DropGoal.SUBSCRIBE -> subs to drop.requiredSubs
            DropGoal.COLLECT -> collected to drop.preconditionIds.size
        }
        return DropStatus(
            drop = drop,
            stage = stage,
            goal = goal,
            fraction = fraction,
            done = if (total > 0) done.coerceAtMost(total) else done,
            total = total,
            minutesLeft = (drop.requiredMinutes - watched).coerceAtLeast(0)
        )
    }

    fun isRunning(campaign: DropCampaign, nowMs: Long): Boolean =
        campaign.endsAtMs <= 0 || campaign.endsAtMs > nowMs

    fun activeCampaigns(ledger: DropsLedger, nowMs: Long): List<DropCampaign> =
        ledger.campaigns.filter { campaign -> campaign.drops.isNotEmpty() && isRunning(campaign, nowMs) }

    fun availableCount(ledger: DropsLedger, nowMs: Long): Int =
        activeCampaigns(ledger, nowMs).sumOf { campaign ->
            campaign.drops.count { drop ->
                val stage = status(drop, ledger, nowMs).stage
                stage != DropStage.CLAIMED && stage != DropStage.EXPIRED
            }
        }

    fun claimable(ledger: DropsLedger, nowMs: Long): List<Pair<DropCampaign, TimedDrop>> =
        activeCampaigns(ledger, nowMs).flatMap { campaign ->
            campaign.drops.filter { status(it, ledger, nowMs).stage == DropStage.CLAIMABLE }.map { campaign to it }
        }

    fun focus(ledger: DropsLedger, nowMs: Long): DropStatus? =
        activeCampaigns(ledger, nowMs)
            .flatMap { campaign -> campaign.drops.map { status(it, ledger, nowMs) } }
            .filter { it.stage == DropStage.CLAIMABLE || it.stage == DropStage.IN_PROGRESS }
            .sortedWith(compareByDescending<DropStatus> { it.stage == DropStage.CLAIMABLE }.thenByDescending { it.fraction })
            .firstOrNull()

    fun campaignOf(ledger: DropsLedger, dropId: String): DropCampaign? =
        ledger.campaigns.firstOrNull { campaign -> campaign.drops.any { it.id == dropId } }

    fun withProgress(snapshot: DropsSnapshot, progress: Map<String, DropProgress>): DropsSnapshot =
        snapshot.copy(progress = snapshot.progress + progress, progressKnown = true)

    fun withWatchedMinutes(snapshot: DropsSnapshot, dropId: String, minutes: Int): DropsSnapshot =
        watchedEntry(snapshot, dropId, minutes)?.let { snapshot.copy(progress = snapshot.progress + (dropId to it)) } ?: snapshot

    fun withClaimable(snapshot: DropsSnapshot, dropId: String, instanceId: String): DropsSnapshot =
        claimableEntry(snapshot, dropId, instanceId)?.let { snapshot.copy(progress = snapshot.progress + (dropId to it)) } ?: snapshot

    fun withClaimed(snapshot: DropsSnapshot, dropId: String): DropsSnapshot =
        claimedEntry(snapshot, dropId)?.let { snapshot.copy(progress = snapshot.progress + (dropId to it)) } ?: snapshot

    fun watchedEntry(ledger: DropsLedger, dropId: String, minutes: Int): DropProgress? {
        if (campaignOf(ledger, dropId) == null) return null
        val current = ledger.progress[dropId] ?: DropProgress()
        if (current.claimed || current.watchedMinutes == minutes) return null
        return current.copy(watchedMinutes = minutes.coerceAtLeast(0))
    }

    fun claimableEntry(ledger: DropsLedger, dropId: String, instanceId: String): DropProgress? {
        if (campaignOf(ledger, dropId) == null || instanceId.isBlank()) return null
        val current = ledger.progress[dropId] ?: DropProgress()
        if (current.claimed || current.instanceId == instanceId) return null
        return current.copy(instanceId = instanceId)
    }

    fun claimedEntry(ledger: DropsLedger, dropId: String): DropProgress? {
        val current = ledger.progress[dropId] ?: return null
        if (current.claimed) return null
        return current.copy(claimed = true, instanceId = null)
    }

    fun newlyClaimed(before: DropsSnapshot, after: DropsSnapshot): List<String> =
        after.progress.filter { (id, progress) -> progress.claimed && before.progress[id]?.claimed == false }.keys.toList()

    private fun locked(drop: TimedDrop, progress: DropProgress?, ledger: DropsLedger): Boolean {
        if (progress?.preconditionsMet == false) return true
        if (!ledger.progressKnown) return false
        return drop.preconditionIds.any { ledger.progress[it]?.claimed != true }
    }

    private fun ratio(done: Int, total: Int): Float =
        if (total <= 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)
}
