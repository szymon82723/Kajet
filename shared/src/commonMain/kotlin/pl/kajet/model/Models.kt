package pl.kajet.model

import kotlinx.serialization.Serializable

/** Logical page size (portrait A4). All stroke coordinates live in this space. */
const val PAGE_WIDTH = 1000f
const val PAGE_HEIGHT = 1414f

enum class PaperType(val label: String) {
    LINED("W linie"),
    GRID("Kratka"),
    DOTS("Kropki"),
    BLANK("Czysta"),
}

/** A subject = a top-level folder, e.g. "Matematyka". */
data class Subject(
    val id: Long,
    val name: String,
    val colorIndex: Int,
    val emoji: String,
    val shapeIndex: Int,
    val notebookCount: Int = 0,
)

data class Notebook(
    val id: Long,
    val subjectId: Long,
    val title: String,
    val paper: PaperType,
    val coverIndex: Int,
    val updatedAt: Long,
    val pageCount: Int = 0,
)

data class Page(
    val id: Long,
    val notebookId: Long,
    val position: Int,
    val paper: PaperType,
    val content: PageContent,
)

enum class StrokeKind { PEN, HIGHLIGHTER }

/**
 * A single ink stroke. [points] is flattened as x0, y0, p0, x1, y1, p1, … where p is pressure 0..1.
 * Using a flat array keeps the JSON small and parsing fast.
 */
@Serializable
class Stroke(
    val id: Long,
    val kind: StrokeKind,
    val color: Long,
    val width: Float,
    val points: FloatArray,
) {
    val pointCount: Int get() = points.size / 3
    fun x(i: Int) = points[i * 3]
    fun y(i: Int) = points[i * 3 + 1]
    fun p(i: Int) = points[i * 3 + 2]

    fun translated(dx: Float, dy: Float): Stroke {
        val out = points.copyOf()
        for (i in 0 until pointCount) {
            out[i * 3] += dx
            out[i * 3 + 1] += dy
        }
        return Stroke(id, kind, color, width, out)
    }

    fun recolored(newColor: Long) = Stroke(id, kind, newColor, width, points)
}

@Serializable
data class TextBox(
    val id: Long,
    val x: Float,
    val y: Float,
    val width: Float,
    val text: String,
    val fontSize: Float = 28f,
    val color: Long = 0xFF1B1B1F,
    /** Auto-placed text that fills the page line by line (and continues on the next page). */
    val flow: Boolean = false,
    /** Fixed line height in page units (snapped to the ruling); 0 = fontSize × 1.45. */
    val lineHeight: Float = 0f,
) {
    val effectiveLineHeight: Float get() = if (lineHeight > 0f) lineHeight else fontSize * 1.45f
}

/** A picture from the gallery, stored as a file in the app's private storage. */
@Serializable
data class ImageItem(
    val id: Long,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val file: String,
) {
    fun contains(px: Float, py: Float) = px in x..(x + width) && py in y..(y + height)
}

/** A simple grid table; every cell holds a single line of typed text. */
@Serializable
data class TableItem(
    val id: Long,
    val x: Float,
    val y: Float,
    val colWidths: List<Float>,
    val rowHeight: Float,
    val cells: List<List<String>>,
    val header: Boolean = true,
    val fontSize: Float = 22f,
) {
    val rows get() = cells.size
    val cols get() = colWidths.size
    val width get() = colWidths.sum()
    val height get() = rows * rowHeight
    fun contains(px: Float, py: Float) = px in x..(x + width) && py in y..(y + height)
    fun colX(c: Int) = x + colWidths.take(c).sum()

    /** (row, col) under a point in page units, or null. */
    fun cellAt(px: Float, py: Float): Pair<Int, Int>? {
        if (!contains(px, py)) return null
        val r = ((py - y) / rowHeight).toInt().coerceIn(0, rows - 1)
        var acc = x
        for (c in 0 until cols) { acc += colWidths[c]; if (px <= acc) return r to c }
        return r to cols - 1
    }

    fun withCell(r: Int, c: Int, text: String) =
        copy(cells = cells.mapIndexed { ri, row -> if (ri != r) row else row.mapIndexed { ci, v -> if (ci == c) text else v } })
}

@Serializable
data class PageContent(
    val strokes: List<Stroke> = emptyList(),
    val texts: List<TextBox> = emptyList(),
    val images: List<ImageItem> = emptyList(),
    val tables: List<TableItem> = emptyList(),
) {
    val searchText: String
        get() = (texts.map { it.text } + tables.flatMap { t -> t.cells.flatten() }.filter { it.isNotBlank() }).joinToString("\n")
    val isEmpty: Boolean get() = strokes.isEmpty() && texts.isEmpty() && images.isEmpty() && tables.isEmpty()
}

enum class ThemeMode(val label: String) { SYSTEM("Systemowy"), LIGHT("Jasny"), DARK("Ciemny") }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val fingerDrawing: Boolean = false,
)

sealed interface SearchHit {
    data class SubjectHit(val subject: Subject) : SearchHit
    data class NotebookHit(val notebook: Notebook, val subject: Subject) : SearchHit
    data class PageHit(val notebook: Notebook, val subject: Subject, val pageIndex: Int, val snippet: String) : SearchHit
}
