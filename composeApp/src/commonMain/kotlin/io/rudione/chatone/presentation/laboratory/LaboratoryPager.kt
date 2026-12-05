package io.rudione.chatone.presentation.laboratory

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.lab_badges
import chatone.composeapp.generated.resources.lab_downloads
import chatone.composeapp.generated.resources.lab_experiments
import chatone.composeapp.generated.resources.lab_overview
import chatone.composeapp.generated.resources.lab_profile
import io.rudione.chatone.presentation.components.expressive.ExpressiveTabSize
import io.rudione.chatone.presentation.components.expressive.ExpressiveTabs
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal enum class LabTab(val label: StringResource) {
    OVERVIEW(Res.string.lab_overview),
    BADGES(Res.string.lab_badges),
    DOWNLOADS(Res.string.lab_downloads),
    PROFILE(Res.string.lab_profile),
    EXPERIMENTS(Res.string.lab_experiments);

    companion object {
        fun available(downloadsSupported: Boolean): List<LabTab> =
            entries.filter { it != DOWNLOADS || downloadsSupported }
    }
}

private const val MAX_FILLED_TABS = 4

@Composable
internal fun LaboratoryPager(tabs: List<LabTab>, pager: PagerState, content: @Composable (LabTab) -> Unit) {
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        ExpressiveTabs(
            tabs = tabs,
            selected = tabs[pager.currentPage.coerceIn(tabs.indices)],
            onSelect = { tab -> scope.launch { pager.animateScrollToPage(tabs.indexOf(tab).coerceAtLeast(0)) } },
            label = { tab -> stringResource(tab.label) },
            size = ExpressiveTabSize.Compact,
            fill = tabs.size <= MAX_FILLED_TABS,
            accentOf = { it.glowPalette().first() },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
        )
        HorizontalPager(state = pager, key = { tabs[it] }, modifier = Modifier.weight(1f).fillMaxWidth()) { page -> content(tabs[page]) }
    }
}
