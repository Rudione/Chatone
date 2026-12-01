package io.rudione.chatone.presentation.chat.platform

import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.chat_platform_no_permission
import chatone.composeapp.generated.resources.chat_platform_rate_limited
import chatone.composeapp.generated.resources.chat_platform_read_only
import chatone.composeapp.generated.resources.chat_platform_send_failed
import chatone.composeapp.generated.resources.chat_platform_session_expired
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.platform.PlatformFailure
import io.rudione.chatone.presentation.components.platform.platformName
import io.rudione.chatone.presentation.text.UiText
import io.rudione.chatone.presentation.text.uiText
import org.jetbrains.compose.resources.StringResource

internal fun PlatformFailure.toChatError(platform: PlatformId, fallback: StringResource = Res.string.chat_platform_send_failed): UiText {
    val name = platformName(platform)
    return when (this) {
        PlatformFailure.Unauthorized -> uiText(Res.string.chat_platform_session_expired, name)
        PlatformFailure.Forbidden -> uiText(Res.string.chat_platform_no_permission, name)
        is PlatformFailure.RateLimited -> uiText(Res.string.chat_platform_rate_limited)
        PlatformFailure.Unsupported -> uiText(Res.string.chat_platform_read_only, name)
        else -> uiText(fallback)
    }
}
