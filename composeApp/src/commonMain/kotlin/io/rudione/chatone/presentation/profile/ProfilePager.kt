package io.rudione.chatone.presentation.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal fun ProfilePager(
    pager: PagerState,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
    page: LazyGridScope.(ProfileTab) -> Unit
) {
    val grids = rememberTabGrids()
    HorizontalPager(
        state = pager,
        key = { ProfileTab.entries[it] },
        verticalAlignment = Alignment.Top,
        modifier = modifier.fillMaxSize()
    ) { index ->
        val tab = ProfileTab.entries[index]
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            state = grids.getValue(tab),
            contentPadding = PaddingValues(start = GridGutter, end = GridGutter, top = 12.dp, bottom = 24.dp + bottomInset),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) { page(tab) }
    }
}

@Composable
private fun rememberTabGrids(): Map<ProfileTab, LazyGridState> =
    ProfileTab.entries.associateWith { rememberLazyGridState() }
