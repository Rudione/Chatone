package io.rudione.chatone.presentation.chat.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalComposeUiApi::class)
class ChatHeaderLayoutTest {
    @Test
    fun longTitleLeavesRoomToSwipeToolsOutsideTheBackGestureArea() {
        // Half of a 360 dp screen, excluding the divider and horizontal padding.
        assertEquals(64, toolbarWidth(171, 140))
        assertEquals(64, toolbarWidth(141, 200))
        assertEquals(272, toolbarWidth(352, 80))
        assertEquals(32, toolbarWidth(64, 200))
    }

    @Test
    fun scrollingSideChatDoesNotCollapseTheTitle() {
        var title = -1
        val scene = ImageComposeScene(
            width = 171, height = 36, density = Density(1f),
            coroutineContext = StandardTestDispatcher()
        ) {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                Box(Modifier.reserveChatActions(30.dp)) {
                    Row {
                        Box(Modifier.reserveTrailingSpace(12.dp).width(210.dp)
                            .onSizeChanged { title = it.width })
                        Box(Modifier.width(12.dp))
                    }
                }
            }
        }
        try {
            scene.render(0L)
            assertEquals(210, title)
        } finally {
            scene.close()
        }
    }

    private fun toolbarWidth(available: Int, title: Int): Int {
        var measured = -1
        val scene = ImageComposeScene(
            width = available, height = 36, density = Density(1f),
            coroutineContext = StandardTestDispatcher()
        ) {
            Row(Modifier.fillMaxWidth()) {
                Box(Modifier.reserveChatActions(30.dp).width(title.dp))
                Row(Modifier.weight(1f).onSizeChanged { measured = it.width }
                    .horizontalScroll(rememberScrollState())) {
                    Box(Modifier.width(300.dp))
                }
            }
        }
        try {
            scene.render(0L)
            return measured
        } finally {
            scene.close()
        }
    }
}
