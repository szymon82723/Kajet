package pl.kajet.ui.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import pl.kajet.data.NotesRepository
import pl.kajet.di.AppContainer
import pl.kajet.model.AppSettings
import pl.kajet.model.Notebook
import pl.kajet.model.PAGE_HEIGHT
import pl.kajet.model.PAGE_WIDTH
import pl.kajet.model.PageContent
import pl.kajet.model.PaperType
import pl.kajet.model.Stroke
import pl.kajet.model.StrokeKind
import pl.kajet.model.Subject
import pl.kajet.model.TextBox
import pl.kajet.platform.exportAndSharePdf
import pl.kajet.ui.theme.HighlighterColors
import pl.kajet.ui.theme.InkColors
import kotlin.random.Random

enum class Tool(val label: String) {
    PEN("Pióro"),
    HIGHLIGHTER("Zakreślacz"),
    ERASER("Gumka"),
    LASSO("Zaznacz"),
    TEXT("Tekst"),
}

enum class PenSize(val label: String, val width: Float) {
    FINE("Cienki", 2.4f),
    MEDIUM("Średni", 3.6f),
    BOLD("Gruby", 6f),
}

class PageState(val id: Long, paper: PaperType, content: PageContent) {
    var paper by mutableStateOf(paper)
    var content by mutableStateOf(content)
    val ink = InkCache()
}

/** Selection made with the lasso, always on a single page. */
data class Selection(
    val pageIndex: Int,
    val strokeIds: Set<Long>,
    val textIds: Set<Long>,
    val bounds: Rect,
    val imageIds: Set<Long> = emptySet(),
    val tableIds: Set<Long> = emptySet(),
) {
    /** A lone image can be resized with the corner handle. */
    val singleImage: Long? get() = if (imageIds.size == 1 && strokeIds.isEmpty() && textIds.isEmpty() && tableIds.isEmpty()) imageIds.first() else null
}

/** The table cell being typed into. */
data class CellRef(val pageIndex: Int, val tableId: Long, val row: Int, val col: Int)

data class ScrollTarget(val page: Int, val y: Float)

/** Where flowing text may go on a page of a given paper type. */
data class FlowLayout(val x: Float, val firstLineTop: Float, val lineHeight: Float, val fontSize: Float, val bottom: Float) {
    val width get() = PAGE_WIDTH - x - 50f
    fun lineIndexAt(y: Float) = ((y - firstLineTop) / lineHeight).toInt()
    fun lineTop(i: Int) = firstLineTop + i * lineHeight
    val lineCount get() = ((bottom - firstLineTop) / lineHeight).toInt()
}

fun flowLayoutFor(paper: PaperType): FlowLayout = when (paper) {
    // Each text line is the band right above a rule; letters sit on the rule.
    PaperType.LINED -> FlowLayout(
        x = MARGIN_X + 14f, firstLineTop = LINED_TOP - LINE_SPACING, lineHeight = LINE_SPACING,
        fontSize = 25f, bottom = PAGE_HEIGHT - 40f,
    )
    // Two grid squares per line, like writing in a squared school notebook.
    else -> FlowLayout(
        x = GRID_SPACING * 2, firstLineTop = GRID_SPACING * 2, lineHeight = GRID_SPACING * 2,
        fontSize = 27f, bottom = PAGE_HEIGHT - GRID_SPACING * 2,
    )
}

private data class Edit(val pageId: Long, val before: PageContent, val after: PageContent)

fun newId(): Long = Random.nextLong(1, Long.MAX_VALUE)

