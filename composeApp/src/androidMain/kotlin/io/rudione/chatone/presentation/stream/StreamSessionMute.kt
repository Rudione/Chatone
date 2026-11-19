package io.rudione.chatone.presentation.stream

import android.os.Bundle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.player_mute
import chatone.composeapp.generated.resources.player_unmute
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString

internal class StreamMuteLabels(val mute: String, val unmute: String) {
    companion object {
        fun load(): StreamMuteLabels = runBlocking {
            StreamMuteLabels(getString(Res.string.player_mute), getString(Res.string.player_unmute))
        }
    }
}

@UnstableApi
internal object StreamSessionMute {
    private const val ACTION = "io.rudione.chatone.stream.TOGGLE_MUTE"

    val command = SessionCommand(ACTION, Bundle.EMPTY)

    fun matches(command: SessionCommand): Boolean = command.customAction == ACTION

    fun isMuted(player: Player): Boolean = player.volume == 0f

    fun toggle(player: Player) {
        player.volume = if (isMuted(player)) 1f else 0f
    }

    fun buttons(player: Player, labels: StreamMuteLabels): List<CommandButton> {
        val muted = isMuted(player)
        return listOf(
            CommandButton.Builder(if (muted) CommandButton.ICON_VOLUME_OFF else CommandButton.ICON_VOLUME_UP)
                .setSessionCommand(command)
                .setDisplayName(if (muted) labels.unmute else labels.mute)
                .setSlots(CommandButton.SLOT_FORWARD, CommandButton.SLOT_OVERFLOW)
                .build()
        )
    }

    fun syncer(session: MediaSession, labels: StreamMuteLabels): Player.Listener = object : Player.Listener {
        override fun onVolumeChanged(volume: Float) {
            session.setMediaButtonPreferences(buttons(session.player, labels))
        }
    }
}
