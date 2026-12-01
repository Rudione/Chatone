package io.rudione.chatone.presentation.account.connected

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.add_account_browser_hint
import chatone.composeapp.generated.resources.add_account_hint_kick
import chatone.composeapp.generated.resources.add_account_hint_twitch
import chatone.composeapp.generated.resources.add_account_try_again
import chatone.composeapp.generated.resources.platform_login_failed_identity
import chatone.composeapp.generated.resources.platform_login_failed_network
import chatone.composeapp.generated.resources.platform_login_failed_rejected
import chatone.composeapp.generated.resources.platform_login_finishing
import chatone.composeapp.generated.resources.platform_login_preparing
import chatone.composeapp.generated.resources.platform_login_reopen
import chatone.composeapp.generated.resources.platform_login_unavailable
import chatone.composeapp.generated.resources.platform_login_waiting
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.icons.lucide.ExternalLink
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.RotateCcw
import io.rudione.chatone.icons.lucide.TriangleAlert
import io.rudione.chatone.presentation.components.expressive.PillButton
import io.rudione.chatone.presentation.components.expressive.PillTone
import io.rudione.chatone.presentation.components.expressive.pressSquish
import io.rudione.chatone.presentation.components.platform.PlatformMark
import io.rudione.chatone.presentation.components.platform.platformColor
import io.rudione.chatone.presentation.components.platform.platformName
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PlatformChoiceGrid(choices: List<PlatformChoice>, onPick: (PlatformId) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        choices.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEachIndexed { index, choice ->
                    PlatformChoiceTile(choice, if (index == 0) TileShapeStart else TileShapeEnd, Modifier.weight(1f)) { onPick(choice.platform) }
                }
                if (row.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PlatformChoiceTile(choice: PlatformChoice, shape: RoundedCornerShape, modifier: Modifier, onClick: () -> Unit) {
    val brand = platformColor(choice.platform)
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier
            .pressSquish(interaction)
            .clip(shape)
            .background(brand.copy(alpha = 0.12f))
            .border(1.dp, brand.copy(alpha = 0.35f), shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(16.dp)
            .alpha(if (choice.available) 1f else 0.5f),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BrandDisc(choice.platform, 40)
        Text(platformName(choice.platform), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        platformHint(choice.platform)?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun platformHint(platform: PlatformId): String? = when (platform) {
    PlatformId.Twitch -> stringResource(Res.string.add_account_hint_twitch)
    PlatformId.Kick -> stringResource(Res.string.add_account_hint_kick)
    else -> null
}

@Composable
private fun BrandDisc(platform: PlatformId, sizeDp: Int) {
    val brand = platformColor(platform)
    val tint = remember(brand) { if (brand.luminance() > 0.5f) Color(0xFF0B0B0F) else Color.White }
    Box(Modifier.size(sizeDp.dp).clip(CircleShape).background(brand), contentAlignment = Alignment.Center) {
        PlatformMark(platform, size = (sizeDp * 0.55f).dp, tint = tint)
    }
}

@Composable
internal fun BrowserSignInPane(platform: PlatformId, phase: SignInPhase, send: (AddAccountEvent) -> Unit) {
    val name = platformName(platform)
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(84.dp).clip(CircleShape).background(platformColor(platform).copy(alpha = 0.14f)))
            BrandDisc(platform, 56)
        }
        AnimatedContent(
            targetState = phase,
            contentKey = { it::class },
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
            label = "browserSignIn"
        ) { current ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (current) {
                    SignInPhase.Preparing, SignInPhase.Finishing -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                stringResource(if (current == SignInPhase.Preparing) Res.string.platform_login_preparing else Res.string.platform_login_finishing),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                    SignInPhase.Waiting -> {
                        Text(stringResource(Res.string.platform_login_waiting), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                        Text(
                            stringResource(Res.string.add_account_browser_hint, name),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        PillButton(
                            text = stringResource(Res.string.platform_login_reopen),
                            onClick = { send(AddAccountEvent.Reopen) },
                            icon = Lucide.ExternalLink,
                            tone = PillTone.Tonal,
                            height = 44.dp
                        )
                    }
                    is SignInPhase.Failed -> {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(scheme.errorContainer.copy(alpha = 0.55f)).padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Lucide.TriangleAlert, contentDescription = null, modifier = Modifier.size(18.dp), tint = scheme.onErrorContainer)
                            Text(failureText(current.failure, name), style = MaterialTheme.typography.bodyMedium, color = scheme.onErrorContainer)
                        }
                        if (current.failure != SignInFailure.UNAVAILABLE) {
                            PillButton(
                                text = stringResource(Res.string.add_account_try_again),
                                onClick = { send(AddAccountEvent.Retry) },
                                icon = Lucide.RotateCcw,
                                height = 44.dp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun failureText(failure: SignInFailure, name: String): String = when (failure) {
    SignInFailure.REJECTED -> stringResource(Res.string.platform_login_failed_rejected, name)
    SignInFailure.NETWORK -> stringResource(Res.string.platform_login_failed_network)
    SignInFailure.IDENTITY -> stringResource(Res.string.platform_login_failed_identity, name)
    SignInFailure.UNAVAILABLE -> stringResource(Res.string.platform_login_unavailable)
}

private val TileShapeStart = RoundedCornerShape(topStart = 26.dp, topEnd = 12.dp, bottomEnd = 26.dp, bottomStart = 12.dp)
private val TileShapeEnd = RoundedCornerShape(topStart = 12.dp, topEnd = 26.dp, bottomEnd = 12.dp, bottomStart = 26.dp)
