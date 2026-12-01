package io.rudione.chatone.presentation.account.connected

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.accounts_add
import chatone.composeapp.generated.resources.add_account_choose
import chatone.composeapp.generated.resources.add_account_with
import chatone.composeapp.generated.resources.back
import chatone.composeapp.generated.resources.close
import io.rudione.chatone.domain.model.PlatformId
import io.rudione.chatone.domain.model.TwitchAccount
import io.rudione.chatone.icons.lucide.ArrowLeft
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.X
import io.rudione.chatone.presentation.components.platform.platformColor
import io.rudione.chatone.presentation.components.platform.platformName
import io.rudione.chatone.presentation.components.workspace.HeaderGlow
import io.rudione.chatone.util.link.openAuthTab
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AddAccountDialog(onDismiss: () -> Unit, onTwitchAdded: (TwitchAccount) -> Unit) {
    val viewModel: AddAccountViewModel = koinViewModel(key = "add-account")
    val state by viewModel.state.collectAsState()
    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is AddAccountEffect.OpenBrowser -> openAuthTab(effect.url)
                AddAccountEffect.Done -> onDismiss()
            }
        }
    }
    val send: (AddAccountEvent) -> Unit = viewModel::sendEvent
    val step = state.step
    val platform = when (step) {
        AddAccountStep.Pick -> null
        AddAccountStep.Twitch -> PlatformId.Twitch
        is AddAccountStep.Browser -> step.platform
    }
    val scheme = MaterialTheme.colorScheme
    val accents = platform?.let { listOf(platformColor(it), scheme.primary, platformColor(it), scheme.tertiary) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = DialogShape,
            color = scheme.surfaceContainer,
            tonalElevation = 4.dp,
            modifier = Modifier.padding(16.dp).widthIn(max = 460.dp).fillMaxWidth()
        ) {
            Box {
                HeaderGlow(pulseKey = stepIndex(step), accents = accents, modifier = Modifier.fillMaxWidth().height(150.dp))
                Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (step != AddAccountStep.Pick) {
                            IconButton(onClick = { send(AddAccountEvent.Back) }) {
                                Icon(Lucide.ArrowLeft, contentDescription = stringResource(Res.string.back), modifier = Modifier.size(18.dp))
                            }
                        } else {
                            Spacer(Modifier.width(12.dp))
                        }
                        Text(
                            if (platform == null) stringResource(Res.string.accounts_add)
                            else stringResource(Res.string.add_account_with, platformName(platform)),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Lucide.X, contentDescription = stringResource(Res.string.close), modifier = Modifier.size(18.dp))
                        }
                    }
                    AnimatedContent(
                        targetState = step,
                        contentKey = { stepIndex(it) },
                        transitionSpec = {
                            val forward = stepIndex(targetState) > stepIndex(initialState)
                            (slideInHorizontally(tween(260)) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(tween(200)) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(140)))
                        },
                        label = "addAccountStep",
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) { current ->
                        Column {
                            when (current) {
                                AddAccountStep.Pick -> {
                                    Text(
                                        stringResource(Res.string.add_account_choose),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = scheme.onSurfaceVariant,
                                        modifier = Modifier.padding(bottom = 14.dp)
                                    )
                                    PlatformChoiceGrid(state.choices) { send(AddAccountEvent.Pick(it)) }
                                }
                                AddAccountStep.Twitch -> {
                                    Spacer(Modifier.height(4.dp))
                                    TwitchSignInPane(onAdded = { account -> onTwitchAdded(account); onDismiss() })
                                }
                                is AddAccountStep.Browser -> BrowserSignInPane(current.platform, current.phase, send)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun stepIndex(step: AddAccountStep): Int = when (step) {
    AddAccountStep.Pick -> 0
    AddAccountStep.Twitch -> 1
    is AddAccountStep.Browser -> 2
}

private val DialogShape = RoundedCornerShape(topStart = 32.dp, topEnd = 14.dp, bottomEnd = 32.dp, bottomStart = 14.dp)
