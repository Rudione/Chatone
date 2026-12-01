package io.rudione.chatone.presentation.laboratory.badges

import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.presentation.components.platform.PlatformMark
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.lab_badges_count
import chatone.composeapp.generated.resources.lab_badges_empty
import chatone.composeapp.generated.resources.lab_badges_failed
import chatone.composeapp.generated.resources.lab_badges_hint
import chatone.composeapp.generated.resources.lab_badges_source
import chatone.composeapp.generated.resources.lab_badges_title
import chatone.composeapp.generated.resources.retry
import io.rudione.chatone.domain.laboratory.badges.BadgeFilter
import io.rudione.chatone.icons.lucide.BadgeCheck
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.presentation.components.ChatoneChip
import io.rudione.chatone.presentation.components.rememberScopedViewModelStoreOwner
import io.rudione.chatone.presentation.components.workspace.EmptyState
import io.rudione.chatone.presentation.components.workspace.HeaderGlow
import io.rudione.chatone.presentation.components.workspace.SkeletonRows
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private val PageAccents = listOf(LabTeal, LabGold, LabMint, LabSky)
private val ContentMaxWidth = 760.dp

@Composable
internal fun LabBadgesPage(modifier: Modifier = Modifier) {
    val owner = rememberScopedViewModelStoreOwner()
    val viewModel: LabBadgesViewModel = koinViewModel(viewModelStoreOwner = owner)
    val state by viewModel.state.collectAsState()
    val send: (LabBadgesEvent) -> Unit = viewModel::sendEvent
    Box(modifier.fillMaxSize()) {
        HeaderGlow(pulseKey = state.all.size, accents = PageAccents, modifier = Modifier.fillMaxWidth().height(140.dp))
        Column(
            Modifier.fillMaxSize().widthIn(max = ContentMaxWidth).align(Alignment.TopCenter)
        ) {
            PageHeader(state)
            FilterRow(state, send)
            when {
                state.loading -> SkeletonRows(count = 6, modifier = Modifier.padding(12.dp))
                state.failed -> EmptyState(
                    icon = Lucide.BadgeCheck,
                    title = stringResource(Res.string.lab_badges_failed),
                    action = stringResource(Res.string.retry) to { send(LabBadgesEvent.Refresh) }
                )
                state.visible.isEmpty() -> EmptyState(icon = Lucide.BadgeCheck, title = stringResource(Res.string.lab_badges_empty))
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(state.visible, key = { it.key }, contentType = { "badge" }) { badge ->
                        LabBadgeCard(
                            badge = badge,
                            expanded = badge.key in state.expanded,
                            nowMs = state.nowMs,
                            onToggle = { send(LabBadgesEvent.Toggle(badge.key)) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PageHeader(state: LabBadgesState) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlatformMark(PlatformId.Twitch, size = 16.dp)
            Text(stringResource(Res.string.lab_badges_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
        }
        Text(stringResource(Res.string.lab_badges_hint), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        if (state.all.isNotEmpty()) {
            val total = state.counts[BadgeFilter.ALL] ?: 0
            Text(
                pluralStringResource(Res.plurals.lab_badges_count, total, total) + " · " + stringResource(Res.string.lab_badges_source),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun FilterRow(state: LabBadgesState, send: (LabBadgesEvent) -> Unit) {
    if (state.all.isEmpty()) return
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        BadgeFilter.entries.forEach { filter ->
            val count = state.counts[filter] ?: 0
            if (filter != BadgeFilter.ALL && count == 0) return@forEach
            ChatoneChip("${filterText(filter)} · $count", { send(LabBadgesEvent.SelectFilter(filter)) }, selected = state.filter == filter)
        }
    }
}
