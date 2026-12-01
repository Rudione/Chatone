package io.rudione.chatone.domain.platform.chat

import io.rudione.chatone.domain.model.ChatMessage

sealed interface ChatEvent {
    data class History(val messages: List<ChatMessage>) : ChatEvent
    data class Message(val message: ChatMessage) : ChatEvent
    data class MessageDeleted(val messageId: String) : ChatEvent
    data class UserMessagesCleared(val userId: String, val login: String, val timeoutSeconds: Long?) : ChatEvent
    data class UserUnbanned(val userId: String, val login: String) : ChatEvent
    data object ChatCleared : ChatEvent
    data class ModesChanged(val modes: ChatModes) : ChatEvent
    data class Subscription(val user: ChatUser, val months: Int, val text: String?) : ChatEvent
    data class GiftedSubscriptions(val gifter: ChatUser?, val recipients: List<String>, val gifterTotal: Int?) : ChatEvent
    data class RewardRedeemed(val user: ChatUser, val title: String, val input: String?) : ChatEvent
    data class Hosted(val host: ChatUser, val viewers: Int) : ChatEvent
    data class PaidGift(val user: ChatUser, val giftName: String, val amount: Long, val text: String?) : ChatEvent
    data class MessagePinned(val messageId: String, val text: String, val author: ChatUser?, val pinnedBy: ChatUser?) : ChatEvent
    data object MessageUnpinned : ChatEvent
}
