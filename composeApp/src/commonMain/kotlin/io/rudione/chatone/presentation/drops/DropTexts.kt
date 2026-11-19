package io.rudione.chatone.presentation.drops

import androidx.compose.runtime.Composable
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.drops_claimed
import chatone.composeapp.generated.resources.drops_collect_progress
import chatone.composeapp.generated.resources.drops_expired
import chatone.composeapp.generated.resources.drops_kind_badge
import chatone.composeapp.generated.resources.drops_kind_emote
import chatone.composeapp.generated.resources.drops_kind_game
import chatone.composeapp.generated.resources.drops_locked
import chatone.composeapp.generated.resources.drops_ready
import chatone.composeapp.generated.resources.drops_subs_progress
import chatone.composeapp.generated.resources.drops_upcoming
import chatone.composeapp.generated.resources.drops_watch_left
import chatone.composeapp.generated.resources.drops_watch_total
import io.rudione.chatone.domain.drops.DropGoal
import io.rudione.chatone.domain.drops.DropRewardKind
import io.rudione.chatone.domain.drops.DropStage
import io.rudione.chatone.domain.drops.DropStatus
import io.rudione.chatone.presentation.text.minutesLabel
import io.rudione.chatone.presentation.text.shortDateTime
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun dropRequirement(status: DropStatus, progressKnown: Boolean): String = when (status.stage) {
    DropStage.CLAIMED -> stringResource(Res.string.drops_claimed)
    DropStage.CLAIMABLE -> stringResource(Res.string.drops_ready)
    DropStage.EXPIRED -> stringResource(Res.string.drops_expired)
    DropStage.UPCOMING -> stringResource(Res.string.drops_upcoming, shortDateTime(status.drop.startsAtMs))
    DropStage.LOCKED -> if (status.goal == DropGoal.COLLECT) {
        stringResource(Res.string.drops_collect_progress, status.done, status.total)
    } else stringResource(Res.string.drops_locked)
    DropStage.IN_PROGRESS -> when (status.goal) {
        DropGoal.WATCH -> if (progressKnown && status.done > 0) {
            stringResource(Res.string.drops_watch_left, minutesLabel(status.minutesLeft))
        } else stringResource(Res.string.drops_watch_total, minutesLabel(status.total))
        DropGoal.SUBSCRIBE -> stringResource(Res.string.drops_subs_progress, status.done, status.total)
        DropGoal.COLLECT -> stringResource(Res.string.drops_collect_progress, status.done, status.total)
    }
}

@Composable
internal fun rewardKindLabel(kind: DropRewardKind): String? = when (kind) {
    DropRewardKind.BADGE -> stringResource(Res.string.drops_kind_badge)
    DropRewardKind.EMOTE -> stringResource(Res.string.drops_kind_emote)
    DropRewardKind.IN_GAME -> stringResource(Res.string.drops_kind_game)
    DropRewardKind.OTHER -> null
}
