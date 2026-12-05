package io.rudione.chatone.presentation.main.components.sidebar.minirail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.main_expand_mini_rail
import io.rudione.chatone.icons.lucide.ChevronLeft
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.presentation.components.TactileIconButton
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MiniRailNub(metrics: MiniRailMetrics, attention: Boolean, onExpand: () -> Unit) {
    Box(Modifier.size(metrics.height), contentAlignment = Alignment.Center) {
        TactileIconButton(onClick = onExpand, size = metrics.height) { tint ->
            Icon(
                Lucide.ChevronLeft,
                contentDescription = stringResource(Res.string.main_expand_mini_rail),
                tint = tint,
                modifier = Modifier.size(metrics.icon)
            )
        }
        AttentionDot(attention)
    }
}

@Composable
private fun BoxScope.AttentionDot(visible: Boolean) {
    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)),
        exit = scaleOut(),
        modifier = Modifier.align(Alignment.TopStart).offset(x = 3.dp, y = 3.dp)
    ) {
        Box(
            Modifier
                .size(DOT)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(DOT_RING)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}

private val DOT = 8.dp
private val DOT_RING = 1.5.dp
