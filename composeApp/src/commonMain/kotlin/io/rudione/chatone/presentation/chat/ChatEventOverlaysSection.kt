package io.rudione.chatone.presentation.chat

import io.rudione.chatone.presentation.text.asString
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.event_label_pinned
import chatone.composeapp.generated.resources.event_label_poll
import chatone.composeapp.generated.resources.event_label_prediction
import chatone.composeapp.generated.resources.event_label_raid
import org.jetbrains.compose.resources.stringResource
import io.rudione.chatone.presentation.points.rememberWatchStreak
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.rudione.chatone.presentation.chat.components.ChannelPointsBitsSheet
import io.rudione.chatone.presentation.chat.points.PointsSheetExtras
import io.rudione.chatone.presentation.chat.components.PinnedMessageBar
import io.rudione.chatone.presentation.chat.components.RaidBanner
import io.rudione.chatone.presentation.components.DockHost
import io.rudione.chatone.presentation.components.insetBottom
import io.rudione.chatone.presentation.chat.drops.DropRewardPopupHost
import kotlin.time.Instant
import io.rudione.chatone.presentation.chat.components.EventBannerItem
import io.rudione.chatone.presentation.chat.components.PollBanner
import io.rudione.chatone.presentation.chat.components.PredictionBanner
import io.rudione.chatone.presentation.chat.components.UnifiedEventBanner
import io.rudione.chatone.presentation.window.DetachedToolWindow

