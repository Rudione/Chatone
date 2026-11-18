package io.rudione.chatone.presentation.unban

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.channel_page_ago
import chatone.composeapp.generated.resources.retry
import chatone.composeapp.generated.resources.unban_empty_pending
import chatone.composeapp.generated.resources.unban_empty_pending_hint
import chatone.composeapp.generated.resources.unban_empty_resolved
import chatone.composeapp.generated.resources.unban_error_load
import chatone.composeapp.generated.resources.unban_load_more
import chatone.composeapp.generated.resources.unban_new_badge
import io.rudione.chatone.domain.unban.UnbanFilter
import io.rudione.chatone.domain.unban.UnbanRequest
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.ShieldCheck
import io.rudione.chatone.presentation.chat.relativeAge
import io.rudione.chatone.presentation.components.ChatoneButton
import io.rudione.chatone.presentation.components.ChatoneButtonTone
import io.rudione.chatone.presentation.components.workspace.EmptyState
import io.rudione.chatone.presentation.components.workspace.FactPill
import io.rudione.chatone.presentation.components.workspace.SelectableCard
import io.rudione.chatone.presentation.components.workspace.SkeletonRows
import io.rudione.chatone.presentation.components.workspace.WorkspaceAvatar
import org.jetbrains.compose.resources.stringResource

private enum class ListMode { LOADING, ERROR, EMPTY, LIST }

@Composable
internal fun UnbanRequestList(
    state: UnbanRequestsState,
    onEvent: (UnbanRequestsEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val requests = state.visible
    val mode = when {
        requests.isNotEmpty() -> ListMode.LIST
        state.loading -> ListMode.LOADING
        state.failed -> ListMode.ERROR
        else -> ListMode.EMPTY
    }
    AnimatedContent(
        targetState = mode,
        transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(160)) },
        label = "unbanListMode",
        modifier = modifier
    ) { current ->
        when (current) {
            ListMode.LOADING -> SkeletonRows()
            ListMode.ERROR -> EmptyState(
                icon = Lucide.ShieldCheck,
                title = stringResource(Res.string.unban_error_load),
                action = stringResource(Res.string.retry) to { onEvent(UnbanRequestsEvent.Refresh) }
            )
            ListMode.EMPTY -> EmptyState(
                icon = Lucide.ShieldCheck,
                title = stringResource(if (state.filter == UnbanFilter.PENDING) Res.string.unban_empty_pending else Res.string.unban_empty_resolved),
                hint = if (state.filter == UnbanFilter.PENDING) stringResource(Res.string.unban_empty_pending_hint) else null
            )
            ListMode.LIST -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(requests, key = { it.id }, contentType = { "unban" }) { request ->
                    SelectableCard(
                        selected = state.detail?.requestId == request.id,
                        fresh = request.id in state.fresh,
                        onClick = { onEvent(UnbanRequestsEvent.Select(request.id)) },
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(260),
                            placementSpec = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold),
                            fadeOutSpec = tween(220)
                        )
                    ) {
                        UnbanRequestRow(request, fresh = request.id in state.fresh)
                    }
                }
                if (state.cursor != null && state.filter == UnbanFilter.PENDING) {
                    item(key = "more", contentType = "more") {
                        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                            if (state.loadingMore) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            else ChatoneButton(
                                text = stringResource(Res.string.unban_load_more),
                                onClick = { onEvent(UnbanRequestsEvent.LoadMore) },
                                tone = ChatoneButtonTone.Neutral
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnbanRequestRow(request: UnbanRequest, fresh: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val accent = scheme.primary
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        WorkspaceAvatar(request.avatarUrl, request.label, 42.dp, statusColor(request.status))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    request.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                AnimatedVisibility(
                    visible = fresh,
                    enter = scaleIn(spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium)) + fadeIn(),
                    exit = scaleOut(tween(200)) + fadeOut(tween(200))
                ) {
                    Text(
                        stringResource(Res.string.unban_new_badge),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onPrimary,
                        modifier = Modifier.padding(end = 6.dp).clip(RoundedCornerShape(50)).drawBehind { drawRect(accent) }
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                Text(
                    stringResource(Res.string.channel_page_ago, relativeAge(request.createdAtMs)),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            if (request.text.isNotBlank()) {
                Text(
                    request.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurface.copy(alpha = 0.82f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ResolutionStamp(request)
        }
    }
}

@Composable
internal fun ResolutionStamp(request: UnbanRequest) {
    val label = statusLabel(request.status)
    AnimatedVisibility(
        visible = label != null,
        enter = fadeIn(tween(220)) + scaleIn(spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium), initialScale = 0.8f),
        exit = fadeOut(tween(160))
    ) {
        val tint = statusColor(request.status)
        val text = listOfNotNull(label?.let { stringResource(it) }, request.resolverName).joinToString(" · ")
        FactPill(text = text, tint = tint, modifier = Modifier.padding(top = 3.dp))
    }
}
