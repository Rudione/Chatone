package io.rudione.chatone.domain.platform.moderation

sealed interface ModerationAction {
    data class Ban(val userId: String, val reason: String? = null) : ModerationAction
    data class Timeout(val userId: String, val seconds: Int, val reason: String? = null) : ModerationAction
    data class Unban(val userId: String) : ModerationAction
    data class DeleteMessage(val messageId: String) : ModerationAction
}