@Composable
internal fun BoxScope.ChatEventOverlaysSection(
    state: ChatState,
    viewModel: ChatViewModel,
    showPinnedMessage: Boolean,
    scrollbarWidthDp: Int,
    dockHost: DockHost?,
    pointsExtras: PointsSheetExtras,
    bottomInsetPx: () -> Int
) {
    var predictionResolveDetached by remember { mutableStateOf(false) }
    fun isoToMs(iso: String?): Long? =
        iso?.let { runCatching { Instant.parse(it).toEpochMilliseconds() }.getOrNull() }
    val pollHidden = state.livePoll?.id in state.hiddenEventIds
    val predictionHidden = state.livePrediction?.id in state.hiddenEventIds

    val bannerItems = buildList {
        state.pinnedMessage?.takeIf { showPinnedMessage && !state.pinLocallyHidden }?.let { pinned ->
            add(
                EventBannerItem(
                    key = "pin",
                    label = stringResource(Res.string.event_label_pinned),
                    endsAtMs = state.pinEndsAtMs,
                    totalDurationMs = null,
                    summary = pinned.displayName
                ) {
                    PinnedMessageBar(
                        message = pinned,
                        canUnpin = state.twitchModTools,
                        pinnedByName = state.pinnedByName,
                        pinnedByBadges = state.pinnedByBadges,
                        pinnedByUser = state.pinnedByUser,
                        onUnpin = { viewModel.sendEvent(ChatEvent.OnUnpinMessage) },
                        onHide = { viewModel.sendEvent(ChatEvent.OnHideEventBanner("pin")) })
                }
            )
        }
        state.livePoll?.takeIf { !pollHidden }?.let { poll ->
            val ends = isoToMs(poll.startedAt)?.plus(poll.duration * 1000L)
            add(
                EventBannerItem(
                    key = "poll",
                    label = stringResource(Res.string.event_label_poll),
                    endsAtMs = ends?.takeIf { poll.status == "ACTIVE" },
                    totalDurationMs = poll.duration * 1000L,
                    summary = poll.title,
                    countdownInContent = true
                ) {
                    PollBanner(
                        poll = poll,
                        onVote = { choiceId ->
                            viewModel.sendEvent(ChatEvent.OnVotePoll(poll.id, choiceId))
                        },
                        onHide = { viewModel.sendEvent(ChatEvent.OnHideEventBanner("poll")) }
                    )
                }
            )
        }
        state.livePrediction?.takeIf { !predictionHidden }?.let { pred ->
            val ends = isoToMs(pred.createdAt)?.plus(pred.predictionWindow * 1000L)
            add(
                EventBannerItem(
                    key = "prediction",
                    label = stringResource(Res.string.event_label_prediction),
                    endsAtMs = ends?.takeIf { pred.status == "ACTIVE" },
                    totalDurationMs = pred.predictionWindow * 1000L,
                    summary = pred.title,
                    countdownInContent = true
                ) {
                    PredictionBanner(
                        prediction = pred,
                        canModerate = state.twitchModTools,
                        actionPending = state.predictionActionPending,
                        onLock = { viewModel.sendEvent(ChatEvent.OnLockPrediction(pred.id)) },
                        onCancel = { viewModel.sendEvent(ChatEvent.OnCancelPrediction(pred.id)) },
                        onResolve = { viewModel.sendEvent(ChatEvent.OnOpenPredictionCreation) },
                        pointsBalance = state.pointsBalance,
                        onPredict = { outcomeId, points ->
                            viewModel.sendEvent(ChatEvent.OnPlacePrediction(pred.id, outcomeId, points))
                        },
                        onHide = { viewModel.sendEvent(ChatEvent.OnHideEventBanner("prediction")) },
                        collapsed = pred.id in state.collapsedEventIds,
                        onToggleCollapsed = { viewModel.sendEvent(ChatEvent.OnToggleEventCollapsed("prediction")) }
                    )
                }
            )
        }
        state.raid?.let { raid ->
            add(
                EventBannerItem(
                    key = "raid",
                    label = stringResource(Res.string.event_label_raid),
                    endsAtMs = raid.endsAtMs.takeIf { raid.isCountingDown },
                    totalDurationMs = raid.durationMs,
                    summary = raid.target.label,
                    countdownInContent = true
                ) {
                    RaidBanner(
                        raid = raid,
                        canControl = state.canControlRaid,
                        onLaunchNow = { viewModel.sendEvent(ChatEvent.OnRaidNow) },
                        onCancel = { viewModel.sendEvent(ChatEvent.OnCancelRaid) }
                    )
                }
            )
        }
    }
    val bannerEndInset = (scrollbarWidthDp + 10).dp
    if (bannerItems.isNotEmpty()) {
        UnifiedEventBanner(
            items = bannerItems,
            horizontalInset = bannerEndInset,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .zIndex(5f)
                .padding(top = 6.dp)
        )
    }

    if (state.showPollCreation) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .zIndex(6f)
                .padding(top = 6.dp)
        ) {
            PollCreationPanel(
                history = state.recentPolls.map { Triple(it.title, it.choices, it.durationSeconds) },
                onSubmit = { title, choices, durationSeconds ->
                    viewModel.sendEvent(ChatEvent.OnCreatePoll(title, choices, durationSeconds))
                },
                onClose = { viewModel.sendEvent(ChatEvent.OnClosePollCreation) }
            )
        }
    }

    val resolvablePrediction = state.livePrediction
        ?.takeIf { it.status == "ACTIVE" || it.status == "LOCKED" }

    if (state.showPredictionCreation) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .zIndex(6f)
                .padding(top = 6.dp)
        ) {
            if (resolvablePrediction != null) {
                if (!predictionResolveDetached) {
                    PredictionResolvePanel(
                        prediction = resolvablePrediction,
                        canDetach = true,
                        onDetach = { predictionResolveDetached = true },
                        onLock = {
                            viewModel.sendEvent(ChatEvent.OnLockPrediction(resolvablePrediction.id))
                        },
                        onResolve = { outcomeId ->
                            viewModel.sendEvent(
                                ChatEvent.OnResolvePrediction(resolvablePrediction.id, outcomeId)
                            )
                            viewModel.sendEvent(ChatEvent.OnClosePredictionCreation)
                        },
                        onClose = { viewModel.sendEvent(ChatEvent.OnClosePredictionCreation) }
                    )
                }
            } else {
                PredictionCreationPanel(
                    history = state.recentPredictions.map { Triple(it.title, it.outcomes, it.windowSeconds) },
                    onSubmit = { title, outcomes, windowSeconds ->
                        viewModel.sendEvent(ChatEvent.OnCreatePrediction(title, outcomes, windowSeconds))
                    },
                    onClose = { viewModel.sendEvent(ChatEvent.OnClosePredictionCreation) }
                )
            }
        }
    }

    val resolvePanelAvailable = state.showPredictionCreation && resolvablePrediction != null
    LaunchedEffect(resolvePanelAvailable) {
        if (!resolvePanelAvailable) predictionResolveDetached = false
    }
    if (predictionResolveDetached && resolvablePrediction != null) {
        DetachedToolWindow(
            windowId = "prediction-resolve",
            title = "Chatone — ${resolvablePrediction.title}",
            defaultWidth = 460.dp,
            defaultHeight = 400.dp,
            onClose = { predictionResolveDetached = false }
        ) {
            PredictionResolvePanel(
                prediction = resolvablePrediction,
                canDetach = false,
                onDetach = {},
                onLock = {
                    viewModel.sendEvent(ChatEvent.OnLockPrediction(resolvablePrediction.id))
                },
                onResolve = { outcomeId ->
                    viewModel.sendEvent(
                        ChatEvent.OnResolvePrediction(resolvablePrediction.id, outcomeId)
                    )
                    predictionResolveDetached = false
                    viewModel.sendEvent(ChatEvent.OnClosePredictionCreation)
                },
                onClose = {
                    predictionResolveDetached = false
                    viewModel.sendEvent(ChatEvent.OnClosePredictionCreation)
                }
            )
        }
    }

    DropRewardPopupHost(
        notice = state.dropNotice,
        bottomInsetPx = bottomInsetPx,
        onClaim = { dropId -> viewModel.sendEvent(ChatEvent.OnClaimDrop(dropId)) },
        onDismiss = { viewModel.sendEvent(ChatEvent.OnDropPopupDismissed) }
    )

    if (state.showPointsBitsPanel && dockHost == null) {
        ChatSpillRequest(key = "points")
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(7f)
                .insetBottom(bottomInsetPx)
        ) {
            ChannelPointsBitsSheet(
                balance = state.pointsBalance,
                pointsIconUrl = state.pointsIconUrl,
                bitsCount = 0L,
                rewards = state.channelRewards,
                isLoading = state.pointsBitsLoading,
                error = state.pointsBitsError?.asString(),
                onRedeem = { reward, text ->
                    viewModel.sendEvent(ChatEvent.OnRedeemReward(reward, text))
                },
                onClose = { viewModel.sendEvent(ChatEvent.OnClosePointsBitsPanel) },
                streak = rememberWatchStreak(state.channelLogin).value,
                extras = pointsExtras
            )
        }
    }
}
