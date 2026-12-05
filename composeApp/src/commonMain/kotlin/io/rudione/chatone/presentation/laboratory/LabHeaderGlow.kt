package io.rudione.chatone.presentation.laboratory

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import io.rudione.chatone.presentation.components.expressive.MeshCoverage
import io.rudione.chatone.presentation.components.expressive.MeshGradient
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

private const val GLOW_ALPHA = 0.24f
private const val FALLBACK_ALPHA = 0.18f
private const val DRIFT = 0.05f
private const val ROWS = 2
private const val COLUMNS = 4

@Composable
internal fun LabHeaderGlow(pager: PagerState, tabs: List<LabTab>, modifier: Modifier = Modifier) {
    val palettes = remember(tabs) { tabs.map { it.glowPalette() } }
    val mesh = remember { MeshGradient(rows = ROWS, columns = COLUMNS, subdivisions = 6) }
    Spacer(
        modifier
            .graphicsLayer {}
            .drawWithCache {
                val height = size.height
                val fade = MeshCoverage { _, y ->
                    val t = (1f - y / height).coerceIn(0f, 1f)
                    t * t
                }
                onDrawBehind {
                    if (palettes.isEmpty()) return@onDrawBehind
                    val last = palettes.lastIndex
                    val position = (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, last.toFloat())
                    val from = floor(position).toInt().coerceIn(0, last)
                    val to = (from + 1).coerceAtMost(last)
                    val mix = position - from
                    if (!mesh.isSupported) {
                        val tint = lerp(palettes[from][0], palettes[to][0], mix)
                        drawRect(Brush.verticalGradient(listOf(tint.copy(alpha = FALLBACK_ALPHA), Color.Transparent)))
                        return@onDrawBehind
                    }
                    val drift = sin(position * PI.toFloat()) * DRIFT
                    for (row in 0..ROWS) {
                        for (column in 0..COLUMNS) {
                            val slot = (column + row) % LAB_GLOW_PALETTE_SIZE
                            val tint = lerp(palettes[from][slot], palettes[to][slot], mix)
                            val sway = if (column in 1 until COLUMNS) drift * if (column % 2 == 0) 1f else -1f else 0f
                            mesh.setVertex(
                                row,
                                column,
                                Offset(column.toFloat() / COLUMNS + sway, row.toFloat() / ROWS),
                                tint.copy(alpha = if (row == ROWS) 0f else 0.9f)
                            )
                        }
                    }
                    with(mesh) { drawMesh(alpha = GLOW_ALPHA, coverage = fade) }
                }
            }
    )
}
