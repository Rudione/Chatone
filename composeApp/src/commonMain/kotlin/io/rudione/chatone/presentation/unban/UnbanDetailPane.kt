package io.rudione.chatone.presentation.unban

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.back
import chatone.composeapp.generated.resources.channel_page_ago
import chatone.composeapp.generated.resources.unban_account_age
import chatone.composeapp.generated.resources.unban_ban_expires
import chatone.composeapp.generated.resources.unban_ban_reason_none
import chatone.composeapp.generated.resources.unban_ban_title
import chatone.composeapp.generated.resources.unban_banned_by
import chatone.composeapp.generated.resources.unban_bans
import chatone.composeapp.generated.resources.unban_following_for
import chatone.composeapp.generated.resources.unban_gifted_by
import chatone.composeapp.generated.resources.unban_not_following
import chatone.composeapp.generated.resources.unban_not_subscribed
import chatone.composeapp.generated.resources.unban_pick_request
import chatone.composeapp.generated.resources.unban_section_request
import chatone.composeapp.generated.resources.unban_sub_months
import chatone.composeapp.generated.resources.unban_sub_tier
import chatone.composeapp.generated.resources.unban_tab_comments
import chatone.composeapp.generated.resources.unban_tab_messages
import chatone.composeapp.generated.resources.unban_timeouts
import io.rudione.chatone.domain.unban.BanRecord
import io.rudione.chatone.domain.unban.UnbanRequest
import io.rudione.chatone.domain.unban.UnbanRequestContext
import io.rudione.chatone.icons.lucide.ArrowLeft
import io.rudione.chatone.icons.lucide.Ban
import io.rudione.chatone.icons.lucide.CalendarDays
import io.rudione.chatone.icons.lucide.Gift
import io.rudione.chatone.icons.lucide.Heart
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.MessageSquareText
import io.rudione.chatone.icons.lucide.Star
import io.rudione.chatone.icons.lucide.Timer
import io.rudione.chatone.presentation.chat.formatDate
import io.rudione.chatone.presentation.chat.relativeAge
import io.rudione.chatone.presentation.components.ChatoneIconButton
import io.rudione.chatone.presentation.components.expressive.ExpressiveTabSize
import io.rudione.chatone.presentation.components.expressive.ExpressiveTabs
import io.rudione.chatone.presentation.components.expressive.ScallopBadge
import io.rudione.chatone.presentation.components.workspace.FactPill
import io.rudione.chatone.presentation.components.workspace.SkeletonBlock
import io.rudione.chatone.presentation.components.workspace.WorkspaceAvatar
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun UnbanDetailPane(state: UnbanRequestsState, onEvent: (UnbanRequestsEvent) -> Unit, showBack: Boolean) {
    val detail = state.detail
    val request = state.selected
    if (detail == null || request == null) {
        DetailPlaceholder()
        return
    }
    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val infoLimit = maxHeight * INFO_SHARE
            Column(Modifier.fillMaxSize()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = infoLimit)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DetailHero(request, showBack, onBack = { onEvent(UnbanRequestsEvent.CloseDetail) })
                    ContextFacts(detail.context)
                    detail.context?.ban?.let { BanCard(it) }
                    if (request.text.isNotBlank()) RequestQuote(request.text)
                }
                ExpressiveTabs(
                    tabs = UnbanDetailTab.entries,
                    selected = detail.tab,
                    onSelect = { onEvent(UnbanRequestsEvent.SelectTab(it)) },
                    label = {
                        when (it) {
                            UnbanDetailTab.MESSAGES -> stringResource(Res.string.unban_tab_messages)
                            UnbanDetailTab.COMMENTS -> stringResource(Res.string.unban_tab_comments)
                        }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp),
                    size = ExpressiveTabSize.Compact,
                    badge = { if (it == UnbanDetailTab.COMMENTS) detail.comments.items.size else 0 },
                    fill = false
                )
                AnimatedContent(
                    targetState = detail.tab,
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
                    label = "unbanDetailTab",
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) { tab ->
                    when (tab) {
                        UnbanDetailTab.MESSAGES -> UnbanMessageFeed(
                            request = request,
                            context = detail.context,
                            history = detail.messages,
                            channelLogin = state.channelLogin,
                            onEvent = onEvent,
                            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp)
                        )
                        UnbanDetailTab.COMMENTS -> UnbanComments(detail, onEvent, Modifier.fillMaxSize())
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = !request.status.isResolved,
            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically(tween(260)) + fadeOut(tween(200))
        ) {
            UnbanDecisionBar(
                request = request,
                note = detail.note,
                resolving = state.resolving[request.id],
                onEvent = onEvent
            )
        }
    }
}

