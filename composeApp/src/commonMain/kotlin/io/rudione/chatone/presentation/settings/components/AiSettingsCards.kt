package io.rudione.chatone.presentation.settings.components

import io.rudione.chatone.presentation.components.ChatoneSegmentedControl
import io.rudione.chatone.presentation.components.rows.SwitchRow
import io.rudione.chatone.presentation.components.rows.SettingsMetrics
import io.rudione.chatone.presentation.components.ChatoneButtonTone
import io.rudione.chatone.presentation.components.ChatoneButton
import chatone.composeapp.generated.resources.ai_consent_accept
import chatone.composeapp.generated.resources.ai_consent_revoke
import chatone.composeapp.generated.resources.ai_consent_settings
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.ai_active_hours
import chatone.composeapp.generated.resources.ai_auto_mod_title
import chatone.composeapp.generated.resources.ai_config_title
import chatone.composeapp.generated.resources.ai_enable
import chatone.composeapp.generated.resources.ai_enable_desc
import chatone.composeapp.generated.resources.ai_extra_instructions
import chatone.composeapp.generated.resources.ai_monitor_desc
import chatone.composeapp.generated.resources.ai_monitor_title
import chatone.composeapp.generated.resources.ai_sens_high
import chatone.composeapp.generated.resources.ai_sens_low
import chatone.composeapp.generated.resources.ai_sens_med
import chatone.composeapp.generated.resources.ai_sensitivity
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.rudione.chatone.data.remote.AiAssistantClient
import io.rudione.chatone.data.repository.AiAssistantController
import io.rudione.chatone.presentation.ai.AiSetupContent
import org.koin.compose.koinInject
import kotlinx.coroutines.launch
import io.rudione.chatone.presentation.components.ChatoneTextField
import androidx.compose.runtime.rememberCoroutineScope
import io.rudione.chatone.domain.ai.AiConsentStore
import io.rudione.chatone.domain.ai.aiRecipient

@Composable
fun AiAssistantConfigCard(
    controller: AiAssistantController = koinInject(),
    client: AiAssistantClient = koinInject()
) {
    val enabled by controller.enabled.collectAsState()

    SettingsGroup(stringResource(Res.string.ai_config_title)) {
        SwitchRow(
            title = stringResource(Res.string.ai_enable),
            subtitle = stringResource(Res.string.ai_enable_desc),
            checked = enabled,
            onCheckedChange = controller::setEnabled
        )
        Column(
            modifier = Modifier.padding(horizontal = SettingsMetrics.rowHorizontal, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(SettingsMetrics.cardSpacing)
        ) {
            val consent: AiConsentStore = koinInject()
            val config by controller.config.collectAsState()
            val grants by consent.granted.collectAsState()
            val scope = rememberCoroutineScope()
            val granted = aiRecipient(config.baseUrl) in grants
            Text(stringResource(Res.string.ai_consent_settings), style = MaterialTheme.typography.bodySmall)
            ChatoneButton(
                text = stringResource(if (granted) Res.string.ai_consent_revoke else Res.string.ai_consent_accept),
                onClick = {
                    if (granted) {
                        consent.revokeAll()
                        controller.stopHighlight()
                        controller.updateAutoMod { it.copy(enabled = false) }
                    } else scope.launch { consent.authorize(config.baseUrl) }
                },
                tone = if (granted) ChatoneButtonTone.Neutral else ChatoneButtonTone.Primary,
                height = SettingsMetrics.buttonHeight
            )

            AiSetupContent(
                controller = controller,
                client = client,
                onDone = {},
                scrollable = false,
                showHeader = false
            )
        }
    }
}

@Composable
fun AiAutoModCard(controller: AiAssistantController = koinInject()) {
    val autoMod by controller.autoMod.collectAsState()
    val consent: AiConsentStore = koinInject()
    val scope = rememberCoroutineScope()

    SettingsGroup(stringResource(Res.string.ai_auto_mod_title)) {
        SwitchRow(
            title = stringResource(Res.string.ai_monitor_title),
            subtitle = stringResource(Res.string.ai_monitor_desc),
            checked = autoMod.enabled
        ) { v ->
            scope.launch {
                if (!v || consent.authorize(controller.config.value.baseUrl)) {
                    controller.updateAutoMod { it.copy(enabled = v) }
                }
            }
        }

        if (autoMod.enabled) {
            Column(
                modifier = Modifier.padding(horizontal = SettingsMetrics.rowHorizontal, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(SettingsMetrics.cardSpacing)
            ) {
                Text(stringResource(Res.string.ai_sensitivity), style = MaterialTheme.typography.labelMedium)
                ChatoneSegmentedControl(
                    options = listOf(1 to stringResource(Res.string.ai_sens_low), 2 to stringResource(Res.string.ai_sens_med), 3 to stringResource(Res.string.ai_sens_high)),
                    selected = autoMod.sensitivity,
                    onSelect = { level -> controller.updateAutoMod { it.copy(sensitivity = level) } }
                )

                Text(
                    stringResource(Res.string.ai_active_hours),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(top = 6.dp)
                )
                HourGrid(autoMod.activeHours) { hour ->
                    controller.updateAutoMod {
                        val next = it.activeHours.toMutableSet()
                        if (!next.add(hour)) next.remove(hour)
                        it.copy(activeHours = next)
                    }
                }

                ChatoneTextField(
                    value = autoMod.extraInstructions,
                    onValueChange = { v -> controller.updateAutoMod { it.copy(extraInstructions = v) } },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    label = stringResource(Res.string.ai_extra_instructions)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HourGrid(active: Set<Int>, onToggle: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        (0..23).forEach { h ->
            val on = h in active
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable { onToggle(h) },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = CircleShape,
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            h.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(2.dp))
}
