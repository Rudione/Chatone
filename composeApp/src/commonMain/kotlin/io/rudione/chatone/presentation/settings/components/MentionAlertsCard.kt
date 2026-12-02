package io.rudione.chatone.presentation.settings.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.settings_mention_alerts
import chatone.composeapp.generated.resources.settings_mention_alerts_desc
import chatone.composeapp.generated.resources.settings_mention_alerts_ios_desc
import chatone.composeapp.generated.resources.settings_notifications_blocked
import chatone.composeapp.generated.resources.settings_open_notification_settings
import io.rudione.chatone.data.repository.NotificationPreferencesRepository
import io.rudione.chatone.presentation.components.ChatoneButton
import io.rudione.chatone.presentation.components.ChatoneButtonTone
import io.rudione.chatone.presentation.components.rows.SettingsMetrics
import io.rudione.chatone.presentation.components.rows.SwitchRow
import io.rudione.chatone.util.system.NotificationAccess
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
internal fun MentionAlertsCard(preferences: NotificationPreferencesRepository = koinInject()) {
    val enabled by preferences.mentionAlerts.collectAsState()
    val permitted by NotificationAccess.granted.collectAsState()
    SettingsGroup {
        SwitchRow(
            title = stringResource(Res.string.settings_mention_alerts),
            subtitle = stringResource(
                if (NotificationAccess.keepsChatInBackground) Res.string.settings_mention_alerts_desc
                else Res.string.settings_mention_alerts_ios_desc
            ),
            checked = enabled
        ) { checked ->
            preferences.setMentionAlerts(checked)
            if (checked && !permitted) NotificationAccess.request()
        }
        if (enabled && !permitted) {
            Column(
                modifier = Modifier.padding(horizontal = SettingsMetrics.rowHorizontal, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    stringResource(Res.string.settings_notifications_blocked),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                ChatoneButton(
                    text = stringResource(Res.string.settings_open_notification_settings),
                    onClick = NotificationAccess::openSystemSettings,
                    tone = ChatoneButtonTone.Neutral,
                    height = SettingsMetrics.buttonHeight
                )
            }
        }
    }
}
