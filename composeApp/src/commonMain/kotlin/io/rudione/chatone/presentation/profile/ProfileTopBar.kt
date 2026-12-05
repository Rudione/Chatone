package io.rudione.chatone.presentation.profile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.channel_page_close
import chatone.composeapp.generated.resources.channel_page_more
import chatone.composeapp.generated.resources.channel_page_tab_about
import chatone.composeapp.generated.resources.channel_page_tab_clips
import chatone.composeapp.generated.resources.channel_page_tab_dossier
import chatone.composeapp.generated.resources.channel_page_tab_home
import chatone.composeapp.generated.resources.channel_page_tab_roles
import chatone.composeapp.generated.resources.channel_page_tab_videos
import chatone.composeapp.generated.resources.profile_ai_button
import io.rudione.chatone.icons.lucide.ArrowLeft
import io.rudione.chatone.icons.lucide.EllipsisVertical
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Sparkles
import io.rudione.chatone.presentation.components.expressive.ExpressiveTabs
import io.rudione.chatone.presentation.components.expressive.GlassIconButton
import io.rudione.chatone.presentation.components.expressive.expressiveGlass
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal val ProfileTopBarHeight = 56.dp

@Composable
internal fun ProfileTabs(selected: ProfileTab, onSelect: (ProfileTab) -> Unit, modifier: Modifier = Modifier) {
    ExpressiveTabs(
        tabs = ProfileTab.entries,
        selected = selected,
        onSelect = onSelect,
        fill = false,
        label = { tab -> stringResource(tab.label()) },
        modifier = modifier.fillMaxWidth()
    )
}

private fun ProfileTab.label(): StringResource = when (this) {
    ProfileTab.HOME -> Res.string.channel_page_tab_home
    ProfileTab.ABOUT -> Res.string.channel_page_tab_about
    ProfileTab.CLIPS -> Res.string.channel_page_tab_clips
    ProfileTab.VIDEOS -> Res.string.channel_page_tab_videos
    ProfileTab.DOSSIER -> Res.string.channel_page_tab_dossier
    ProfileTab.ROLES -> Res.string.channel_page_tab_roles
}

@Composable
internal fun ProfileTopBar(
    title: String,
    titleAlpha: () -> Float,
    onBack: () -> Unit,
    onAskAi: (() -> Unit)?,
    onMenu: () -> Unit,
    menu: @Composable () -> Unit
) {
    val background = MaterialTheme.colorScheme.background
    Row(
        Modifier.fillMaxWidth()
            .drawBehind { drawRect(background.copy(alpha = titleAlpha())) }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .height(ProfileTopBarHeight)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassIconButton(
            Lucide.ArrowLeft,
            stringResource(Res.string.channel_page_close),
            onBack,
            Modifier.expressiveGlass(CircleShape, elevation = 4.dp)
        )
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
                .graphicsLayer { alpha = titleAlpha() }
        )
        if (onAskAi != null) {
            GlassIconButton(
                Lucide.Sparkles,
                stringResource(Res.string.profile_ai_button),
                onAskAi,
                Modifier.padding(end = 8.dp).expressiveGlass(CircleShape, elevation = 4.dp)
            )
        }
        Box {
            GlassIconButton(
                Lucide.EllipsisVertical,
                stringResource(Res.string.channel_page_more),
                onMenu,
                Modifier.expressiveGlass(CircleShape, elevation = 4.dp)
            )
            menu()
        }
    }
}
