package io.rudione.chatone.data.chat.core

import io.rudione.chatone.data.remote.RecentMessagesClient
import io.rudione.chatone.data.remote.RecentMessagesProvider
import io.rudione.chatone.data.remote.RecentMessagesResult

class HistoryGapFiller(private val history: RecentMessagesClient) : GapFiller {

    override suspend fun fill(channel: String, window: GapWindow): RecentMessagesResult.Success? {
        val union = HistoryUnion()
        var answered = false
        for (provider in history.rankedProviders()) {
            val result = fetchCovering(provider, channel, window)
            if (result is RecentMessagesResult.Success) union.add(result)
            if (result is RecentMessagesResult.Success || result == RecentMessagesResult.Unavailable) answered =
                true
            if (union.covers(window.from)) break
        }
        return if (answered) union.toResult() else null
    }

    private suspend fun fetchCovering(
        provider: RecentMessagesProvider,
        channel: String,
        window: GapWindow
    ): RecentMessagesResult {
        val first = history.fetch(provider, channel, window.limit)
        if (first !is RecentMessagesResult.Success) return first
        val saturated = first.messages.size >= window.limit && window.limit < GapWindow.MAX_LIMIT
        val reachesGap =
            first.messages.minOfOrNull { it.timestamp }?.let { it <= window.from } == true
        if (!saturated || reachesGap) return first
        return history.fetch(
            provider,
            channel,
            GapWindow.MAX_LIMIT
        ) as? RecentMessagesResult.Success ?: first
    }
}
