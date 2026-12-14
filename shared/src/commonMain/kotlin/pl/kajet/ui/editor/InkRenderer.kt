package pl.kajet.ui.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import pl.kajet.model.PAGE_HEIGHT
import pl.kajet.model.PAGE_WIDTH
import pl.kajet.model.PageContent
import pl.kajet.model.PaperType
import pl.kajet.model.Stroke
import pl.kajet.model.StrokeKind
import kotlin.math.hypot
import kotlin.math.max

const val HIGHLIGHTER_ALPHA = 0.38f
val PaperColor = Color(0xFFFFFFFF)
private val RuleColor = Color(0xFFB9D3EE)
private val GridColor = Color(0xFFCFDFF0)
private val DotColor = Color(0xFF9FB4CC)
private val MarginColor = Color(0xFFF0A6A6)

/** Line spacing of lined paper, ≈ 8 mm on A4. */
const val LINE_SPACING = 38f
/** Grid square, = 5 mm on A4. */
const val GRID_SPACING = PAGE_WIDTH / 42f
const val LINED_TOP = 120f
const val MARGIN_X = 110f

fun widthFactor(pressure: Float) = 0.35f + 0.85f * pressure.coerceIn(0f, 1f)

/**
 * Builds a filled outline for a pressure-sensitive pen stroke. Each sample gets a half-width from
 * its pressure; the two offset sides are joined with quadratic curves through mid-points, and the
 * ends are rounded with circles. Works on a flat [x, y, p] array in page units.
 */
fun buildPenPath(points: FloatArray, count: Int, baseWidth: Float, path: Path = Path()): Path {
    path.rewind()
    path.fillType = PathFillType.NonZero
    if (count == 0) return path
    if (count == 1) {
        val r = baseWidth * widthFactor(points[2]) / 2f
        path.addOval(Rect(Offset(points[0], points[1]), r))
        return path
    }
    val lx = FloatArray(count); val ly = FloatArray(count)
    val rx = FloatArray(count); val ry = FloatArray(count)
    for (i in 0 until count) {
        val px = points[i * 3]; val py = points[i * 3 + 1]
        val a = max(0, i - 1); val b = minOf(count - 1, i + 1)
        var tx = points[b * 3] - points[a * 3]
        var ty = points[b * 3 + 1] - points[a * 3 + 1]
        val len = hypot(tx, ty)
        if (len < 1e-4f) { tx = 1f; ty = 0f } else { tx /= len; ty /= len }
        val hw = baseWidth * widthFactor(points[i * 3 + 2]) / 2f
        lx[i] = px - ty * hw; ly[i] = py + tx * hw
        rx[i] = px + ty * hw; ry[i] = py - tx * hw
    }
    path.moveTo(lx[0], ly[0])
    for (i in 1 until count - 1) {
        path.quadraticTo(lx[i], ly[i], (lx[i] + lx[i + 1]) / 2f, (ly[i] + ly[i + 1]) / 2f)
    }
    path.lineTo(lx[count - 1], ly[count - 1])
    path.lineTo(rx[count - 1], ry[count - 1])
    for (i in count - 2 downTo 1) {
        path.quadraticTo(rx[i], ry[i], (rx[i] + rx[i - 1]) / 2f, (ry[i] + ry[i - 1]) / 2f)
    }
    path.lineTo(rx[0], ry[0])
    path.close()
    val r0 = baseWidth * widthFactor(points[2]) / 2f
    val rn = baseWidth * widthFactor(points[(count - 1) * 3 + 2]) / 2f
    path.addOval(Rect(Offset(points[0], points[1]), r0))
    path.addOval(Rect(Offset(points[(count - 1) * 3], points[(count - 1) * 3 + 1]), rn))
    return path
}

/** Smooth centre-line path (used for the highlighter and the lasso). */
fun buildCenterPath(points: FloatArray, count: Int, stride: Int = 3, path: Path = Path()): Path {
    path.rewind()
    if (count == 0) return path
    path.moveTo(points[0], points[1])
    if (count == 1) { path.lineTo(points[0] + 0.1f, points[1]); return path }
    for (i in 1 until count - 1) {
        val x = points[i * stride]; val y = points[i * stride + 1]
        val nx = points[(i + 1) * stride]; val ny = points[(i + 1) * stride + 1]
        path.quadraticTo(x, y, (x + nx) / 2f, (y + ny) / 2f)
    }
    path.lineTo(points[(count - 1) * stride], points[(count - 1) * stride + 1])
    return path
}

