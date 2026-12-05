package io.rudione.chatone.presentation.chat.feed

import io.rudione.chatone.data.remote.RecentMessagesResult
import io.rudione.chatone.domain.model.ChatMessage
import io.rudione.chatone.domain.model.IrcEvent

internal interface ChatFeedSink {
    suspend fun onCatchUp(channel: String, history: RecentMessagesResult.Success)
    suspend fun onLive(message: ChatMessage)
    suspend fun onLiveEvent(event: IrcEvent)
    suspend fun onBackfill(channel: String, history: RecentMessagesResult.Success)
    fun onTruncated(channel: String)
}
