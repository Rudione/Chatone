package io.rudione.chatone.presentation.chat.components.tools

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import io.rudione.chatone.presentation.chat.components.TopBarPoints

@Immutable
internal class DockedTool(
    val key: String,
    val visible: Boolean,
    val content: @Composable (buttonSize: Dp, iconSize: Dp) -> Unit
)

@Immutable
internal data class ChatToolActions(
    val points: TopBarPoints,
    val onRefresh: () -> Unit,
    val onOpenPoints: () -> Unit
)

internal fun dockedChatTools(dock: ChatToolDock, actions: ChatToolActions): List<DockedTool> =
    listOf(
        DockedTool(REFRESH_KEY, dock.refresh) { button, icon ->
            ChatRefreshButton(buttonSize = button, iconSize = icon, onRefresh = actions.onRefresh)
        },
        DockedTool(POINTS_KEY, dock.points) { button, icon ->
            ChatPointsButton(
                points = actions.points,
                buttonSize = button,
                iconSize = icon,
                onOpen = actions.onOpenPoints
            )
        }
    )

private const val REFRESH_KEY = "refresh"
private const val POINTS_KEY = "points"
