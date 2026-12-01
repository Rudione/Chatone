package io.rudione.chatone.presentation.components

import io.rudione.chatone.presentation.components.rows.HighlightedSettingsText
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import io.rudione.chatone.util.system.isDesktopPlatform
import io.rudione.chatone.presentation.settings.settingsAnchor
import io.rudione.chatone.presentation.components.expressive.HelpHint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SettingsCard(
    title: String,
    help: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.settingsAnchor(title).fillMaxWidth().settingsReveal()) {
        SettingsPanelTitle(title, help)
        Column(
            modifier = Modifier.fillMaxWidth().settingsPanel(title).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
        Spacer(Modifier.height(if (isDesktopPlatform) 6.dp else 10.dp))
    }
}

@Composable
internal fun SettingsPanelTitle(title: String, help: String?) {
    Row(
        modifier = Modifier.padding(bottom = 6.dp, start = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HighlightedSettingsText(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (!help.isNullOrBlank()) HelpHint(title = title, text = help, size = 22.dp)
    }
}
