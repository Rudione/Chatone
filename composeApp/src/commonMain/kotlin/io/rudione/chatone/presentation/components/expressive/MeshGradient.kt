package io.rudione.chatone.presentation.components.expressive

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.VertexMode
import androidx.compose.ui.graphics.Vertices
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import io.rudione.chatone.util.system.isVertexMeshSupported
import kotlin.math.roundToInt

fun interface MeshCoverage {
    fun at(x: Float, y: Float): Float
}

class MeshGradient(
    val rows: Int,
    val columns: Int,
    private val subdivisions: Int = 4,
    private val rowSubdivisions: Int = subdivisions
) {

    private val controlColumns = columns + 1
    private val controlRows = rows + 1
    private val control = FloatArray(controlRows * controlColumns * CHANNELS)
    private val fineColumns = columns * subdivisions + 1
    private val fineRows = rows * rowSubdivisions + 1
    private val columnPass = FloatArray(controlRows * fineColumns * CHANNELS)
    private val columnTaps = Taps(columns, subdivisions)
    private val rowTaps = Taps(rows, rowSubdivisions)
    private val paint = Paint().apply { color = Color.White }
    private val vertices: Vertices = buildVertices()

    val isSupported: Boolean get() = isVertexMeshSupported

    fun setVertex(row: Int, column: Int, position: Offset, color: Color) {
        val base = (row * controlColumns + column) * CHANNELS
        val alpha = color.alpha
        control[base] = position.x
        control[base + 1] = position.y
        control[base + 2] = color.red * alpha
        control[base + 3] = color.green * alpha
        control[base + 4] = color.blue * alpha
        control[base + 5] = alpha
    }

    fun DrawScope.drawMesh(
        area: Rect = Rect(Offset.Zero, size),
        alpha: Float = 1f,
        coverage: MeshCoverage? = null,
        blendMode: BlendMode = BlendMode.SrcOver
    ) {
        if (!isSupported || alpha <= 0f) return
        interpolateColumns()
        interpolateRows(area, alpha.coerceIn(0f, 1f), coverage)
        paint.blendMode = blendMode
        drawIntoCanvas { it.drawVertices(vertices, BlendMode.Modulate, paint) }
    }

    private fun interpolateColumns() {
        for (row in 0 until controlRows) {
            for (fine in 0 until fineColumns) {
                val out = (row * fineColumns + fine) * CHANNELS
                for (channel in 0 until CHANNELS) {
                    var sum = 0f
                    for (tap in 0 until TAPS) {
                        val column = columnTaps.index[fine * TAPS + tap]
                        sum += columnTaps.weight[fine * TAPS + tap] * control[(row * controlColumns + column) * CHANNELS + channel]
                    }
                    columnPass[out + channel] = sum
                }
            }
        }
    }

    private fun interpolateRows(area: Rect, alpha: Float, coverage: MeshCoverage?) {
        val positions = vertices.positions
        val colors = vertices.colors
        for (fineRow in 0 until fineRows) {
            for (fine in 0 until fineColumns) {
                var x = 0f
                var y = 0f
                var r = 0f
                var g = 0f
                var b = 0f
                var a = 0f
                for (tap in 0 until TAPS) {
                    val weight = rowTaps.weight[fineRow * TAPS + tap]
                    val source = (rowTaps.index[fineRow * TAPS + tap] * fineColumns + fine) * CHANNELS
                    x += weight * columnPass[source]
                    y += weight * columnPass[source + 1]
                    r += weight * columnPass[source + 2]
                    g += weight * columnPass[source + 3]
                    b += weight * columnPass[source + 4]
                    a += weight * columnPass[source + 5]
                }
                val vertex = fineRow * fineColumns + fine
                val px = area.left + x * area.width
                val py = area.top + y * area.height
                positions[vertex * 2] = px
                positions[vertex * 2 + 1] = py
                val mask = coverage?.at(px, py) ?: 1f
                colors[vertex] = argb(r, g, b, a.coerceIn(0f, 1f) * alpha * mask, a)
            }
        }
    }

    private fun argb(r: Float, g: Float, b: Float, alpha: Float, coverage: Float): Int {
        if (alpha <= 0f || coverage <= 0f) return 0
        val inverse = 1f / coverage
        return (channel(alpha) shl 24) or
            (channel(r * inverse) shl 16) or
            (channel(g * inverse) shl 8) or
            channel(b * inverse)
    }

    private fun channel(value: Float): Int = (value.coerceIn(0f, 1f) * 255f).roundToInt()

    private fun buildVertices(): Vertices {
        val count = fineRows * fineColumns
        val indices = ArrayList<Int>((fineRows - 1) * (fineColumns - 1) * 6)
        for (row in 0 until fineRows - 1) {
            for (column in 0 until fineColumns - 1) {
                val topLeft = row * fineColumns + column
                val bottomLeft = topLeft + fineColumns
                indices += topLeft
                indices += topLeft + 1
                indices += bottomLeft
                indices += topLeft + 1
                indices += bottomLeft + 1
                indices += bottomLeft
            }
        }
        val zero = List(count) { Offset.Zero }
        return Vertices(VertexMode.Triangles, zero, zero, List(count) { Color.Transparent }, indices)
    }

    private class Taps(segments: Int, subdivisions: Int) {
        val index = IntArray((segments * subdivisions + 1) * TAPS)
        val weight = FloatArray((segments * subdivisions + 1) * TAPS)

        init {
            val last = segments
            for (fine in 0..segments * subdivisions) {
                val u = fine.toFloat() / subdivisions
                val start = u.toInt().coerceAtMost(segments - 1)
                val t = u - start
                val t2 = t * t
                val t3 = t2 * t
                val weights = floatArrayOf(
                    -0.5f * t3 + t2 - 0.5f * t,
                    1.5f * t3 - 2.5f * t2 + 1f,
                    -1.5f * t3 + 2f * t2 + 0.5f * t,
                    0.5f * t3 - 0.5f * t2
                )
                for (tap in 0 until TAPS) {
                    index[fine * TAPS + tap] = (start - 1 + tap).coerceIn(0, last)
                    weight[fine * TAPS + tap] = weights[tap]
                }
            }
        }
    }

    private companion object {
        const val CHANNELS = 6
        const val TAPS = 4
    }
}
