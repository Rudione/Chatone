package io.rudione.chatone.presentation.drops

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.drops_section_channel
import chatone.composeapp.generated.resources.drops_section_joined
import chatone.composeapp.generated.resources.drops_section_other
import io.rudione.chatone.presentation.chat.drops.DropGold
import io.rudione.chatone.presentation.chat.drops.DropMint
import io.rudione.chatone.presentation.components.workspace.panelEntrance
import org.jetbrains.compose.resources.stringResource

private val TwoPaneWidth = 720.dp
private val ChannelPaneMin = 340.dp
private val ChannelPaneMax = 440.dp
private const val CHANNEL_PANE_SHARE = 0.4f
private val SingleColumnMin = 330.dp
private val CatalogColumnMin = 270.dp
private val Gap = 10.dp
private const val ENTRANCE_LIMIT = 6

@Immutable
private class SectionTitles(val channel: String, val joined: String, val other: String, val neutral: Color)

@Composable
internal fun DropsContent(state: DropsState, send: (DropsEvent) -> Unit) {
    val titles = SectionTitles(
        channel = stringResource(Res.string.drops_section_channel),
        joined = stringResource(Res.string.drops_section_joined),
        other = stringResource(Res.string.drops_section_other),
        neutral = MaterialTheme.colorScheme.onSurfaceVariant
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth >= TwoPaneWidth && state.campaigns.isNotEmpty() && state.hasCatalog) {
            val pane = (maxWidth * CHANNEL_PANE_SHARE).coerceIn(ChannelPaneMin, ChannelPaneMax)
            TwoPane(state, titles, pane, send)
        } else {
            SinglePane(state, titles, send)
        }
    }
}

@Composable
private fun SinglePane(state: DropsState, titles: SectionTitles, send: (DropsEvent) -> Unit) {
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Adaptive(SingleColumnMin),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(Gap),
        verticalItemSpacing = Gap,
        modifier = Modifier.fillMaxSize()
    ) {
        section(DropSection.CHANNEL, state.campaigns, titles.channel.takeIf { state.hasCatalog }, titles.neutral, state, send, fullLine = true)
        catalogSections(state, titles, send)
    }
}

@Composable
private fun TwoPane(state: DropsState, titles: SectionTitles, pane: Dp, send: (DropsEvent) -> Unit) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(1),
            contentPadding = PaddingValues(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 24.dp),
            verticalItemSpacing = Gap,
            modifier = Modifier.width(pane).fillMaxHeight()
        ) {
            section(DropSection.CHANNEL, state.campaigns, titles.channel, titles.neutral, state, send, fullLine = true)
        }
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(CatalogColumnMin),
            contentPadding = PaddingValues(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(Gap),
            verticalItemSpacing = Gap,
            modifier = Modifier.weight(1f).fillMaxHeight()
        ) {
            catalogSections(state, titles, send)
        }
    }
}

private fun LazyStaggeredGridScope.catalogSections(state: DropsState, titles: SectionTitles, send: (DropsEvent) -> Unit) {
    section(DropSection.JOINED, state.catalog.joined, titles.joined, DropMint, state, send, fullLine = false)
    section(DropSection.OTHER, state.catalog.others, titles.other, DropGold, state, send, fullLine = false)
}

private fun LazyStaggeredGridScope.section(
    section: DropSection,
    views: List<DropCampaignView>,
    title: String?,
    accent: Color,
    state: DropsState,
    send: (DropsEvent) -> Unit,
    fullLine: Boolean
) {
    if (views.isEmpty()) return
    if (title != null) {
        item(key = "header:${section.name}", contentType = "header", span = StaggeredGridItemSpan.FullLine) {
            DropsSectionHeader(title, views.size, accent, Modifier.animateItem())
        }
    }
    itemsIndexed(
        views,
        key = { _, view -> "${section.name}:${view.campaign.id}" },
        contentType = { _, _ -> "campaign" },
        span = if (fullLine) { _, _ -> StaggeredGridItemSpan.FullLine } else null
    ) { index, view ->
        val entrance = if (index < ENTRANCE_LIMIT) Modifier.panelEntrance(index) else Modifier
        DropCampaignCard(
            view = view,
            nowMs = state.nowMs,
            claiming = state.claiming,
            onClaim = { send(DropsEvent.Claim(it)) },
            onToggle = { send(DropsEvent.Toggle(view.campaign.id)) },
            modifier = Modifier.animateItem().then(entrance)
        )
    }
}