private const val INFO_SHARE = 0.48f

@Composable
private fun DetailPlaceholder() {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        ScallopBadge(icon = Lucide.MessageSquareText, size = 72.dp, animated = false)
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(Res.string.unban_pick_request),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DetailHero(request: UnbanRequest, showBack: Boolean, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (showBack) {
            ChatoneIconButton(onClick = onBack, modifier = Modifier.size(32.dp)) {
                Icon(Lucide.ArrowLeft, stringResource(Res.string.back), Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurface)
            }
        }
        WorkspaceAvatar(request.avatarUrl, request.label, 58.dp, statusColor(request.status))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                request.label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "@${request.userLogin} · " + stringResource(Res.string.channel_page_ago, relativeAge(request.createdAtMs)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            ResolutionStamp(request)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContextFacts(context: UnbanRequestContext?) {
    AnimatedContent(
        targetState = context,
        contentKey = { it != null },
        transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(140)) },
        label = "unbanFacts"
    ) { facts ->
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (facts == null) {
                repeat(4) { SkeletonBlock(width = (84 + it * 14).dp, height = 26.dp, modifier = Modifier.clip(RoundedCornerShape(50))) }
                return@FlowRow
            }
            val scheme = MaterialTheme.colorScheme
            facts.accountCreatedAtMs?.let {
                FactPill(stringResource(Res.string.unban_account_age, relativeAge(it)), scheme.secondary, Lucide.CalendarDays)
            }
            val followed = facts.followedAtMs
            FactPill(
                if (followed != null) stringResource(Res.string.unban_following_for, relativeAge(followed)) else stringResource(Res.string.unban_not_following),
                if (followed != null) Color(0xFFFF6FAE) else scheme.outline,
                Lucide.Heart
            )
            val tier = facts.subscriptionTier
            FactPill(
                when {
                    tier == null -> stringResource(Res.string.unban_not_subscribed)
                    facts.subscribedMonths != null -> stringResource(Res.string.unban_sub_tier, tier) + " · " +
                        pluralStringResource(Res.plurals.unban_sub_months, facts.subscribedMonths, facts.subscribedMonths)
                    else -> stringResource(Res.string.unban_sub_tier, tier)
                },
                if (tier != null) scheme.primary else scheme.outline,
                Lucide.Star
            )
            facts.giftedBy?.let { FactPill(stringResource(Res.string.unban_gifted_by, it), Color(0xFFFFC24B), Lucide.Gift) }
            facts.banCount?.takeIf { it > 0 }?.let {
                FactPill(pluralStringResource(Res.plurals.unban_bans, it, it), scheme.error, Lucide.Ban)
            }
            facts.timeoutCount?.takeIf { it > 0 }?.let {
                FactPill(pluralStringResource(Res.plurals.unban_timeouts, it, it), Color(0xFFFFA726), Lucide.Timer)
            }
        }
    }
}

@Composable
private fun BanCard(ban: BanRecord) {
    val error = MaterialTheme.colorScheme.error
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(error.copy(alpha = 0.08f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Lucide.Ban, null, Modifier.size(14.dp), tint = error)
            Text(stringResource(Res.string.unban_ban_title), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = error)
            val meta = listOfNotNull(
                ban.moderatorName?.let { stringResource(Res.string.unban_banned_by, it) },
                ban.bannedAtMs?.let(::formatDate),
                ban.expiresAtMs?.let { stringResource(Res.string.unban_ban_expires, stamp(it)) }
            ).joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Text(
            ban.reason ?: stringResource(Res.string.unban_ban_reason_none),
            style = MaterialTheme.typography.bodySmall,
            color = if (ban.reason != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RequestQuote(text: String) {
    val primary = MaterialTheme.colorScheme.primary
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(14.dp))
            .background(primary.copy(alpha = 0.08f))
    ) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(primary))
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Lucide.MessageSquareText, null, Modifier.size(14.dp), tint = primary)
                Text(stringResource(Res.string.unban_section_request), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = primary)
            }
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

internal fun stamp(epochMs: Long): String {
    val time = Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(TimeZone.currentSystemDefault())
    val day = time.day.toString().padStart(2, '0')
    val month = (time.month.ordinal + 1).toString().padStart(2, '0')
    val hour = time.hour.toString().padStart(2, '0')
    val minute = time.minute.toString().padStart(2, '0')
    return "$day.$month $hour:$minute"
}
