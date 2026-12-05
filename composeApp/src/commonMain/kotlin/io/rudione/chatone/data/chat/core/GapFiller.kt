package io.rudione.chatone.data.chat.core

import io.rudione.chatone.data.remote.RecentMessagesResult

fun interface GapFiller {
    suspend fun fill(channel: String, window: GapWindow): RecentMessagesResult.Success?
}
