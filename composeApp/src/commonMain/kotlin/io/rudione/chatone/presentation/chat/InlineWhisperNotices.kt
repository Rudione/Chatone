package io.rudione.chatone.presentation.chat

import io.rudione.chatone.domain.model.ChatMessage
import io.rudione.chatone.domain.model.DisplayMessage
import io.rudione.chatone.domain.model.IrcEvent
import io.rudione.chatone.util.automod.DisplayedChatChannels
import io.rudione.chatone.util.chat.MessageToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch

internal class InlineWhisperNotices(
    scope: CoroutineScope,
    events: Flow<IrcEvent>,
    private val enabled: () -> Boolean,
    private val getState: () -> ChatState,
    private val now: () -> Long,
    private val tokenize: (ChatMessage) -> List<MessageToken>,
    private val onNotice: (DisplayMessage) -> Unit
) {
    init {
        scope.launch {
            events.filterIsInstance<IrcEvent.Whisper>().collect { whisper ->
                val state = getState()
                if (!enabled() || whisper.message.isBlank()) return@collect
                if (state.channelLogin.isBlank() || !DisplayedChatChannels.isDisplayed(state.channelLogin)) return@collect
                onNotice(toDisplay(whisper, state))
            }
        }
    }

    private fun toDisplay(whisper: IrcEvent.Whisper, state: ChatState): DisplayMessage.WhisperMsg {
        val at = now()
        val id = "whisper_" + whisper.messageId.ifBlank { "${whisper.userId}_$at" }
        val source = ChatMessage(
            id = id,
            channelId = state.channelId,
            channelName = state.channelLogin,
            userId = whisper.userId,
            username = whisper.fromUser,
            displayName = whisper.displayName,
            message = whisper.message,
            timestamp = at,
            color = whisper.color,
            emotes = whisper.emotes
        )
        return DisplayMessage.WhisperMsg(
            id = id,
            timestamp = at,
            channel = state.channelLogin,
            userId = whisper.userId,
            username = whisper.fromUser,
            displayName = whisper.displayName,
            color = whisper.color,
            tokens = tokenize(source),
            text = whisper.message
        )
    }
}