/** Caches built paths per stroke instance (strokes are immutable, so identity is a safe key). */
class InkCache {
    private val map = HashMap<Stroke, Path>()
    fun pathFor(stroke: Stroke): Path = map.getOrPut(stroke) {
        if (stroke.kind == StrokeKind.PEN) buildPenPath(stroke.points, stroke.pointCount, stroke.width)
        else buildCenterPath(stroke.points, stroke.pointCount)
    }
    fun prune(alive: List<Stroke>) {
        if (map.size > alive.size * 2 + 32) {
            val keep = alive.toHashSet()
            map.keys.retainAll(keep)
        }
    }
}

/** Draws in page units – call inside `scale(pxPerUnit, Offset.Zero)`. */
fun DrawScope.drawPaperUnits(paper: PaperType) {
    drawRect(PaperColor, size = Size(PAGE_WIDTH, PAGE_HEIGHT))
    when (paper) {
        PaperType.LINED -> {
            var y = LINED_TOP
            while (y < PAGE_HEIGHT - 40f) {
                drawLine(RuleColor, Offset(0f, y), Offset(PAGE_WIDTH, y), strokeWidth = 1.4f)
                y += LINE_SPACING
            }
            drawLine(MarginColor, Offset(MARGIN_X, 0f), Offset(MARGIN_X, PAGE_HEIGHT), strokeWidth = 1.6f)
        }
        PaperType.GRID -> {
            var x = GRID_SPACING
            while (x < PAGE_WIDTH) {
                drawLine(GridColor, Offset(x, 0f), Offset(x, PAGE_HEIGHT), strokeWidth = 1f); x += GRID_SPACING
            }
            var y = GRID_SPACING
            while (y < PAGE_HEIGHT) {
                drawLine(GridColor, Offset(0f, y), Offset(PAGE_WIDTH, y), strokeWidth = 1f); y += GRID_SPACING
            }
        }
        PaperType.DOTS -> {
            var y = GRID_SPACING
            while (y < PAGE_HEIGHT) {
                var x = GRID_SPACING
                while (x < PAGE_WIDTH) { drawCircle(DotColor, 1.7f, Offset(x, y)); x += GRID_SPACING }
                y += GRID_SPACING
            }
        }
        PaperType.BLANK -> Unit
    }
}

fun DrawScope.drawStrokeUnits(stroke: Stroke, path: Path) {
    val color = Color(stroke.color)
    if (stroke.kind == StrokeKind.PEN) {
        drawPath(path, color)
    } else {
        drawPath(
            path,
            color.copy(alpha = HIGHLIGHTER_ALPHA),
            style = DrawStroke(width = stroke.width, cap = StrokeCap.Square, join = StrokeJoin.Round),
        )
    }
}

/** Highlighters go under the ink, like on real paper. */
fun DrawScope.drawStrokesUnits(strokes: List<Stroke>, cache: InkCache) {
    for (s in strokes) if (s.kind == StrokeKind.HIGHLIGHTER) drawStrokeUnits(s, cache.pathFor(s))
    for (s in strokes) if (s.kind == StrokeKind.PEN) drawStrokeUnits(s, cache.pathFor(s))
}

/**
 * Full page render used for PDF export (and thumbnails). [size] is the output size; the page is
 * scaled to fit its width.
 */
fun DrawScope.drawWholePage(paper: PaperType, content: PageContent, textMeasurer: TextMeasurer) {
    val k = size.width / PAGE_WIDTH
    val cache = InkCache()
    clipRect {
        scale(k, Offset.Zero) {
            drawPaperUnits(paper)
            drawImagesUnits(content.images)
            content.tables.forEach { drawTableGridUnits(it) }
            drawStrokesUnits(content.strokes, cache)
        }
        for (t in content.tables) {
            val style = TextStyle(color = TableTextColor, fontSize = (t.fontSize * k / density / fontScale).sp)
            for (r in 0 until t.rows) for (c in 0 until t.cols) {
                val text = t.cells[r][c]
                if (text.isBlank()) continue
                val cellStyle = if (t.header && r == 0) style.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) else style
                val layout = textMeasurer.measure(
                    text, cellStyle, maxLines = 1,
                    constraints = Constraints(maxWidth = ((t.colWidths[c] - 2 * TABLE_PAD) * k).toInt().coerceAtLeast(1)),
                )
                val top = (t.y + r * t.rowHeight) * k + (t.rowHeight * k - layout.size.height) / 2f
                drawText(layout, topLeft = Offset((t.colX(c) + TABLE_PAD) * k, top))
            }
        }
        for (t in content.texts) {
            if (t.text.isBlank()) continue
            val style = textBoxStyle(t, k / density / fontScale)
            val layout = textMeasurer.measure(
                t.text, style,
                constraints = Constraints(maxWidth = (t.width * k).toInt().coerceAtLeast(1)),
            )
            drawText(layout, topLeft = Offset(t.x * k, t.y * k))
        }
    }
}

