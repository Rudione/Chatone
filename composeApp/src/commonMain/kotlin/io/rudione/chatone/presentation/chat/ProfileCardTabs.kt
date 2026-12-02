package io.rudione.chatone.presentation.chat

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.insights_tab_roles
import chatone.composeapp.generated.resources.profile_tab_dossier
import chatone.composeapp.generated.resources.profile_tab_history
import chatone.composeapp.generated.resources.profile_tab_messages
import io.rudione.chatone.presentation.components.expressive.ExpressiveTabSize
import io.rudione.chatone.presentation.components.expressive.ExpressiveTabs
import org.jetbrains.compose.resources.stringResource

internal enum class ProfileCardTab { Messages, Dossier, Roles, ModHistory }

@Composable
internal fun ProfileCardTabRow(
    selected: ProfileCardTab,
    onSelect: (ProfileCardTab) -> Unit,
    messagesCount: Int,
    historyCount: Int,
    showHistory: Boolean,
    compact: Boolean,
    trailingReserve: Dp = 0.dp,
    trailing: @Composable (inlineWidth: Dp?) -> Unit = {},
    below: @Composable (collapsed: Boolean) -> Unit = {}
) {
    val labels = ProfileTabLabels(
        messages = stringResource(Res.string.profile_tab_messages),
        dossier = stringResource(Res.string.profile_tab_dossier),
        roles = stringResource(Res.string.insights_tab_roles),
        history = stringResource(Res.string.profile_tab_history)
    )
    val tabs = if (showHistory) ProfileCardTabsWithHistory else ProfileCardTabsWithoutHistory
    val start = if (compact) 2.dp else 4.dp
    val end = if (compact) 3.dp else 6.dp
    SubcomposeLayout { constraints ->
        val startPx = start.roundToPx()
        val endPx = end.roundToPx()
        val rowWidth = (constraints.maxWidth - startPx - endPx).coerceAtLeast(0)
        val gapPx = TrailingGap.roundToPx()
        val reservePx = if (trailingReserve > 0.dp) trailingReserve.roundToPx() + gapPx else 0
        val loose = Constraints(maxWidth = (rowWidth - reservePx).coerceAtLeast(0), maxHeight = constraints.maxHeight)
        val tabsPlaceable = subcompose(TabSlot.Tabs) {
            ExpressiveTabs(
                tabs = tabs,
                selected = selected,
                onSelect = onSelect,
                label = { labels.of(it) },
                badge = { tab ->
                    when (tab) {
                        ProfileCardTab.Messages -> messagesCount
                        ProfileCardTab.ModHistory -> historyCount
                        else -> 0
                    }
                },
                fill = false,
                size = ExpressiveTabSize.Compact,
                divider = false
            )
        }.first().measure(loose)
        val remaining = (rowWidth - tabsPlaceable.width - gapPx).coerceAtLeast(0)
        val inlineWidth = remaining.toDp().takeIf { it >= InlineSearchMinRoom }
        val trailingPlaceable = subcompose(TabSlot.Trailing) { trailing(inlineWidth) }
            .firstOrNull()?.measure(Constraints(maxWidth = remaining, maxHeight = constraints.maxHeight))
        val rowHeight = maxOf(tabsPlaceable.height, trailingPlaceable?.height ?: 0)
        val belowPlaceable = subcompose(TabSlot.Below) { below(inlineWidth == null) }
            .firstOrNull()?.measure(Constraints(maxWidth = constraints.maxWidth, maxHeight = constraints.maxHeight))
        val height = rowHeight + (belowPlaceable?.height ?: 0)
        layout(constraints.maxWidth, height) {
            tabsPlaceable.place(startPx, (rowHeight - tabsPlaceable.height) / 2)
            trailingPlaceable?.place(
                constraints.maxWidth - endPx - trailingPlaceable.width,
                (rowHeight - trailingPlaceable.height) / 2
            )
            belowPlaceable?.place(0, rowHeight)
        }
    }
}

private class ProfileTabLabels(val messages: String, val dossier: String, val roles: String, val history: String) {
    fun of(tab: ProfileCardTab): String = when (tab) {
        ProfileCardTab.Messages -> messages
        ProfileCardTab.Dossier -> dossier
        ProfileCardTab.Roles -> roles
        ProfileCardTab.ModHistory -> history
    }
}

private enum class TabSlot { Tabs, Trailing, Below }

private val TrailingGap = 6.dp
internal val InlineSearchMinRoom = 200.dp
private val ProfileCardTabsWithHistory = ProfileCardTab.entries.toList()
private val ProfileCardTabsWithoutHistory = ProfileCardTab.entries.filter { it != ProfileCardTab.ModHistory }
