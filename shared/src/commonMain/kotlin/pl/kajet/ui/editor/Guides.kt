package pl.kajet.ui.editor

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class GuideType { RULER, SET_SQUARE }

/** One straight edge of a guide, in screen pixels. [outward] is the unit normal pointing away from the guide. */
data class GuideEdge(val a: Offset, val b: Offset, val outward: Offset)

/**
 * A ruler or set square lying on the page. Lives in screen space (it stays put while the page
 * scrolls, like a real ruler on the desk); fingers move/rotate it, the pen draws along its edges.
 */
@Stable
class GuideState {
    var type by mutableStateOf<GuideType?>(null)
    var center by mutableStateOf(Offset.Zero)
    var angle by mutableFloatStateOf(0f) // degrees
    /** Physical size: ruler length & width, set square leg, in px (set from dp by the screen). */
    var length = 0f
    var thickness = 0f

    fun toggle(t: GuideType, viewportCenter: Offset) {
        if (type == t) { type = null; return }
        type = t
        center = viewportCenter
        angle = 0f
    }

    /** Local (unrotated, centred) vertices. */
    private fun localVertices(): List<Offset> = when (type) {
        GuideType.RULER -> listOf(
            Offset(-length / 2, -thickness / 2), Offset(length / 2, -thickness / 2),
            Offset(length / 2, thickness / 2), Offset(-length / 2, thickness / 2),
        )
        GuideType.SET_SQUARE -> {
            // Right isosceles triangle (45°), right angle bottom-left; centred on its centroid.
            val s = length * 0.55f
            val c = Offset(s / 3, -s / 3)
            listOf(Offset(0f, 0f) - c, Offset(s, 0f) - c, Offset(0f, -s) - c)
        }
        null -> emptyList()
    }

    fun vertices(): List<Offset> {
        val rad = angle * PI.toFloat() / 180f
        val cs = cos(rad); val sn = sin(rad)
        return localVertices().map { v -> center + Offset(v.x * cs - v.y * sn, v.x * sn + v.y * cs) }
    }

    /** Edges the pen can follow (the ruler's short ends are not used). */
    fun edges(): List<GuideEdge> {
        val v = vertices()
        if (v.isEmpty()) return emptyList()
        val idx = when (type) {
            GuideType.RULER -> listOf(0 to 1, 2 to 3)
            else -> listOf(0 to 1, 1 to 2, 2 to 0)
        }
        return idx.map { (i, j) ->
            val a = v[i]; val b = v[j]
            val d = b - a
            val len = d.getDistance().coerceAtLeast(1e-3f)
            var n = Offset(-d.y / len, d.x / len)
            // Make the normal point away from the centre.
            val mid = (a + b) / 2f
            if ((mid - center).dot(n) < 0f) n = -n
            GuideEdge(a, b, n)
        }
    }

    fun contains(p: Offset): Boolean {
        val v = vertices()
        if (v.isEmpty()) return false
        var inside = false
        var j = v.size - 1
        for (i in v.indices) {
            if ((v[i].y > p.y) != (v[j].y > p.y) && p.x < (v[j].x - v[i].x) * (p.y - v[i].y) / (v[j].y - v[i].y) + v[i].x) inside = !inside
            j = i
        }
        return inside
    }

    /** Nearest edge if [p] is on the guide or within [reach] px of an edge. */
    fun snapEdge(p: Offset, reach: Float): GuideEdge? {
        if (type == null) return null
        val inside = contains(p)
        return edges()
            .map { it to segmentDistance(p, it.a, it.b) }
            .filter { inside || it.second <= reach }
            .minByOrNull { it.second }?.first
    }
}

private fun Offset.dot(o: Offset) = x * o.x + y * o.y

private fun segmentDistance(p: Offset, a: Offset, b: Offset): Float {
    val ab = b - a
    val len2 = ab.dot(ab)
    val t = if (len2 == 0f) 0f else ((p - a).dot(ab) / len2).coerceIn(0f, 1f)
    return (p - (a + ab * t)).getDistance()
}

/** Projects [p] onto the edge line, shifted outward by [gap] px so the ink sits against the edge. */
fun GuideEdge.project(p: Offset, gap: Float): Offset {
    val ab = b - a
    val len = ab.getDistance().coerceAtLeast(1e-3f)
    val u = ab / len
    val t = (p - a).dot(u)
    return a + u * t + outward * gap
}

/** Draws the guide: translucent body, mm/cm scale in page millimetres, angle readout. */
fun DrawScope.drawGuide(
    g: GuideState,
    pxPerMm: Float,
    body: Color,
    edge: Color,
    ink: Color,
    measurer: TextMeasurer,
) {
    val v = g.vertices()
    if (v.size < 3) return
    val path = Path().apply { moveTo(v[0].x, v[0].y); v.drop(1).forEach { lineTo(it.x, it.y) }; close() }
    drawPath(path, body)
    drawPath(path, edge, style = DrawStroke(width = 3f))

    // Scale along each drawable edge (from its start), mm ticks, numbers every cm.
    val label = TextStyle(color = ink, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    g.edges().forEachIndexed { ei, e ->
        if (g.type == GuideType.SET_SQUARE && ei == 1) return@forEachIndexed // no scale on the hypotenuse
        val d = e.b - e.a
        val len = d.getDistance()
        val u = d / len
        val inward = -e.outward
        if (pxPerMm < 1.5f) return@forEachIndexed
        var mm = 0
        while (mm * pxPerMm <= len) {
            val base = e.a + u * (mm * pxPerMm)
            val tick = when { mm % 10 == 0 -> 22f; mm % 5 == 0 -> 15f; else -> 8f }
            drawLine(ink, base, base + inward * tick, strokeWidth = if (mm % 10 == 0) 2f else 1.2f)
            if (mm % 10 == 0 && g.type == GuideType.RULER && ei == 0) {
                val layout = measurer.measure("${mm / 10}", label)
                val pos = base + inward * 34f - Offset(layout.size.width / 2f, layout.size.height / 2f)
                drawText(layout, topLeft = pos)
            }
            mm++
        }
    }
    // Angle readout in the middle
    val deg = ((g.angle % 360f) + 360f) % 360f
    val shown = if (deg > 180f) deg - 360f else deg
    val text = "${abs(shown).roundToInt()}°"
    val layout = measurer.measure(text, TextStyle(color = ink, fontSize = 16.sp, fontWeight = FontWeight.Bold))
    drawText(layout, topLeft = g.center - Offset(layout.size.width / 2f, layout.size.height / 2f))
}

/** Rotation snaps to 0°, 15°, 30°, 45° … when close, so horizontal/vertical lines are easy. */
fun snapAngle(a: Float): Float {
    val step = 15f
    val nearest = (a / step).roundToInt() * step
    return if (abs(a - nearest) < 2.5f) nearest else a
}
