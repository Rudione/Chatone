package io.rudione.chatone.presentation.account.connected

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.login_open_site_hint
import io.rudione.chatone.data.repository.LoginFailure
import io.rudione.chatone.data.repository.RightsHandoff
import io.rudione.chatone.data.repository.WebLoginController
import io.rudione.chatone.data.repository.WebLoginStage
import io.rudione.chatone.domain.model.TwitchAccount
import io.rudione.chatone.presentation.auth.WebLoginPanel
import io.rudione.chatone.util.link.openAuthTab
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
internal fun TwitchSignInPane(
    onAdded: (TwitchAccount) -> Unit,
    controller: WebLoginController = koinInject()
) {
    val uriHandler = LocalUriHandler.current
    val stage by controller.stage.collectAsState()
    val deviceState by controller.deviceAuthState.collectAsState()

    DisposableEffect(controller) {
        controller.reset()
        onDispose { if (controller.stage.value !is WebLoginStage.Success) controller.reset() }
    }

    val activationUrl = (stage as? WebLoginStage.AwaitingRights)?.activationUrl

    LaunchedEffect(stage) {
        val current = stage
        if (current is WebLoginStage.Success) {
            onAdded(current.account)
            controller.reset()
        }
        if (current is WebLoginStage.AwaitingRights && current.handoff == RightsHandoff.OpenNow) {
            current.activationUrl?.let { url ->
                openAuthTab(url)
                controller.markActivationOpened()
            }
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(Res.string.login_open_site_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
        WebLoginPanel(
            awaitingPaste = stage is WebLoginStage.AwaitingPaste ||
                    stage is WebLoginStage.Verifying ||
                    (stage as? WebLoginStage.Failure)?.reason.let { it != null && it != LoginFailure.RightsNotGranted },
            isPreparing = stage is WebLoginStage.Preparing,
            isVerifying = stage is WebLoginStage.Verifying,
            deviceState = deviceState,
            failure = (stage as? WebLoginStage.Failure)?.reason,
            onStartLogin = { controller.begin { url -> uriHandler.openUri(url) } },
            onReopenBrowser = { controller.loginUrl.value?.let(uriHandler::openUri) },
            onOpenMirror = { controller.mirrorLoginUrl()?.let(uriHandler::openUri) },
            onSubmitPayload = { payload, auto -> controller.submit(payload, auto) },
            prepareAttempt = (stage as? WebLoginStage.Preparing)?.attempt ?: 1,
            verifyAttempt = (stage as? WebLoginStage.Verifying)?.attempt ?: 1,
            awaitingRights = stage is WebLoginStage.AwaitingRights,
            onRetryPayload = { controller.retryPendingPayload() },
            onContinueWithoutRights = { controller.continueWithoutRights() },
            onRetryRights = { controller.retryRights() },
            onOpenActivation = activationUrl?.let { url -> { openAuthTab(url) } },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
