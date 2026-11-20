package io.rudione.chatone.presentation.chat

import io.rudione.chatone.data.remote.RecentMessagesResult
import io.rudione.chatone.domain.model.DisplayMessage

internal object ChatHistoryNotice {
    fun shouldShow(
        attempts: List<RecentMessagesResult>,
        messages: List<DisplayMessage>,
        alreadyShown: Boolean
    ): Boolean =
        !alreadyShown &&
            attempts.isNotEmpty() &&
            attempts.all { it == RecentMessagesResult.Failed } &&
            messages.all { it is DisplayMessage.SystemMsg }
}
