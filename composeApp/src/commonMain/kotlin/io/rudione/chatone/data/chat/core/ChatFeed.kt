package io.rudione.chatone.data.chat.core

import kotlinx.coroutines.flow.Flow

interface ChatFeed {
    fun read(channel: String, after: Long?, limit: Int = Int.MAX_VALUE): ChatSlice
    fun watch(channel: String): Flow<Long>
    fun isContinuous(channel: String, after: Long): Boolean
    fun isJoined(channel: String): Boolean
    fun coverFrom(channel: String, from: Long)
}
