package io.rudione.chatone.util.chat

import io.rudione.chatone.domain.model.Badge
import io.rudione.chatone.domain.model.ChatGif
import io.rudione.chatone.domain.model.ChatMessage
import io.rudione.chatone.domain.model.Emote
import io.rudione.chatone.domain.model.EmotePosition
import io.rudione.chatone.domain.model.hasGrandModBadge
import io.rudione.chatone.util.link.httpUrlHost
import io.rudione.chatone.util.link.isSafeHttpUrl
import kotlin.time.Clock

data class IrcMessage(
    val tags: Map<String, String>,
    val prefix: String,
    val command: String,
    val params: List<String>
) {
    val nick: String get() = prefix.substringBefore("!")
    val channel: String get() = params.firstOrNull()?.removePrefix("#") ?: ""
    val trailing: String get() = params.lastOrNull() ?: ""

    companion object {
        fun parse(raw: String): IrcMessage? {
            if (raw.isBlank()) return null

            var remaining = raw.trim()
            var tags = emptyMap<String, String>()
            var prefix = ""

            if (remaining.startsWith("@")) {
                val spaceIdx = remaining.indexOf(' ')
                if (spaceIdx == -1) return null
                tags = parseTags(remaining.substring(1, spaceIdx))
                remaining = remaining.substring(spaceIdx + 1).trimStart()
            }

            if (remaining.startsWith(":")) {
                val spaceIdx = remaining.indexOf(' ')
                if (spaceIdx == -1) return null
                prefix = remaining.substring(1, spaceIdx)
                remaining = remaining.substring(spaceIdx + 1).trimStart()
            }

            val spaceIdx = remaining.indexOf(' ')
            val command: String
            if (spaceIdx == -1) {
                command = remaining
                remaining = ""
            } else {
                command = remaining.substring(0, spaceIdx)
                remaining = remaining.substring(spaceIdx + 1).trimStart()
            }

            val params = mutableListOf<String>()
            while (remaining.isNotEmpty()) {
                if (remaining.startsWith(":")) {
                    params.add(remaining.substring(1))
                    break
                }
                val nextSpace = remaining.indexOf(' ')
                if (nextSpace == -1) {
                    params.add(remaining)
                    break
                }
                params.add(remaining.substring(0, nextSpace))
                remaining = remaining.substring(nextSpace + 1).trimStart()
            }

            return IrcMessage(tags, prefix, command, params)
        }

        private fun parseTags(tagsString: String): Map<String, String> {
            if (tagsString.isEmpty()) return emptyMap()

            return buildMap {
                tagsString.split(";").forEach { tag ->
                    val eqIdx = tag.indexOf('=')
                    if (eqIdx != -1) {
                        val key = tag.substring(0, eqIdx)
                        val value = unescapeTagValue(tag.substring(eqIdx + 1))
                        put(key, value)
                    } else {
                        put(tag, "")
                    }
                }
            }
        }

        private fun unescapeTagValue(value: String): String {
            if (!value.contains('\\')) return value
            val sb = StringBuilder(value.length)
            var i = 0
            while (i < value.length) {
                if (value[i] == '\\' && i + 1 < value.length) {
                    when (value[i + 1]) {
                        ':' -> sb.append(';')
                        's' -> sb.append(' ')
                        '\\' -> sb.append('\\')
                        'r' -> sb.append('\r')
                        'n' -> sb.append('\n')
                        else -> sb.append(value[i + 1])
                    }
                    i += 2
                } else {
                    sb.append(value[i])
                    i++
                }
            }
            return sb.toString()
        }
    }
}

object IrcMessageParser {

    private val GIF_ENTRY_REGEX = Regex("""(\d+)-(\d+)\|([^|,]+)\|""")

    private val GIF_HOST_SUFFIXES = listOf("giphy.com", "jtvnw.net", "twitchcdn.net")
    private val EMOTE_ID_REGEX = Regex("^[A-Za-z0-9_-]{1,64}$")

