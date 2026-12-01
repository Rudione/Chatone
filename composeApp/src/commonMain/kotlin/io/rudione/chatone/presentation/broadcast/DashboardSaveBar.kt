package io.rudione.chatone.presentation.broadcast

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.stream_dashboard_changes
import chatone.composeapp.generated.resources.stream_dashboard_reset
import chatone.composeapp.generated.resources.stream_dashboard_save
import io.rudione.chatone.icons.lucide.Check
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.presentation.components.expressive.PillButton
import io.rudione.chatone.presentation.components.expressive.PillTone
import io.rudione.chatone.presentation.components.expressive.expressiveGlass
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal val SaveBarHeight = 48.dp

@Composable
internal fun DashboardSaveBar(
    changes: Int,
    canSave: Boolean,
    saving: Boolean,
    onReset: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = changes > 0 || saving,
        enter = slideInVertically(spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) { it * 2 } + fadeIn(tween(160)),
        exit = slideOutVertically(tween(220)) { it * 2 } + fadeOut(tween(160)),
        modifier = modifier.padding(bottom = 16.dp, start = 16.dp, end = 16.dp)
    ) {
        Row(
            Modifier
                .expressiveGlass(RoundedCornerShape(50), elevation = 18.dp)
                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
            Spacer(Modifier.width(8.dp))
            AnimatedContent(
                targetState = changes,
                transitionSpec = {
                    val up = targetState > initialState
                    (slideInVertically(tween(200)) { if (up) it else -it } + fadeIn(tween(160))) togetherWith
                        (slideOutVertically(tween(160)) { if (up) -it else it } + fadeOut(tween(120)))
                },
                label = "dashboardChanges"
            ) { count ->
                Text(
                    pluralStringResource(Res.plurals.stream_dashboard_changes, count, count),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(14.dp))
            PillButton(
                text = stringResource(Res.string.stream_dashboard_reset),
                onClick = onReset,
                tone = PillTone.Ghost,
                enabled = !saving,
                height = SaveBarHeight - 12.dp
            )
            Spacer(Modifier.width(4.dp))
            PillButton(
                text = stringResource(Res.string.stream_dashboard_save),
                onClick = onSave,
                icon = Lucide.Check,
                enabled = canSave || saving,
                loading = saving,
                height = SaveBarHeight - 12.dp
            )
        }
    }
}
