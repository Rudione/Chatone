package io.rudione.chatone.presentation.components.workspace

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.rudione.chatone.presentation.components.ControlMotion
import io.rudione.chatone.presentation.components.LocalControlMotion
import io.rudione.chatone.presentation.components.expressive.MeshCoverage
import io.rudione.chatone.presentation.components.expressive.MeshGradient
import kotlin.math.cos
import kotlin.math.sin

val WorkspaceSuccess = Color(0xFF3FB950)

@Composable
fun HeaderGlow(pulseKey: Int, modifier: Modifier = Modifier, accents: List<Color>? = null) {
    val scheme = MaterialTheme.colorScheme
    val palette = accents ?: remember(scheme.primary, scheme.tertiary, scheme.secondary) {
        listOf(scheme.primary, scheme.tertiary, scheme.secondary, scheme.primary)
    }
    val pulse = remember { Animatable(0f) }
    val reduced = LocalControlMotion.current == ControlMotion.Reduced
    LaunchedEffect(pulseKey) {
        if (pulseKey == 0 || reduced) return@LaunchedEffect
        pulse.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        pulse.animateTo(0f, tween(1_400, easing = FastOutSlowInEasing))
    }
    val mesh = remember { MeshGradient(rows = 2, columns = 4, subdivisions = 6) }
    Box(
        modifier
            .graphicsLayer {}
            .drawWithCache {
                val height = size.height
                val fade = MeshCoverage { _, y ->
                    val t = (1f - y / height).coerceIn(0f, 1f)
                    t * t
                }
                onDrawBehind {
                    val energy = pulse.value
                    for (row in 0..2) {
                        for (column in 0..4) {
                            val wobble = if (row == 1 && column in 1..3) energy * 0.08f else 0f
                            val x = column / 4f + sin(column * 1.7f + energy * 3f) * wobble
                            val y = row / 2f + cos(column * 0.9f + energy * 2f) * wobble
                            val tint = palette[(column + row) % palette.size]
                            mesh.setVertex(row, column, Offset(x, y), tint.copy(alpha = if (row == 2) 0f else 0.9f))
                        }
                    }
                    with(mesh) { drawMesh(alpha = 0.16f + 0.2f * energy, coverage = fade) }
                }
            }
    )
}

@Composable
fun WorkspaceAvatar(
    url: String?,
    label: String,
    size: Dp,
    ring: Color,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    fill: Color = ring.copy(alpha = 0.18f)
) {
    Box(
        modifier
            .size(size)
            .drawBehind {
                if (shape == CircleShape) {
                    val stroke = 2.dp.toPx()
                    drawCircle(ring, radius = this.size.minDimension / 2f - stroke / 2f, style = Stroke(stroke))
                }
            }
            .padding(if (shape == CircleShape) 4.dp else 0.dp)
            .clip(shape)
            .background(fill),
        contentAlignment = Alignment.Center
    ) {
        if (url == null) {
            Text(
                label.take(1).uppercase(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        } else {
            AsyncImage(
                model = url,
                contentDescription = label,
                contentScale = if (shape == CircleShape) ContentScale.Crop else ContentScale.Fit,
                modifier = if (shape == CircleShape) Modifier.fillMaxSize() else Modifier.fillMaxSize().padding(size / 6)
            )
        }
    }
}

@Composable
fun FactPill(text: String, tint: Color, icon: ImageVector? = null, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(tint.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

@Composable
fun SkeletonBlock(width: Dp, height: Dp, modifier: Modifier = Modifier) {
    val reduced = LocalControlMotion.current == ControlMotion.Reduced
    val shimmer = if (reduced) null else rememberInfiniteTransition(label = "workspaceSkeleton")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(1_200, easing = LinearEasing)), label = "workspaceSkeletonSweep")
    val base = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    val glint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    Spacer(
        modifier
            .size(width, height)
            .graphicsLayer {}
            .clip(RoundedCornerShape(8.dp))
            .drawWithCache {
                val band = this.size.width * 0.6f
                val brush = Brush.horizontalGradient(listOf(Color.Transparent, glint, Color.Transparent), endX = band)
                onDrawBehind {
                    drawRect(base)
                    val t = shimmer?.value ?: return@onDrawBehind
                    translate(left = -band + (this.size.width + band) * t) { drawRect(brush, size = Size(band, this.size.height)) }
                }
            }
    )
}

@Composable
fun SkeletonRows(count: Int = 5, leadingShape: Shape = CircleShape, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(count) {
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                SkeletonBlock(42.dp, 42.dp, Modifier.clip(leadingShape))
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    SkeletonBlock(140.dp, 12.dp)
                    SkeletonBlock(220.dp, 10.dp)
                    SkeletonBlock(160.dp, 10.dp)
                }
            }
        }
    }
}

@Composable
fun LiveDot(pulseKey: Int, color: Color = WorkspaceSuccess) {
    val ring = remember { Animatable(1f) }
    LaunchedEffect(pulseKey) {
        if (pulseKey == 0) return@LaunchedEffect
        repeat(2) {
            ring.snapTo(0f)
            ring.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        }
    }
    Box(Modifier.size(14.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(14.dp)
                .graphicsLayer {
                    val t = ring.value
                    scaleX = 0.5f + 0.9f * t
                    scaleY = scaleX
                    alpha = (1f - t) * 0.7f
                }
                .clip(CircleShape)
                .background(color)
        )
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
    }
}

@Composable
fun CountBadge(count: Int?, tint: Color = MaterialTheme.colorScheme.primary, cap: Int = 999, empty: @Composable () -> Unit = {}) {
    AnimatedContent(
        targetState = count?.takeIf { it > 0 },
        transitionSpec = {
            val up = (targetState ?: 0) > (initialState ?: 0)
            (slideInVertically(tween(220)) { if (up) it else -it } + fadeIn(tween(180))) togetherWith
                (slideOutVertically(tween(180)) { if (up) -it else it } + fadeOut(tween(140)))
        },
        label = "workspaceCount"
    ) { shown ->
        if (shown == null) {
            empty()
        } else {
            Text(
                if (shown > cap) "$cap+" else shown.toString(),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(tint).padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}