class EditorViewModel(
    private val notebookId: Long,
    private val repo: NotesRepository = AppContainer.repository,
) : ViewModel() {

    var loading by mutableStateOf(true); private set
    var notebook by mutableStateOf<Notebook?>(null); private set
    var subject by mutableStateOf<Subject?>(null); private set
    val pages = mutableStateListOf<PageState>()

    var settings by mutableStateOf(AppSettings()); private set

    // Tools
    var tool by mutableStateOf(Tool.PEN)
    var penColor by mutableStateOf(InkColors[1])
    var penSize by mutableStateOf(PenSize.MEDIUM)
    var highlighterColor by mutableStateOf(HighlighterColors[0])
    var selection by mutableStateOf<Selection?>(null); private set
    var editingTextId by mutableStateOf<Long?>(null)

    /** Text tool mode chosen in the dialog: true = text places itself and fills the page. */
    var textAuto by mutableStateOf(true)
    /** Cursor position to use when the editing box opens (null = end of text). */
    var pendingCursor by mutableStateOf<Int?>(null)
    /** Symbol waiting to be inserted at the cursor of whatever text field is being edited. */
    var pendingInsert by mutableStateOf<String?>(null)

    /**
     * Inserts a symbol (π, Δ, IV, ²…). Goes into the text or table cell being edited; when nothing
     * is being edited, the page's automatic text is opened and the symbol is typed there.
     */
    fun insertSymbol(symbol: String, currentPage: Int) {
        if (editingTextId == null && editingCell == null) {
            tool = Tool.TEXT
            textAuto = true
            startFlowText(currentPage)
        }
        pendingInsert = (pendingInsert ?: "") + symbol
    }

    /** Ask the canvas to scroll so (page, y in page units) is visible. */
    var scrollRequest by mutableStateOf<ScrollTarget?>(null)

    // Undo / redo
    private val undoStack = ArrayDeque<Edit>()
    private val redoStack = ArrayDeque<Edit>()
    var canUndo by mutableStateOf(false); private set
    var canRedo by mutableStateOf(false); private set

    var exporting by mutableStateOf(false); private set

    private val pendingBefore = HashMap<Long, PageContent>()
    private val dirty = LinkedHashSet<Long>()
    private var saveJob: Job? = null

    init {
        viewModelScope.launch {
            val nb = repo.getNotebook(notebookId)
            notebook = nb
            subject = nb?.let { repo.getSubject(it.subjectId) }
            pages.addAll(repo.loadPages(notebookId).map { PageState(it.id, it.paper, it.content) })
            if (pages.isEmpty() && nb != null) {
                val p = repo.addPage(notebookId, 0, nb.paper)
                pages.add(PageState(p.id, p.paper, p.content))
            }
            loading = false
        }
        viewModelScope.launch { repo.observeSettings().collectLatest { settings = it } }
    }

    fun setFingerDrawing(enabled: Boolean) {
        val s = settings.copy(fingerDrawing = enabled)
        settings = s
        AppContainer.appScope.launch { repo.saveSettings(s) }
    }

    // ---------- Content changes ----------

    /** Starts a change that may consist of many live updates (erasing, moving, typing). */
    fun beginChange(pageIndex: Int) {
        val page = pages.getOrNull(pageIndex) ?: return
        if (page.id !in pendingBefore) pendingBefore[page.id] = page.content
    }

    fun updateLive(pageIndex: Int, content: PageContent) {
        val page = pages.getOrNull(pageIndex) ?: return
        page.content = content
    }

    fun commitChange(pageIndex: Int) {
        val page = pages.getOrNull(pageIndex) ?: return
        val before = pendingBefore.remove(page.id) ?: return
        if (before == page.content) return
        pushEdit(Edit(page.id, before, page.content))
        markDirty(page.id)
    }

    private fun applyEdit(pageIndex: Int, transform: (PageContent) -> PageContent) {
        val page = pages.getOrNull(pageIndex) ?: return
        val before = page.content
        val after = transform(before)
        if (after == before) return
        page.content = after
        pushEdit(Edit(page.id, before, after))
        markDirty(page.id)
    }

    private fun pushEdit(edit: Edit) {
        undoStack.addLast(edit)
        if (undoStack.size > 200) undoStack.removeFirst()
        redoStack.clear()
        refreshUndo()
    }

    private fun refreshUndo() {
        canUndo = undoStack.isNotEmpty(); canRedo = redoStack.isNotEmpty()
    }

    fun undo() {
        val e = undoStack.removeLastOrNull() ?: return
        pages.firstOrNull { it.id == e.pageId }?.let { it.content = e.before; markDirty(it.id) }
        redoStack.addLast(e)
        selection = null
        refreshUndo()
    }

    fun redo() {
        val e = redoStack.removeLastOrNull() ?: return
        pages.firstOrNull { it.id == e.pageId }?.let { it.content = e.after; markDirty(it.id) }
        undoStack.addLast(e)
        selection = null
        refreshUndo()
    }

    // ---------- Ink ----------

    fun addStroke(pageIndex: Int, points: FloatArray, kind: StrokeKind) {
        val stroke = when (kind) {
            StrokeKind.PEN -> Stroke(newId(), kind, penColor, penSize.width, points)
            StrokeKind.HIGHLIGHTER -> Stroke(newId(), kind, highlighterColor, 22f, points)
        }
        applyEdit(pageIndex) { it.copy(strokes = it.strokes + stroke) }
    }

    /** Stroke eraser: removes every stroke touched by the eraser circle. Use between begin/commitChange. */
    fun eraseAt(pageIndex: Int, x: Float, y: Float, radius: Float) {
        val page = pages.getOrNull(pageIndex) ?: return
        val c = page.content
        val left = c.strokes.filterNot { strokeHitsCircle(it, x, y, radius) }
        if (left.size != c.strokes.size) page.content = c.copy(strokes = left)
    }

    // ---------- Lasso ----------

    fun selectInPolygon(pageIndex: Int, poly: FloatArray, count: Int) {
        val page = pages.getOrNull(pageIndex) ?: return
        if (count < 3) { selection = null; return }
        val c = page.content
        val strokes = c.strokes.filter { s ->
            var inside = 0
            for (i in 0 until s.pointCount) if (pointInPolygon(s.x(i), s.y(i), poly, count)) inside++
            inside * 2 > s.pointCount
        }
        val texts = c.texts.filter { pointInPolygon(it.x + 10f, it.y + 10f, poly, count) }
        val images = c.images.filter { pointInPolygon(it.x + it.width / 2, it.y + it.height / 2, poly, count) }
        val tables = c.tables.filter { pointInPolygon(it.x + it.width / 2, it.y + it.height / 2, poly, count) ||
            pointInPolygon(it.x + 10f, it.y + 10f, poly, count) }
        selection = if (strokes.isEmpty() && texts.isEmpty() && images.isEmpty() && tables.isEmpty()) null else
            makeSelection(pageIndex, strokes, texts, images, tables)
    }

    private fun makeSelection(
        pageIndex: Int, strokes: List<Stroke>, texts: List<TextBox>,
        images: List<pl.kajet.model.ImageItem>, tables: List<pl.kajet.model.TableItem>,
    ): Selection {
        var r: Rect? = null
        fun add(b: Rect) { r = r?.let { union(it, b) } ?: b }
        strokes.forEach { add(strokeBounds(it)) }
        texts.forEach { t -> add(Rect(t.x, t.y, t.x + t.width, t.y + (t.text.count { it == '\n' } + 1) * t.effectiveLineHeight)) }
        images.forEach { add(Rect(it.x, it.y, it.x + it.width, it.y + it.height)) }
        tables.forEach { add(Rect(it.x, it.y, it.x + it.width, it.y + it.height)) }
        return Selection(
            pageIndex, strokes.map { it.id }.toSet(), texts.map { it.id }.toSet(), r ?: Rect.Zero,
            images.map { it.id }.toSet(), tables.map { it.id }.toSet(),
        )
    }

    private fun union(a: Rect, b: Rect) = Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom))

    fun clearSelection() { selection = null }

    /** Live move of the selection by (dx, dy) page units. Use between begin/commitChange. */
    fun moveSelection(dx: Float, dy: Float) {
        val sel = selection ?: return
        val page = pages.getOrNull(sel.pageIndex) ?: return
        val c = page.content
        page.content = c.copy(
            strokes = c.strokes.map { if (it.id in sel.strokeIds) it.translated(dx, dy) else it },
            texts = c.texts.map { if (it.id in sel.textIds) it.copy(x = it.x + dx, y = it.y + dy) else it },
            images = c.images.map { if (it.id in sel.imageIds) it.copy(x = it.x + dx, y = it.y + dy) else it },
            tables = c.tables.map { if (it.id in sel.tableIds) it.copy(x = it.x + dx, y = it.y + dy) else it },
        )
        selection = sel.copy(bounds = sel.bounds.translate(dx, dy))
    }

    /** Live resize of a single selected image, keeping its proportions. Use between begin/commitChange. */
    fun resizeSelectedImage(newWidth: Float) {
        val sel = selection ?: return
        val id = sel.singleImage ?: return
        val page = pages.getOrNull(sel.pageIndex) ?: return
        val img = page.content.images.firstOrNull { it.id == id } ?: return
        val w = newWidth.coerceIn(80f, PAGE_WIDTH - img.x)
        val h = w * img.height / img.width
        val resized = img.copy(width = w, height = h)
        page.content = page.content.copy(images = page.content.images.map { if (it.id == id) resized else it })
        selection = sel.copy(bounds = Rect(img.x, img.y, img.x + w, img.y + h))
    }

    fun deleteSelection() {
        val sel = selection ?: return
        applyEdit(sel.pageIndex) { c ->
            c.copy(
                strokes = c.strokes.filterNot { it.id in sel.strokeIds },
                texts = c.texts.filterNot { it.id in sel.textIds },
                images = c.images.filterNot { it.id in sel.imageIds },
                tables = c.tables.filterNot { it.id in sel.tableIds },
            )
        }
        selection = null
    }

    fun recolorSelection(color: Long) {
        val sel = selection ?: return
        applyEdit(sel.pageIndex) { c ->
            c.copy(
                strokes = c.strokes.map { if (it.id in sel.strokeIds && it.kind == StrokeKind.PEN) it.recolored(color) else it },
                texts = c.texts.map { if (it.id in sel.textIds) it.copy(color = color) else it },
            )
        }
    }

    fun duplicateSelection() {
        val sel = selection ?: return
        val page = pages.getOrNull(sel.pageIndex) ?: return
        val c = page.content
        val d = 30f
        val strokes = c.strokes.filter { it.id in sel.strokeIds }
            .map { val t = it.translated(d, d); Stroke(newId(), t.kind, t.color, t.width, t.points) }
        val texts = c.texts.filter { it.id in sel.textIds }.map { it.copy(id = newId(), x = it.x + d, y = it.y + d, flow = false) }
        val images = c.images.filter { it.id in sel.imageIds }.map { it.copy(id = newId(), x = it.x + d, y = it.y + d) }
        val tables = c.tables.filter { it.id in sel.tableIds }.map { it.copy(id = newId(), x = it.x + d, y = it.y + d) }
        applyEdit(sel.pageIndex) {
            it.copy(strokes = it.strokes + strokes, texts = it.texts + texts, images = it.images + images, tables = it.tables + tables)
        }
        selection = makeSelection(sel.pageIndex, strokes, texts, images, tables)
    }

    /** Tap with the lasso: select the topmost image or table under the point. */
    fun selectObjectAt(pageIndex: Int, x: Float, y: Float) {
        val c = pages.getOrNull(pageIndex)?.content ?: return
        val img = c.images.lastOrNull { it.contains(x, y) }
        val table = if (img == null) c.tables.lastOrNull { it.contains(x, y) } else null
        selection = when {
            img != null -> makeSelection(pageIndex, emptyList(), emptyList(), listOf(img), emptyList())
            table != null -> makeSelection(pageIndex, emptyList(), emptyList(), emptyList(), listOf(table))
            else -> null
        }
    }

    // ---------- Placement helpers ----------

    /** Lowest point already used on a page (ink, text, images, tables), or -1 when the page is empty. */
    private fun usedBottom(page: PageState): Float {
        var bottom = -1f
        val c = page.content
        c.strokes.forEach { bottom = maxOf(bottom, strokeBounds(it).bottom) }
        c.texts.forEach { t -> bottom = maxOf(bottom, t.y + (t.text.count { it == '\n' } + 1) * t.effectiveLineHeight) }
        c.images.forEach { bottom = maxOf(bottom, it.y + it.height) }
        c.tables.forEach { bottom = maxOf(bottom, it.y + it.height) }
        return bottom
    }

    /** First ruled line below the existing content, or null if the page is full. */
    private fun firstFreeLine(page: PageState, needed: Float = 0f): Int? {
        val layout = flowLayoutFor(page.paper)
        val used = usedBottom(page)
        val line = if (used < 0f) 0 else layout.lineIndexAt(used) + 1
        return if (line < layout.lineCount && layout.lineTop(line) + needed <= layout.bottom + 1f) line else null
    }

    /** Runs [place] on the first page (from [pageIndex]) that has room, adding a page when needed. */
    private fun placeOnPageWithRoom(pageIndex: Int, needed: Float, place: (Int, Float) -> Unit) {
        val page = pages.getOrNull(pageIndex) ?: return
        val line = firstFreeLine(page, needed)
        if (line != null) { place(pageIndex, flowLayoutFor(page.paper).lineTop(line)); return }
        val next = pages.getOrNull(pageIndex + 1)
        if (next != null && next.content.isEmpty) place(pageIndex + 1, flowLayoutFor(next.paper).lineTop(0))
        else addPage(pageIndex) { idx -> place(idx, flowLayoutFor(pages[idx].paper).lineTop(0)) }
    }

    // ---------- Images ----------

    fun insertImage(pageIndex: Int, picked: pl.kajet.platform.PickedImage) {
        val aspect = picked.height.toFloat() / picked.width.coerceAtLeast(1)
        var w = 640f
        var h = w * aspect
        if (h > 760f) { h = 760f; w = h / aspect }
        placeOnPageWithRoom(pageIndex, h) { idx, y ->
            val img = pl.kajet.model.ImageItem(newId(), (PAGE_WIDTH - w) / 2f, y + 8f, w, h, picked.file)
            applyEdit(idx) { it.copy(images = it.images + img) }
            // Select it right away so it can be moved or resized.
            tool = Tool.LASSO
            selection = makeSelection(idx, emptyList(), emptyList(), listOf(img), emptyList())
            scrollRequest = ScrollTarget(idx, img.y)
        }
    }

    // ---------- Tables ----------

    var editingCell by mutableStateOf<CellRef?>(null); private set

    fun insertTable(pageIndex: Int, rows: Int, cols: Int, header: Boolean) {
        val page = pages.getOrNull(pageIndex) ?: return
        val layout = flowLayoutFor(page.paper)
        val rowHeight = if (page.paper == PaperType.LINED) LINE_SPACING * 1.25f else GRID_SPACING * 2
        val x = if (page.paper == PaperType.LINED) MARGIN_X + 14f else layout.x
        val width = PAGE_WIDTH - x - 50f
        placeOnPageWithRoom(pageIndex, rows * rowHeight) { idx, y ->
            val table = pl.kajet.model.TableItem(
                id = newId(), x = x, y = y + 6f,
                colWidths = List(cols) { width / cols }, rowHeight = rowHeight,
                cells = List(rows) { List(cols) { "" } }, header = header,
            )
            applyEdit(idx) { it.copy(tables = it.tables + table) }
            startEditingCell(idx, table.id, 0, 0)
            scrollRequest = ScrollTarget(idx, table.y)
        }
    }

    fun tableAt(pageIndex: Int, x: Float, y: Float): Pair<pl.kajet.model.TableItem, Pair<Int, Int>>? {
        val page = pages.getOrNull(pageIndex) ?: return null
        for (t in page.content.tables.asReversed()) {
            val cell = t.cellAt(x, y) ?: continue
            return t to cell
        }
        return null
    }

    fun startEditingCell(pageIndex: Int, tableId: Long, row: Int, col: Int) {
        if (editingTextId != null) finishEditingText(pageIndex)
        val current = editingCell
        if (current != null && current.pageIndex != pageIndex) commitChange(current.pageIndex)
        beginChange(pageIndex)
        selection = null
        editingCell = CellRef(pageIndex, tableId, row, col)
    }

    private fun updateTable(pageIndex: Int, tableId: Long, f: (pl.kajet.model.TableItem) -> pl.kajet.model.TableItem?) {
        val page = pages.getOrNull(pageIndex) ?: return
        page.content = page.content.copy(tables = page.content.tables.mapNotNull { if (it.id == tableId) f(it) else it })
    }

    fun updateCell(text: String) {
        val cell = editingCell ?: return
        updateTable(cell.pageIndex, cell.tableId) { it.withCell(cell.row, cell.col, text.replace("\n", " ")) }
    }

    /** Moves to the next cell; past the last cell a new row is added (like in a spreadsheet). */
    fun nextCell() {
        val cell = editingCell ?: return
        val t = pages.getOrNull(cell.pageIndex)?.content?.tables?.firstOrNull { it.id == cell.tableId } ?: return
        var r = cell.row; var c = cell.col + 1
        if (c >= t.cols) { c = 0; r++ }
        if (r >= t.rows) addRow()
        editingCell = cell.copy(row = r, col = c)
    }

    fun finishEditingCell() {
        val cell = editingCell ?: return
        editingCell = null
        commitChange(cell.pageIndex)
    }

    fun addRow() {
        val cell = editingCell ?: return
        updateTable(cell.pageIndex, cell.tableId) { t -> t.copy(cells = t.cells + listOf(List(t.cols) { "" })) }
    }

    fun addColumn() {
        val cell = editingCell ?: return
        updateTable(cell.pageIndex, cell.tableId) { t ->
            // Squeeze existing columns so the table keeps its width.
            val newW = t.width / (t.cols + 1)
            val factor = (t.width - newW) / t.width
            t.copy(colWidths = t.colWidths.map { it * factor } + newW, cells = t.cells.map { it + "" })
        }
    }

    fun removeRow() {
        val cell = editingCell ?: return
        updateTable(cell.pageIndex, cell.tableId) { t ->
            if (t.rows <= 1) t else t.copy(cells = t.cells.filterIndexed { i, _ -> i != cell.row })
        }
        editingCell = cell.copy(row = (cell.row).coerceAtMost(maxOf(0, currentTable()?.rows?.minus(1) ?: 0)))
    }

    fun removeColumn() {
        val cell = editingCell ?: return
        updateTable(cell.pageIndex, cell.tableId) { t ->
            if (t.cols <= 1) t else {
                val removed = t.colWidths[cell.col]
                val rest = t.colWidths.filterIndexed { i, _ -> i != cell.col }
                val factor = (rest.sum() + removed) / rest.sum()
                t.copy(colWidths = rest.map { it * factor }, cells = t.cells.map { row -> row.filterIndexed { i, _ -> i != cell.col } })
            }
        }
        editingCell = cell.copy(col = cell.col.coerceAtMost(maxOf(0, currentTable()?.cols?.minus(1) ?: 0)))
    }

    fun deleteTable() {
        val cell = editingCell ?: return
        updateTable(cell.pageIndex, cell.tableId) { null }
        finishEditingCell()
    }

    fun currentTable(): pl.kajet.model.TableItem? {
        val cell = editingCell ?: return null
        return pages.getOrNull(cell.pageIndex)?.content?.tables?.firstOrNull { it.id == cell.tableId }
    }

    // ---------- Text ----------

    fun addTextBox(pageIndex: Int, x: Float, y: Float) {
        val page = pages.getOrNull(pageIndex) ?: return
        // Snap to the ruling on lined paper so typed text sits on the lines.
        val snappedY = if (page.paper == PaperType.LINED) {
            val line = ((y - LINED_TOP) / LINE_SPACING).toInt().coerceAtLeast(0)
            LINED_TOP + line * LINE_SPACING - 4f
        } else y - 16f
        val startX = if (page.paper == PaperType.LINED) maxOf(x, MARGIN_X + 12f) else x
        val box = TextBox(newId(), startX, snappedY.coerceAtLeast(10f), (PAGE_WIDTH - startX - 40f).coerceAtLeast(200f), "", color = penColor)
        beginChange(pageIndex)
        updateLive(pageIndex, page.content.copy(texts = page.content.texts + box))
        editingTextId = box.id
    }

    /**
     * Auto text: continue the page's flowing text, or start a new one on the first free line below
     * whatever is already written on the page. No need to pick a spot.
     */
    fun startFlowText(pageIndex: Int) {
        val page = pages.getOrNull(pageIndex) ?: return
        val existing = page.content.texts.firstOrNull { it.flow }
        if (existing != null) {
            pendingCursor = null
            startEditingText(pageIndex, existing.id)
            scrollRequest = ScrollTarget(pageIndex, existing.y + existing.effectiveLineHeight * (existing.text.count { it == '\n' }))
            return
        }
        val layout = flowLayoutFor(page.paper)
        val line = firstFreeLine(page)
        if (line == null) {
            // Page is full – continue on the next one.
            continueOnNextPage(pageIndex, "")
            return
        }
        val box = flowBox(layout, line)
        beginChange(pageIndex)
        updateLive(pageIndex, page.content.copy(texts = page.content.texts + box))
        pendingCursor = 0
        editingTextId = box.id
        scrollRequest = ScrollTarget(pageIndex, box.y)
    }

    private fun flowBox(layout: FlowLayout, line: Int, text: String = "") = TextBox(
        id = newId(), x = layout.x, y = layout.lineTop(line), width = layout.width, text = text,
        fontSize = layout.fontSize, color = penColor, flow = true, lineHeight = layout.lineHeight,
    )

    /** How many lines a flowing box may use before it reaches the bottom of its page. */
    fun flowMaxLines(pageIndex: Int, box: TextBox): Int {
        val page = pages.getOrNull(pageIndex) ?: return Int.MAX_VALUE
        val layout = flowLayoutFor(page.paper)
        return ((layout.bottom - box.y) / box.effectiveLineHeight).toInt().coerceAtLeast(1)
    }

    /** Called when a flowing box got longer than its page: move the rest to the next page. */
    fun overflowFlow(pageIndex: Int, id: Long, splitAt: Int) {
        val page = pages.getOrNull(pageIndex) ?: return
        val box = page.content.texts.firstOrNull { it.id == id } ?: return
        if (splitAt <= 0 || splitAt >= box.text.length) return
        val keep = box.text.substring(0, splitAt).trimEnd('\n', ' ')
        val rest = box.text.substring(splitAt).trimStart('\n')
        page.content = page.content.copy(texts = page.content.texts.map { if (it.id == id) it.copy(text = keep) else it })
        commitChange(pageIndex)
        editingTextId = null
        continueOnNextPage(pageIndex, rest)
    }

    private fun continueOnNextPage(pageIndex: Int, carried: String) {
        val go: (Int) -> Unit = { next ->
            val page = pages[next]
            val existing = page.content.texts.firstOrNull { it.flow }
            beginChange(next)
            if (existing != null) {
                val joined = if (carried.isEmpty()) existing.text else carried + (if (existing.text.isEmpty()) "" else " ") + existing.text
                updateLive(next, page.content.copy(texts = page.content.texts.map { if (it.id == existing.id) it.copy(text = joined) else it }))
                pendingCursor = carried.length
                editingTextId = existing.id
                scrollRequest = ScrollTarget(next, existing.y)
            } else {
                val box = flowBox(flowLayoutFor(page.paper), 0, carried)
                updateLive(next, page.content.copy(texts = page.content.texts + box))
                pendingCursor = carried.length
                editingTextId = box.id
                scrollRequest = ScrollTarget(next, box.y)
            }
        }
        if (pageIndex + 1 < pages.size) go(pageIndex + 1) else addPage(pageIndex) { go(it) }
    }

    fun startEditingText(pageIndex: Int, id: Long) {
        beginChange(pageIndex)
        editingTextId = id
    }

    fun updateText(pageIndex: Int, id: Long, text: String) {
        val page = pages.getOrNull(pageIndex) ?: return
        page.content = page.content.copy(texts = page.content.texts.map { if (it.id == id) it.copy(text = text) else it })
    }

    fun moveText(pageIndex: Int, id: Long, dx: Float, dy: Float) {
        val page = pages.getOrNull(pageIndex) ?: return
        page.content = page.content.copy(texts = page.content.texts.map { if (it.id == id) it.copy(x = it.x + dx, y = it.y + dy) else it })
    }

    fun deleteText(pageIndex: Int, id: Long) {
        val page = pages.getOrNull(pageIndex) ?: return
        page.content = page.content.copy(texts = page.content.texts.filterNot { it.id == id })
        finishEditingText(pageIndex)
    }

    fun finishEditingText(pageIndex: Int) {
        val page = pages.getOrNull(pageIndex)
        if (page != null) {
            // Drop empty boxes so stray taps don't litter the page.
            val cleaned = page.content.texts.filter { it.text.isNotBlank() }
            if (cleaned.size != page.content.texts.size) page.content = page.content.copy(texts = cleaned)
            commitChange(pageIndex)
        }
        editingTextId = null
    }

    fun pageIndexOfText(id: Long): Int = pages.indexOfFirst { p -> p.content.texts.any { it.id == id } }

    // ---------- Pages ----------

    fun addPage(afterIndex: Int, onAdded: (Int) -> Unit = {}) {
        val nb = notebook ?: return
        val paper = pages.getOrNull(afterIndex)?.paper ?: nb.paper
        viewModelScope.launch {
            flushNow()
            val p = repo.addPage(notebookId, afterIndex + 1, paper)
            pages.add(afterIndex + 1, PageState(p.id, p.paper, p.content))
            onAdded(afterIndex + 1)
        }
    }

    fun deletePage(index: Int) {
        val page = pages.getOrNull(index) ?: return
        selection = null
        undoStack.removeAll { it.pageId == page.id }
        redoStack.removeAll { it.pageId == page.id }
        refreshUndo()
        pages.removeAt(index)
        dirty.remove(page.id)
        viewModelScope.launch {
            repo.deletePage(notebookId, page.id)
            if (pages.isEmpty()) addPage(-1)
        }
    }

    fun setPaper(index: Int, paper: PaperType) {
        val page = pages.getOrNull(index) ?: return
        page.paper = paper
        markDirty(page.id)
    }

    // ---------- Persistence ----------

    private fun markDirty(pageId: Long) {
        dirty += pageId
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(600)
            flushNow()
        }
    }

    private suspend fun flushNow() {
        val ids = dirty.toList()
        dirty.clear()
        for (id in ids) {
            val p = pages.firstOrNull { it.id == id } ?: continue
            repo.savePage(notebookId, p.id, p.paper, p.content)
        }
    }

    fun exportPdf(onResult: (Boolean) -> Unit) {
        if (exporting) return
        exporting = true
        viewModelScope.launch {
            flushNow()
            val title = notebook?.title ?: "Notatki"
            val ok = runCatching { exportAndSharePdf(title, repo.loadPages(notebookId)) }.getOrDefault(false)
            exporting = false
            onResult(ok)
        }
    }

    override fun onCleared() {
        // viewModelScope is already cancelled here – finish saving on the app scope.
        val snapshot = pages.filter { it.id in dirty || it.id in pendingBefore }.map { Triple(it.id, it.paper, it.content) }
        if (snapshot.isNotEmpty()) {
            AppContainer.appScope.launch {
                snapshot.forEach { (id, paper, content) -> repo.savePage(notebookId, id, paper, content) }
            }
        }
    }
}
