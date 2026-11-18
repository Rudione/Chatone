package io.rudione.chatone.presentation.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import io.rudione.chatone.presentation.rewardqueue.RewardQueueWindow
import io.rudione.chatone.presentation.unban.UnbanRequestsWindow

internal enum class ModWorkspace { UNBAN_REQUESTS, REWARD_QUEUE }

internal data class WorkspaceChannel(val channelId: String, val channelLogin: String)

@Stable
internal class ModWorkspaces {
    private val open = mutableStateMapOf<ModWorkspace, WorkspaceChannel>()

    val entries: Map<ModWorkspace, WorkspaceChannel> get() = open

    fun open(workspace: ModWorkspace, channelId: String, channelLogin: String) {
        if (channelId.isEmpty() || channelLogin.isEmpty()) return
        open[workspace] = WorkspaceChannel(channelId, channelLogin)
    }

    fun close(workspace: ModWorkspace) {
        open.remove(workspace)
    }
}

@Composable
internal fun rememberModWorkspaces(): ModWorkspaces = remember { ModWorkspaces() }

@Composable
internal fun ModWorkspaceWindows(workspaces: ModWorkspaces) {
    workspaces.entries.forEach { (workspace, channel) ->
        key(workspace) {
            when (workspace) {
                ModWorkspace.UNBAN_REQUESTS -> UnbanRequestsWindow(
                    channelId = channel.channelId,
                    channelLogin = channel.channelLogin,
                    onClose = { workspaces.close(workspace) }
                )
                ModWorkspace.REWARD_QUEUE -> RewardQueueWindow(
                    channelId = channel.channelId,
                    channelLogin = channel.channelLogin,
                    onClose = { workspaces.close(workspace) }
                )
            }
        }
    }
}