/**
 * Text style for a text box. [spPerUnit] converts page units to sp. Line height is fixed and the
 * glyphs sit at the bottom of each line, so on lined paper the letters rest on the rules.
 */
fun textBoxStyle(t: pl.kajet.model.TextBox, spPerUnit: Float) = TextStyle(
    color = Color(t.color),
    fontSize = (t.fontSize * spPerUnit).sp,
    lineHeight = (t.effectiveLineHeight * spPerUnit).sp,
    lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
        alignment = if (t.flow) androidx.compose.ui.text.style.LineHeightStyle.Alignment.Bottom
        else androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
        trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.None,
    ),
)

// ---------- Images & tables ----------

val TableLineColor = Color(0xFF55657F)
val TableHeaderColor = Color(0xFFE3EBF7)
val TableTextColor = Color(0xFF1B1B1F)
const val TABLE_PAD = 8f

fun DrawScope.drawImagesUnits(images: List<pl.kajet.model.ImageItem>) {
    for (img in images) {
        val bmp = pl.kajet.platform.ImageCache.get(img.file)
        if (bmp == null) {
            drawRect(Color(0xFFE0E0E0), Offset(img.x, img.y), Size(img.width, img.height))
            continue
        }
        drawImage(
            bmp,
            dstOffset = androidx.compose.ui.unit.IntOffset(img.x.toInt(), img.y.toInt()),
            dstSize = androidx.compose.ui.unit.IntSize(img.width.toInt(), img.height.toInt()),
        )
    }
}

fun DrawScope.drawTableGridUnits(t: pl.kajet.model.TableItem) {
    val w = t.width
    drawRect(Color.White.copy(alpha = 0.75f), Offset(t.x, t.y), Size(w, t.height))
    if (t.header) drawRect(TableHeaderColor, Offset(t.x, t.y), Size(w, t.rowHeight))
    for (r in 0..t.rows) {
        val y = t.y + r * t.rowHeight
        drawLine(TableLineColor, Offset(t.x, y), Offset(t.x + w, y), strokeWidth = if (r == 0 || r == t.rows) 2.4f else 1.4f)
    }
    for (c in 0..t.cols) {
        val x = t.colX(c)
        drawLine(TableLineColor, Offset(x, t.y), Offset(x, t.y + t.height), strokeWidth = if (c == 0 || c == t.cols) 2.4f else 1.4f)
    }
}

// ---------- Geometry helpers for erasing / lasso ----------

fun strokeHitsCircle(stroke: Stroke, cx: Float, cy: Float, radius: Float): Boolean {
    val r = radius + stroke.width / 2f
    val r2 = r * r
    val n = stroke.pointCount
    for (i in 0 until n) {
        val dx = stroke.x(i) - cx; val dy = stroke.y(i) - cy
        if (dx * dx + dy * dy <= r2) return true
        if (i > 0) {
            // distance to segment
            val ax = stroke.x(i - 1); val ay = stroke.y(i - 1)
            val bx = stroke.x(i); val by = stroke.y(i)
            val vx = bx - ax; val vy = by - ay
            val len2 = vx * vx + vy * vy
            if (len2 > 0f) {
                val t = (((cx - ax) * vx + (cy - ay) * vy) / len2).coerceIn(0f, 1f)
                val px = ax + t * vx - cx; val py = ay + t * vy - cy
                if (px * px + py * py <= r2) return true
            }
        }
    }
    return false
}

fun pointInPolygon(x: Float, y: Float, poly: FloatArray, count: Int): Boolean {
    var inside = false
    var j = count - 1
    for (i in 0 until count) {
        val xi = poly[i * 2]; val yi = poly[i * 2 + 1]
        val xj = poly[j * 2]; val yj = poly[j * 2 + 1]
        if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
        j = i
    }
    return inside
}

fun strokeBounds(stroke: Stroke): Rect {
    var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
    for (i in 0 until stroke.pointCount) {
        minX = minOf(minX, stroke.x(i)); maxX = maxOf(maxX, stroke.x(i))
        minY = minOf(minY, stroke.y(i)); maxY = maxOf(maxY, stroke.y(i))
    }
    val pad = stroke.width
    return Rect(minX - pad, minY - pad, maxX + pad, maxY + pad)
}
