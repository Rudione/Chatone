package io.rudione.chatone.presentation.broadcast

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.stream_dashboard_category_empty
import chatone.composeapp.generated.resources.stream_dashboard_category_none
import chatone.composeapp.generated.resources.stream_dashboard_category_search
import chatone.composeapp.generated.resources.stream_dashboard_section_category
import chatone.composeapp.generated.resources.stream_update_was
import coil3.compose.AsyncImage
import io.rudione.chatone.domain.broadcast.BroadcastSettings
import io.rudione.chatone.domain.profile.StreamCategory
import io.rudione.chatone.icons.lucide.Check
import io.rudione.chatone.icons.lucide.Gamepad2
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Search
import io.rudione.chatone.presentation.components.ChatoneTextField
import io.rudione.chatone.presentation.components.workspace.SectionCard
import org.jetbrains.compose.resources.stringResource

private val ArtShape = RoundedCornerShape(10.dp)
private val SmallArtShape = RoundedCornerShape(5.dp)

@Composable
internal fun DashboardCategoryCard(
    state: StreamDashboardState,
    base: BroadcastSettings,
    draft: BroadcastSettings,
    send: (StreamDashboardEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val changed = draft.category?.id != base.category?.id
    SectionCard(
        modifier = modifier,
        title = stringResource(Res.string.stream_dashboard_section_category),
        icon = Lucide.Gamepad2,
        trailing = { ChangedMark(changed) }
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CategoryHero(category = draft.category, previous = base.category?.takeIf { changed })
            ChatoneTextField(
                value = state.categoryQuery,
                onValueChange = { send(StreamDashboardEvent.SearchCategory(it)) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = stringResource(Res.string.stream_dashboard_category_search),
                leading = { Icon(Lucide.Search, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                trailing = if (state.searching) {
                    { CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp) }
                } else null
            )
            AnimatedVisibility(
                visible = state.categoryQuery.isNotBlank(),
                enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(160)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(120))
            ) {
                CategoryResults(
                    results = state.categoryResults,
                    selectedId = draft.category?.id,
                    searching = state.searching,
                    onPick = { send(StreamDashboardEvent.PickCategory(it)) }
                )
            }
        }
    }
}

@Composable
private fun CategoryHero(category: StreamCategory?, previous: StreamCategory?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        AnimatedContent(
            targetState = category,
            contentKey = { it?.id },
            transitionSpec = {
                (scaleIn(spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.82f) + fadeIn(tween(180))) togetherWith
                    (scaleOut(tween(160), targetScale = 0.9f) + fadeOut(tween(140)))
            },
            label = "dashboardCategoryArt"
        ) { shown ->
            BoxArt(shown?.artUrl.orEmpty(), width = 54.dp, height = 72.dp, shape = ArtShape)
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            AnimatedContent(
                targetState = category?.name?.takeIf { it.isNotBlank() },
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
                label = "dashboardCategoryName"
            ) { name ->
                Text(
                    name ?: stringResource(Res.string.stream_dashboard_category_none),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (name == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            AnimatedVisibility(
                visible = previous != null,
                enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(160))
            ) {
                val label = stringResource(Res.string.stream_update_was)
                Text(
                    buildAnnotatedString {
                        append(label)
                        append(' ')
                        withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(previous?.name.orEmpty()) }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CategoryResults(
    results: List<StreamCategory>,
    selectedId: String?,
    searching: Boolean,
    onPick: (StreamCategory) -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (results.isEmpty() && !searching) {
            Text(
                stringResource(Res.string.stream_dashboard_category_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
            )
        }
        results.forEach { category ->
            CategoryResultRow(category, selected = category.id == selectedId, onClick = { onPick(category) })
        }
    }
}

@Composable
private fun CategoryResultRow(category: StreamCategory, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val fill by animateColorAsState(
        when {
            selected -> scheme.primary.copy(alpha = 0.14f)
            hovered -> scheme.onSurface.copy(alpha = 0.06f)
            else -> scheme.onSurface.copy(alpha = 0f)
        },
        tween(140),
        label = "categoryRowFill"
    )
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .drawBehind { drawRect(fill) }
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BoxArt(category.artUrl, width = 27.dp, height = 36.dp, shape = SmallArtShape)
        Text(
            category.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
        )
        if (selected) Icon(Lucide.Check, null, Modifier.size(16.dp), tint = scheme.primary)
    }
}

@Composable
private fun BoxArt(url: String, width: Dp, height: Dp, shape: RoundedCornerShape) {
    Box(
        Modifier.size(width, height).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center
    ) {
        Icon(Lucide.Gamepad2, null, Modifier.size(width * 0.42f), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
        if (url.isNotEmpty()) {
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}
