package io.rudione.chatone.presentation.broadcast

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.stream_dashboard_section_tags
import chatone.composeapp.generated.resources.stream_dashboard_tag_add
import chatone.composeapp.generated.resources.stream_dashboard_tag_duplicate
import chatone.composeapp.generated.resources.stream_dashboard_tag_full
import chatone.composeapp.generated.resources.stream_dashboard_tag_invalid
import chatone.composeapp.generated.resources.stream_dashboard_tag_placeholder
import chatone.composeapp.generated.resources.stream_dashboard_tag_remove
import chatone.composeapp.generated.resources.stream_dashboard_tags_empty
import io.rudione.chatone.domain.broadcast.BroadcastRules
import io.rudione.chatone.domain.broadcast.BroadcastSettings
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Plus
import io.rudione.chatone.icons.lucide.Tag
import io.rudione.chatone.icons.lucide.X
import io.rudione.chatone.presentation.components.ChatoneTextField
import io.rudione.chatone.presentation.components.ControlMotion
import io.rudione.chatone.presentation.components.LocalControlMotion
import io.rudione.chatone.presentation.components.workspace.SectionCard
import io.rudione.chatone.presentation.components.workspace.WorkspaceSuccess
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DashboardTagsCard(
    state: StreamDashboardState,
    base: BroadcastSettings,
    draft: BroadcastSettings,
    send: (StreamDashboardEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val baseTags = remember(base.tags) { base.tags.mapTo(HashSet()) { it.lowercase() } }
    SectionCard(
        modifier = modifier,
        title = stringResource(Res.string.stream_dashboard_section_tags),
        icon = Lucide.Tag,
        trailing = {
            ChangedMark(draft.tags != base.tags)
            Spacer(Modifier.width(6.dp))
            Text(
                "${draft.tags.size} / ${BroadcastRules.MAX_TAGS}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
            FlowRow(
                Modifier.fillMaxWidth().animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (draft.tags.isEmpty()) {
                    Text(
                        stringResource(Res.string.stream_dashboard_tags_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
                draft.tags.forEach { tag ->
                    key(tag.lowercase()) {
                        TagChip(tag, fresh = tag.lowercase() !in baseTags) { send(StreamDashboardEvent.RemoveTag(tag)) }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            TagInput(state, send)
            TagHintLine(state.tagHint)
        }
    }
}

@Composable
private fun TagInput(state: StreamDashboardState, send: (StreamDashboardEvent) -> Unit) {
    val ready = BroadcastRules.normalizeTag(state.tagInput).isNotEmpty()
    Row(verticalAlignment = Alignment.CenterVertically) {
        ChatoneTextField(
            value = state.tagInput,
            onValueChange = { send(StreamDashboardEvent.EditTagInput(it)) },
            modifier = Modifier.weight(1f),
            placeholder = stringResource(Res.string.stream_dashboard_tag_placeholder),
            isError = state.tagHint != null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { send(StreamDashboardEvent.AddTag) })
        )
        Spacer(Modifier.width(8.dp))
        AddTagButton(enabled = ready) { send(StreamDashboardEvent.AddTag) }
    }
}

@Composable
private fun AddTagButton(enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (enabled) scheme.primary else scheme.surfaceContainerHighest, tween(160), label = "tagAddFill")
    val tint by animateColorAsState(if (enabled) scheme.onPrimary else scheme.onSurfaceVariant, tween(160), label = "tagAddTint")
    Box(
        Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .drawBehind { drawRect(fill) }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default),
        contentAlignment = Alignment.Center
    ) {
        Icon(Lucide.Plus, stringResource(Res.string.stream_dashboard_tag_add), Modifier.size(18.dp), tint = tint)
    }
}

@Composable
private fun TagHintLine(hint: TagHint?) {
    AnimatedContent(
        targetState = hint,
        transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
        label = "tagHint"
    ) { shown ->
        val text = when (shown) {
            TagHint.INVALID -> stringResource(Res.string.stream_dashboard_tag_invalid)
            TagHint.DUPLICATE -> stringResource(Res.string.stream_dashboard_tag_duplicate)
            TagHint.FULL -> stringResource(Res.string.stream_dashboard_tag_full)
            null -> null
        }
        if (text != null) {
            Text(
                text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 4.dp, start = 2.dp)
            )
        } else {
            Spacer(Modifier.height(0.dp))
        }
    }
}

@Composable
private fun TagChip(tag: String, fresh: Boolean, onRemove: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val accent = if (fresh) WorkspaceSuccess else scheme.onSurfaceVariant
    val fill by animateColorAsState(
        if (fresh) WorkspaceSuccess.copy(alpha = if (hovered) 0.24f else 0.16f)
        else scheme.surfaceContainerHighest.copy(alpha = if (hovered) 1f else 0.8f),
        tween(140),
        label = "tagChipFill"
    )
    val animated = fresh && LocalControlMotion.current != ControlMotion.Reduced
    val pop = remember { Animatable(if (animated) 0.6f else 1f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium)) }
    Row(
        Modifier
            .graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            }
            .clip(CircleShape)
            .drawBehind { drawRect(fill) }
            .clickable(interaction, indication = null, role = Role.Button, onClick = onRemove)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(start = 11.dp, end = 7.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(tag, style = MaterialTheme.typography.labelLarge, color = scheme.onSurface, maxLines = 1)
        Icon(
            Lucide.X,
            stringResource(Res.string.stream_dashboard_tag_remove, tag),
            Modifier.padding(start = 4.dp).size(13.dp),
            tint = if (hovered) scheme.error else accent
        )
    }
}
