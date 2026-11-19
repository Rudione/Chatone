package io.rudione.chatone.presentation.chat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.reward_redemption_a11y
import io.rudione.chatone.domain.model.ChatNoticeUser
import io.rudione.chatone.domain.model.DisplayMessage
import io.rudione.chatone.domain.model.HighlightRule
import io.rudione.chatone.presentation.chat.ChatNickname
import io.rudione.chatone.presentation.chat.notice.AdaptiveNoticeLayout
import io.rudione.chatone.presentation.chat.notice.NoticeInsets
import io.rudione.chatone.presentation.chat.notice.NoticeSpacing
import io.rudione.chatone.presentation.chat.rememberNickColors
import io.rudione.chatone.presentation.chat.rendering.ChatterColors
import io.rudione.chatone.presentation.chat.resolvedChatFontSizeOf
import io.rudione.chatone.presentation.components.FitText
import io.rudione.chatone.util.format.groupedNumber
import org.jetbrains.compose.resources.stringResource

private const val DefaultRewardAccent = 0xFF9146FF

private const val CostMinScale = 0.6f

private val RedemptionSpacing = NoticeSpacing(
    regular = NoticeInsets(start = 10.dp, end = 8.dp, vertical = 4.dp),
    compact = NoticeInsets(start = 7.dp, end = 4.dp, vertical = 3.dp),
    trailingMinScale = CostMinScale
)

@Composable
internal fun RewardRedemptionItem(
    message: DisplayMessage.RewardRedemptionMsg,
    chatFontSizeSp: Float,
    pointsIconUrl: String?,
    highlightRules: List<HighlightRule>,
    userColorByLogin: ChatterColors = ChatterColors.None,
    onUsernameClick: () -> Unit
) {
    val fontSize = resolvedChatFontSizeOf(chatFontSizeSp)
    val accent = Color(highlightRules.firstOrNull { it.id == "channel_points" }?.color ?: DefaultRewardAccent)
    val nickColors = rememberNickColors()
    val nameColor = userColorByLogin[message.login.lowercase()]?.let(nickColors::adjust)
        ?: nickColors.of(message.color, message.login)
    val cost = groupedNumber(message.cost)
    val description = stringResource(Res.string.reward_redemption_a11y, message.displayName, message.rewardTitle, cost)
    val scheme = MaterialTheme.colorScheme
    val titleStyle = remember(fontSize, scheme.onSurface) {
        TextStyle(fontSize = fontSize.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface.copy(alpha = 0.92f))
    }
    val input = message.userInput?.takeIf { it.isNotBlank() }

    AdaptiveNoticeLayout(
        spacing = RedemptionSpacing,
        modifier = Modifier
            .fillMaxWidth()
            .background(accent.copy(alpha = 0.10f))
            .drawWithContent {
                drawContent()
                val inset = 2.dp.toPx()
                val width = 3.dp.toPx()
                drawRoundRect(
                    color = accent.copy(alpha = 0.9f),
                    topLeft = Offset(1.dp.toPx(), inset),
                    size = Size(width, (size.height - inset * 2).coerceAtLeast(0f)),
                    cornerRadius = CornerRadius(width / 2f, width / 2f)
                )
            }
            .semantics(mergeDescendants = true) { contentDescription = description },
        leading = { RewardGlyph(message.imageUrl, message.backgroundColor, accent, (fontSize * 1.25f).dp) },
        headline = {
            ChatNickname(
                ChatNoticeUser(message.userId, message.login, message.displayName, message.color),
                fontSizeSp = fontSize + 1f,
                colorOverride = nameColor,
                onClick = onUsernameClick
            )
        },
        separator = {
            Text(
                "·",
                fontSize = fontSize.sp,
                color = scheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        },
        detail = {
            FitText(
                message.rewardTitle,
                style = titleStyle,
                maxLines = 3,
                minFontSize = (fontSize * 0.8f).sp,
                marquee = false
            )
        },
        trailing = {
            if (message.cost > 0) RewardCostPill(cost, pointsIconUrl, accent, fontSize, minScale = CostMinScale)
        },
        note = {
            if (input != null) {
                Text(
                    input,
                    fontSize = (fontSize * 0.95f).sp,
                    lineHeight = (fontSize * 1.3f).sp,
                    color = scheme.onSurface.copy(alpha = 0.78f),
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    )
}