    fun parsePrivMsg(ircMessage: IrcMessage): ChatMessage {
        val tags = ircMessage.tags
        val channelName = ircMessage.channel
        val messageText = ircMessage.trailing

        val username = ircMessage.nick.removePrefix(":")
        val displayName = tags["display-name"] ?: username
        val userId = tags["user-id"] ?: ""
        val color = tags["color"]?.takeIf { it.isNotEmpty() }
        val timestamp = tags["tmi-sent-ts"]?.toLongOrNull() ?: Clock.System.now().toEpochMilliseconds()
        val messageId = tags["id"] ?: generateMessageId()

        val badges = parseBadges(tags["badges"] ?: "")
            .withBadgeInfo(tags["badge-info"] ?: "")
        val isModerator = tags["mod"] == "1"
        val isSubscriber = tags["subscriber"] == "1"
        val isVip = badges.any { it.id == "vip" }
        val isBroadcaster = badges.any { it.id == "broadcaster" }
        val isGrandMod = badges.hasGrandModBadge()

        val isFirstMessage = tags["first-msg"] == "1"
        val msgIdTag = tags["msg-id"]
        val customRewardId = tags["custom-reward-id"]?.takeIf { it.isNotBlank() }
        val bits = tags["bits"]?.toIntOrNull() ?: 0
        val isHighlighted = msgIdTag == "highlighted-message" || customRewardId != null
        val rewardName = when {
            msgIdTag == "highlighted-message" -> "Highlight My Message"
            customRewardId != null -> "Channel Points Reward"
            else -> null
        }

        val isAction = messageText.startsWith("\u0001ACTION ") && messageText.endsWith("\u0001")
        val finalMessage = if (isAction) {
            messageText.removePrefix("\u0001ACTION ").removeSuffix("\u0001")
        } else {
            messageText
        }
        val emotes = parseEmotes(tags["emotes"] ?: "", finalMessage)
        val gifs = parseGifs(tags["gifs"] ?: "", finalMessage)

        fun unescape(v: String?): String? = v?.replace("\\s", " ")?.replace("\\\\", "\\")
        val replyParentId = tags["reply-parent-msg-id"]?.takeIf { it.isNotBlank() }
        val replyParentLogin = tags["reply-parent-user-login"]?.takeIf { it.isNotBlank() }
        val replyParentName = unescape(tags["reply-parent-display-name"])?.takeIf { it.isNotBlank() }
            ?: replyParentLogin
        val replyParentBody = unescape(tags["reply-parent-msg-body"])
        val replyThreadRootId = tags["reply-thread-parent-msg-id"]?.takeIf { it.isNotBlank() } ?: replyParentId

        val replyMentionPrefixLength = replyParentLogin?.let { login ->
            sequenceOf("@$login ", replyParentName?.let { "@$it " })
                .filterNotNull()
                .firstOrNull { finalMessage.startsWith(it, ignoreCase = true) }
                ?.length
        }
        val displayMessage = replyMentionPrefixLength?.let { finalMessage.substring(it) } ?: finalMessage
        val displayEmotes = if (replyMentionPrefixLength != null && emotes.isNotEmpty()) {
            emotes.mapNotNull { emote ->
                emote.positions.shiftedBy(replyMentionPrefixLength).takeIf { it.isNotEmpty() }?.let { emote.copy(positions = it) }
            }
        } else emotes
        val displayGifs = if (replyMentionPrefixLength != null && gifs.isNotEmpty()) {
            gifs.mapNotNull { gif ->
                gif.positions.shiftedBy(replyMentionPrefixLength).takeIf { it.isNotEmpty() }?.let { gif.copy(positions = it) }
            }
        } else gifs

        return ChatMessage(
            id = messageId,
            bits = bits,
            channelId = tags["room-id"] ?: "",
            channelName = channelName,
            userId = userId,
            username = username,
            displayName = displayName,
            message = displayMessage,
            timestamp = timestamp,
            color = color,
            badges = badges,
            emotes = displayEmotes,
            isModerator = isModerator,
            isSubscriber = isSubscriber,
            isVip = isVip,
            isBroadcaster = isBroadcaster,
            isGrandMod = isGrandMod,
            isMention = false,
            isAction = isAction,
            isFirstMessage = isFirstMessage,
            isHighlighted = isHighlighted,
            customRewardId = customRewardId,
            rewardName = rewardName,
            replyParentMsgId = replyParentId,
            replyParentUserLogin = replyParentLogin,
            replyParentDisplayName = replyParentName,
            replyParentMsgBody = replyParentBody,
            replyThreadParentMsgId = replyThreadRootId,
            gifs = displayGifs,
            sourceRoomId = tags["source-room-id"]?.takeIf { it.isNotBlank() && it != tags["room-id"] }
        )
    }

