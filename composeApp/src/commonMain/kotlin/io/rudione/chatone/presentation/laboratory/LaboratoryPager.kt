package io.rudione.chatone.presentation.laboratory

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.lab_badges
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
    PROFILE(Res.string.lab_profile),
    EXPERIMENTS(Res.string.lab_experiments)
}

@Composable
internal fun LaboratoryPager(content: @Composable (LabTab) -> Unit) {
    val tabs = LabTab.entries
    val pager = rememberPagerState(pageCount = { tabs.size })
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        ExpressiveTabs(
            tabs = tabs,
            selected = tabs[pager.currentPage.coerceIn(tabs.indices)],
            onSelect = { tab -> scope.launch { pager.animateScrollToPage(tab.ordinal) } },
            label = { tab -> stringResource(tab.label) },
            size = ExpressiveTabSize.Compact,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
        )
        HorizontalPager(state = pager, key = { it }, modifier = Modifier.weight(1f).fillMaxWidth()) { page -> content(tabs[page]) }
    }
}
