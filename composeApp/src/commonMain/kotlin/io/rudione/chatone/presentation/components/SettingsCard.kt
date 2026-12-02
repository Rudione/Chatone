package io.rudione.chatone.presentation.components

import io.rudione.chatone.presentation.components.rows.HighlightedSettingsText
import io.rudione.chatone.presentation.components.rows.SettingsMetrics
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import io.rudione.chatone.presentation.settings.settingsAnchor
import io.rudione.chatone.presentation.components.expressive.HelpHint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun SettingsCard(
    title: String,
    help: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().settingsReveal()) {
        Column(modifier = Modifier.settingsAnchor(title).fillMaxWidth()) {
            SettingsPanelTitle(title, help)
            Column(
                modifier = Modifier.fillMaxWidth().settingsPanel(title).padding(SettingsMetrics.cardPadding),
                verticalArrangement = Arrangement.spacedBy(SettingsMetrics.cardSpacing),
                content = content
            )
        }
        Spacer(Modifier.height(SettingsMetrics.panelGap))
    }
}

@Composable
internal fun SettingsPanelTitle(title: String, help: String?) {
    Row(
        modifier = Modifier.padding(bottom = 4.dp, start = SettingsMetrics.rowHorizontal - 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HighlightedSettingsText(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (!help.isNullOrBlank()) HelpHint(title = title, text = help, size = SettingsMetrics.helpHint)
    }
}
