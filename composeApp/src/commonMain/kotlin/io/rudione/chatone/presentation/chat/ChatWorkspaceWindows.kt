package io.rudione.chatone.presentation.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import io.rudione.chatone.presentation.drops.DropsWindow
import io.rudione.chatone.presentation.rewardqueue.RewardQueueWindow
import io.rudione.chatone.presentation.unban.UnbanRequestsWindow

internal enum class ChatWorkspace { UNBAN_REQUESTS, REWARD_QUEUE, DROPS }

internal data class WorkspaceChannel(val channelId: String, val channelLogin: String)

@Stable
internal class ChatWorkspaces {
    private val open = mutableStateMapOf<ChatWorkspace, WorkspaceChannel>()

    val entries: Map<ChatWorkspace, WorkspaceChannel> get() = open

    fun open(workspace: ChatWorkspace, channelId: String, channelLogin: String) {
        if (channelId.isEmpty() || channelLogin.isEmpty()) return
        open[workspace] = WorkspaceChannel(channelId, channelLogin)
    }

    fun close(workspace: ChatWorkspace) {
        open.remove(workspace)
    }
}

@Composable
internal fun rememberChatWorkspaces(): ChatWorkspaces = remember { ChatWorkspaces() }

@Composable
internal fun ChatWorkspaceWindows(workspaces: ChatWorkspaces) {
    workspaces.entries.forEach { (workspace, channel) ->
        key(workspace) {
            when (workspace) {
                ChatWorkspace.UNBAN_REQUESTS -> UnbanRequestsWindow(
                    channelId = channel.channelId,
                    channelLogin = channel.channelLogin,
                    onClose = { workspaces.close(workspace) }
                )
                ChatWorkspace.REWARD_QUEUE -> RewardQueueWindow(
                    channelId = channel.channelId,
                    channelLogin = channel.channelLogin,
                    onClose = { workspaces.close(workspace) }
                )
                ChatWorkspace.DROPS -> DropsWindow(
                    channelId = channel.channelId,
                    channelLogin = channel.channelLogin,
                    onClose = { workspaces.close(workspace) }
                )
            }
        }
    }
}
