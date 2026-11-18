package io.rudione.chatone.presentation.unban

import io.rudione.chatone.presentation.components.workspace.QuickChip
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.unban_approve
import chatone.composeapp.generated.resources.unban_deny
import chatone.composeapp.generated.resources.unban_hold
import chatone.composeapp.generated.resources.unban_note_placeholder
import chatone.composeapp.generated.resources.unban_quick_later
import chatone.composeapp.generated.resources.unban_quick_rules
import chatone.composeapp.generated.resources.unban_quick_welcome
import io.rudione.chatone.domain.unban.UnbanRequest
import io.rudione.chatone.icons.lucide.Check
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.X
import io.rudione.chatone.presentation.components.ChatoneTextField
import io.rudione.chatone.presentation.components.expressive.HoldToConfirmButton
import org.jetbrains.compose.resources.stringResource

private const val DECISION_HOLD_MS = 450

@Composable
internal fun UnbanDecisionBar(
    request: UnbanRequest,
    note: String,
    resolving: Boolean?,
    onEvent: (UnbanRequestsEvent) -> Unit
) {
    val quickReplies = listOf(
        stringResource(Res.string.unban_quick_welcome),
        stringResource(Res.string.unban_quick_rules),
        stringResource(Res.string.unban_quick_later)
    )
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ChatoneTextField(
            value = note,
            onValueChange = { onEvent(UnbanRequestsEvent.EditNote(it)) },
            placeholder = stringResource(Res.string.unban_note_placeholder),
            singleLine = false,
            maxLines = 3,
            enabled = resolving == null,
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            quickReplies.forEach { reply ->
                QuickChip(reply, selected = note == reply, enabled = resolving == null) { onEvent(UnbanRequestsEvent.EditNote(reply)) }
            }
        }
        AnimatedContent(
            targetState = resolving,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            contentAlignment = Alignment.Center,
            label = "unbanDecision"
        ) { pending ->
            if (pending != null) {
                Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = if (pending) UnbanApproved else MaterialTheme.colorScheme.error
                    )
                }
            } else {
                key(request.id) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HoldToConfirmButton(
                            text = stringResource(Res.string.unban_deny),
                            holdingText = stringResource(Res.string.unban_hold),
                            onConfirmed = { onEvent(UnbanRequestsEvent.Resolve(approve = false)) },
                            icon = Lucide.X,
                            holdMillis = DECISION_HOLD_MS,
                            height = 44.dp,
                            modifier = Modifier.weight(1f)
                        )
                        HoldToConfirmButton(
                            text = stringResource(Res.string.unban_approve),
                            holdingText = stringResource(Res.string.unban_hold),
                            onConfirmed = { onEvent(UnbanRequestsEvent.Resolve(approve = true)) },
                            icon = Lucide.Check,
                            holdMillis = DECISION_HOLD_MS,
                            accent = UnbanApproved,
                            onAccent = Color(0xFF06210F),
                            height = 44.dp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
