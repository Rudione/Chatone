package io.rudione.chatone.presentation.chat.platform

import io.rudione.chatone.data.remote.TwitchIrcClient.ConnectionState
import io.rudione.chatone.data.remote.TwitchIrcClient.FailureReason
import io.rudione.chatone.domain.model.ChannelRef
import io.rudione.chatone.domain.model.ChatMessage
import io.rudione.chatone.domain.model.IrcEvent
import io.rudione.chatone.domain.platform.chat.ChatUser
import io.rudione.chatone.presentation.chat.ChatNoticeParser
import io.rudione.chatone.domain.platform.PlatformFailure
import io.rudione.chatone.domain.platform.chat.ChatConnectionState
import io.rudione.chatone.domain.platform.chat.ChatEvent
import io.rudione.chatone.domain.platform.chat.ChatModes
import io.rudione.chatone.presentation.chat.RoomState

internal fun ChatConnectionState.toConnectionState(): ConnectionState = when (this) {
    ChatConnectionState.Idle, ChatConnectionState.Connecting -> ConnectionState.Connecting
    ChatConnectionState.Connected -> ConnectionState.Connected
    ChatConnectionState.WaitingForNetwork -> ConnectionState.WaitingForNetwork
    is ChatConnectionState.Reconnecting -> ConnectionState.Reconnecting(FailureReason.NETWORK, attempt)
    is ChatConnectionState.Failed -> ConnectionState.Error(failure::class.simpleName.orEmpty(), failure.toReason())
}

private fun PlatformFailure.toReason(): FailureReason = when (this) {
    PlatformFailure.Network -> FailureReason.NETWORK
    PlatformFailure.Unauthorized, PlatformFailure.Forbidden -> FailureReason.AUTHENTICATION
    else -> FailureReason.SERVER
}

internal fun ChatEvent.toIrcEvent(channel: ChannelRef): IrcEvent? = when (this) {
    is ChatEvent.MessageDeleted -> IrcEvent.ClearMsg(channel = channel.key, targetMessageId = messageId, message = "", login = "")
    is ChatEvent.UserMessagesCleared -> IrcEvent.ClearChat(
        channel = channel.key,
        targetUser = login,
        banDuration = timeoutSeconds?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt(),
        tags = if (userId.isEmpty()) emptyMap() else mapOf(TARGET_USER_ID to userId)
    )
    ChatEvent.ChatCleared -> IrcEvent.ClearChat(channel = channel.key)
    else -> null
}

internal fun ChatModes.toRoomState(): RoomState = RoomState(
    emoteOnly = emotesOnly,
    followersOnly = followersOnlyMinutes ?: -1,
    slowMode = slowSeconds ?: 0,
    subsOnly = subscribersOnly
)

internal fun ChatEvent.toUserNotice(channel: ChannelRef, nowMs: Long, inner: ChatMessage?): IrcEvent.UserNotice? = when (this) {
    is ChatEvent.Subscription -> IrcEvent.UserNotice(
        channel = channel.key,
        systemMsg = "",
        message = inner,
        msgId = if (months > 1) "resub" else "sub",
        tags = user.noticeTags(nowMs) + mapOf(
            "msg-param-cumulative-months" to months.coerceAtLeast(1).toString(),
            "msg-param-sub-plan" to ChatNoticeParser.PLAIN_PLAN
        )
    )
    is ChatEvent.GiftedSubscriptions -> giftNotice(channel, nowMs)
    is ChatEvent.Hosted -> IrcEvent.UserNotice(
        channel = channel.key,
        systemMsg = "",
        msgId = "raid",
        tags = mapOf(
            "msg-param-login" to host.login,
            "msg-param-displayName" to host.displayName,
            "msg-param-viewerCount" to viewers.coerceAtLeast(0).toString(),
            TIMESTAMP to nowMs.toString()
        )
    )
    else -> null
}

private fun ChatEvent.GiftedSubscriptions.giftNotice(channel: ChannelRef, nowMs: Long): IrcEvent.UserNotice {
    val single = recipients.singleOrNull()
    val anonymous = gifter == null
    val base = gifter?.noticeTags(nowMs) ?: mapOf(TIMESTAMP to nowMs.toString())
    return if (single != null) IrcEvent.UserNotice(
        channel = channel.key,
        systemMsg = "",
        msgId = if (anonymous) "anonsubgift" else "subgift",
        tags = base + mapOf(
            "msg-param-recipient-user-name" to single,
            "msg-param-recipient-display-name" to single,
            "msg-param-sub-plan" to ChatNoticeParser.PLAIN_PLAN
        )
    ) else IrcEvent.UserNotice(
        channel = channel.key,
        systemMsg = "",
        msgId = if (anonymous) "anonsubmysterygift" else "submysterygift",
        tags = base + mapOf(
            "msg-param-mass-gift-count" to recipients.size.coerceAtLeast(1).toString(),
            "msg-param-sub-plan" to ChatNoticeParser.PLAIN_PLAN
        )
    )
}

internal fun ChatUser.noticeTags(nowMs: Long): Map<String, String> = buildMap {
    put("login", login)
    put("display-name", displayName)
    if (userId.isNotEmpty()) put("user-id", userId)
    color?.let { put("color", it) }
    put(TIMESTAMP, nowMs.toString())
}

private const val TARGET_USER_ID = "target-user-id"
private const val TIMESTAMP = "tmi-sent-ts"