    fun parseMessage(rawMessage: String): ChatMessage {
        val ircMessage = IrcMessage.parse(rawMessage)
            ?: throw IllegalArgumentException("Invalid IRC message format")
        return parsePrivMsg(ircMessage)
    }

    private fun List<EmotePosition>.shiftedBy(prefixLength: Int): List<EmotePosition> = mapNotNull { pos ->
        if (pos.start < prefixLength) null
        else EmotePosition(start = pos.start - prefixLength, end = pos.end - prefixLength)
    }

    private fun List<Badge>.withBadgeInfo(badgeInfoString: String): List<Badge> {
        if (badgeInfoString.isEmpty()) return this
        val months = parseBadges(badgeInfoString)
            .associate { it.id.lowercase() to it.version.toIntOrNull() }
        if (months.isEmpty()) return this
        return map { badge ->
            months[badge.id.lowercase()]?.let { badge.copy(months = it) } ?: badge
        }
    }

    fun parseGifs(gifsString: String, messageText: String): List<ChatGif> {
        if (gifsString.isEmpty()) return emptyList()

        val heads = GIF_ENTRY_REGEX.findAll(gifsString).toList()
        if (heads.isEmpty()) return emptyList()
        val codePoints = CodePointIndex(messageText)

        return heads.mapIndexedNotNull { index, head ->
            val urlStart = head.range.last + 1
            val nextHeadStart = heads.getOrNull(index + 1)?.range?.first
            val urlEnd = if (nextHeadStart == null) {
                gifsString.length
            } else {
                gifsString.lastIndexOf(',', nextHeadStart).takeIf { it >= urlStart } ?: nextHeadStart
            }
            if (urlEnd <= urlStart) return@mapIndexedNotNull null

            val url = gifsString.substring(urlStart, urlEnd).trim()
            if (!isAllowedGifUrl(url)) return@mapIndexedNotNull null

            val start = head.groupValues[1].toIntOrNull() ?: return@mapIndexedNotNull null
            val end = head.groupValues[2].toIntOrNull() ?: return@mapIndexedNotNull null
            val position = codePoints.range(start, end) ?: return@mapIndexedNotNull null

            val gifId = head.groupValues[3]
            val title = messageText
                .substring(position.start, position.end + 1)
                .removeSurrounding("[", "]")
                .trim()

            ChatGif(
                id = gifId,
                url = url,
                title = title.ifEmpty { gifId },
                positions = listOf(position)
            )
        }
    }

    private fun isAllowedGifUrl(url: String): Boolean {
        if (!isSafeHttpUrl(url)) return false
        if (!url.startsWith("https://", ignoreCase = true)) return false
        val host = httpUrlHost(url) ?: return false
        return GIF_HOST_SUFFIXES.any { host == it || host.endsWith(".$it") }
    }

    fun parseBadges(badgesString: String): List<Badge> {
        if (badgesString.isEmpty()) return emptyList()

        return badgesString.split(",").mapNotNull { badge ->
            val parts = badge.split("/")
            if (parts.size == 2) {
                Badge(id = parts[0], version = parts[1], imageUrl = "")
            } else null
        }
    }

    fun parseEmotes(emotesString: String, messageText: String): List<Emote> {
        if (emotesString.isEmpty()) return emptyList()
        val index = CodePointIndex(messageText)

        return emotesString.split("/").mapNotNull { emote ->
            val parts = emote.split(":")
            if (parts.size != 2) return@mapNotNull null
            val emoteId = parts[0]
            if (!EMOTE_ID_REGEX.matches(emoteId)) return@mapNotNull null
            val positions = parts[1].split(",").mapNotNull { pos ->
                val range = pos.split("-")
                if (range.size != 2) return@mapNotNull null
                val from = range[0].toIntOrNull() ?: return@mapNotNull null
                val to = range[1].toIntOrNull() ?: return@mapNotNull null
                index.range(from, to)
            }
            val first = positions.firstOrNull() ?: return@mapNotNull null
            Emote(
                id = emoteId,
                name = messageText.substring(first.start, first.end + 1),
                positions = positions,
                imageUrl = "https://static-cdn.jtvnw.net/emoticons/v2/$emoteId/default/dark/2.0"
            )
        }
    }

    private fun generateMessageId(): String {
        return "msg_${Clock.System.now().toEpochMilliseconds()}_${(0..9999).random()}"
    }
}
