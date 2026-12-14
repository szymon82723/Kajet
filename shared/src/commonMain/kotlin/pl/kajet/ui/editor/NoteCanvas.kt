package pl.kajet.ui.editor

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import pl.kajet.model.PAGE_HEIGHT
import pl.kajet.model.PAGE_WIDTH
import pl.kajet.model.StrokeKind
import pl.kajet.model.TextBox
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

const val ERASER_RADIUS = 14f

/** Viewport transform + in-progress ink, kept outside the ViewModel for frame-rate updates. */
@Stable
class CanvasState {
    var zoom by mutableFloatStateOf(1f)
    var panX by mutableFloatStateOf(0f)
    var panY by mutableFloatStateOf(0f)
    var viewport by mutableStateOf(IntSize.Zero)

    // Layout in content pixels (zoom = 1)
    var pageW = 0f; private set
    var pageH = 0f; private set
    var gap = 0f; private set
    var topPad = 0f; private set
    var bottomPad = 0f; private set
    val pxPerUnit get() = pageW / PAGE_WIDTH
    val contentW get() = viewport.width.toFloat()

    fun configure(maxPageW: Float, margin: Float, gap: Float, topPad: Float, bottomPad: Float) {
        pageW = (viewport.width - 2 * margin).coerceAtMost(maxPageW).coerceAtLeast(100f)
        pageH = pageW * PAGE_HEIGHT / PAGE_WIDTH
        this.gap = gap; this.topPad = topPad; this.bottomPad = bottomPad
    }

    fun pageLeft() = (contentW - pageW) / 2f
    fun pageTop(i: Int) = topPad + i * (pageH + gap)
    fun contentHeight(n: Int) = topPad + n * (pageH + gap) - gap + bottomPad

    fun clamp(n: Int) {
        val cw = contentW * zoom
        val ch = contentHeight(n) * zoom
        val vw = viewport.width.toFloat(); val vh = viewport.height.toFloat()
        panX = if (cw <= vw) (vw - cw) / 2f else panX.coerceIn(vw - cw, 0f)
        panY = if (ch <= vh) 0f else panY.coerceIn(vh - ch, 0f)
    }

    /** Screen position → (page index, x, y in page units), or null when outside every page. */
    fun hitPage(pos: Offset, n: Int, slack: Float = 0f): Triple<Int, Float, Float>? {
        val cx = (pos.x - panX) / zoom
        val cy = (pos.y - panY) / zoom
        for (i in 0 until n) {
            val top = pageTop(i)
            if (cy >= top - slack && cy <= top + pageH + slack && cx >= pageLeft() - slack && cx <= pageLeft() + pageW + slack) {
                return Triple(i, (cx - pageLeft()) / pxPerUnit, (cy - top) / pxPerUnit)
            }
        }
        return null
    }

    fun toPageUnits(pos: Offset, page: Int): Offset {
        val cx = (pos.x - panX) / zoom
        val cy = (pos.y - panY) / zoom
        return Offset((cx - pageLeft()) / pxPerUnit, (cy - pageTop(page)) / pxPerUnit)
    }

    fun currentPage(n: Int): Int {
        if (n == 0 || pageH <= 0f) return 0
        val centerY = (-panY + viewport.height / 2f) / zoom
        return ((centerY - topPad + gap / 2) / (pageH + gap)).toInt().coerceIn(0, n - 1)
    }

    /** Scrolls so that [yUnits] on [page] sits in the upper third of the screen (above the keyboard). */
    fun scrollToUnit(page: Int, yUnits: Float, n: Int) {
        panY = -(pageTop(page) + yUnits * pxPerUnit) * zoom + viewport.height * 0.3f
        clamp(n)
    }

    fun scrollToPage(i: Int, n: Int) {
        panY = -(pageTop(i) - topPad / 2) * zoom
        clamp(n)
    }

    // ---- in-progress ink ----
    var activePage by mutableIntStateOf(-1)
    var activeKind = StrokeKind.PEN
    var activePoints = FloatArray(3 * 512); private set
    var activeCount = 0; private set
    var activeVersion by mutableIntStateOf(0)

    fun startActive(page: Int, kind: StrokeKind) {
        activePage = page; activeKind = kind; activeCount = 0; activeVersion++
    }

    fun addActive(x: Float, y: Float, p: Float) {
        if (activeCount > 0) {
            val lx = activePoints[(activeCount - 1) * 3]; val ly = activePoints[(activeCount - 1) * 3 + 1]
            if (abs(lx - x) < 0.6f && abs(ly - y) < 0.6f) return
        }
        if ((activeCount + 1) * 3 > activePoints.size) activePoints = activePoints.copyOf(activePoints.size * 2)
        activePoints[activeCount * 3] = x; activePoints[activeCount * 3 + 1] = y; activePoints[activeCount * 3 + 2] = p
        activeCount++
        activeVersion++
    }

    fun takeActive(): FloatArray {
        val out = activePoints.copyOf(activeCount * 3)
        activePage = -1; activeCount = 0; activeVersion++
        return out
    }

    // ---- lasso ----
    var lassoPage by mutableIntStateOf(-1)
    var lassoPoints = FloatArray(2 * 256); private set
    var lassoCount = 0; private set
    var lassoVersion by mutableIntStateOf(0)

    fun startLasso(page: Int) { lassoPage = page; lassoCount = 0; lassoVersion++ }
    fun addLasso(x: Float, y: Float) {
        if ((lassoCount + 1) * 2 > lassoPoints.size) lassoPoints = lassoPoints.copyOf(lassoPoints.size * 2)
        lassoPoints[lassoCount * 2] = x; lassoPoints[lassoCount * 2 + 1] = y
        lassoCount++; lassoVersion++
    }
    fun endLasso() { lassoPage = -1; lassoCount = 0; lassoVersion++ }

    // ---- eraser cursor ----
    var eraserPage by mutableIntStateOf(-1)
    var eraserPos by mutableStateOf(Offset.Zero)

    var flingJob: Job? = null

    /** Ruler / set square lying on the page. */
    val guide = GuideState()
}

private fun PointerInputChange.inkPressure(): Float =
    if (type == PointerType.Stylus || type == PointerType.Eraser) pressure.coerceIn(0.05f, 1f) else 0.55f

@Composable
fun NoteCanvas(
    vm: EditorViewModel,
    state: CanvasState,
    modifier: Modifier = Modifier,
    topPadding: Dp = 88.dp,
    bottomPadding: Dp = 140.dp,
) {
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val pageCount = vm.pages.size

    Box(
        modifier
            .fillMaxSize()
            .clipToBounds()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .onSizeChanged { size ->
                val first = state.viewport == IntSize.Zero
                state.viewport = size
                with(density) {
                    state.configure(
                        maxPageW = 960.dp.toPx(), margin = 24.dp.toPx(), gap = 28.dp.toPx(),
                        topPad = topPadding.toPx(), bottomPad = bottomPadding.toPx() + 72.dp.toPx(),
                    )
                }
                with(density) {
                    state.guide.length = (size.width * 0.7f).coerceAtMost(900.dp.toPx())
                    state.guide.thickness = 84.dp.toPx()
                }
                if (first) state.zoom = 1f
                state.clamp(vm.pages.size)
            }
            .pointerInput(Unit) {
                // Mouse wheel / trackpad scrolling (handy on emulators and with keyboards).
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent()
                        if (e.type == PointerEventType.Scroll) {
                            val d = e.changes.first().scrollDelta
                            state.panY -= d.y * 80f
                            state.panX -= d.x * 80f
                            state.clamp(vm.pages.size)
                            e.changes.forEach { it.consume() }
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    state.flingJob?.cancel()
                    if (vm.editingCell != null) {
                        focusManager.clearFocus()
                        vm.finishEditingCell()
                    }
                    val editingId = vm.editingTextId
                    if (editingId != null) {
                        val idx = vm.pageIndexOfText(editingId)
                        focusManager.clearFocus()
                        if (vm.editingTextId == editingId) vm.finishEditingText(idx)
                    }
                    val n = vm.pages.size
                    val isPen = down.type == PointerType.Stylus || down.type == PointerType.Eraser || down.type == PointerType.Mouse
                    val canInk = isPen || vm.settings.fingerDrawing
                    val tool = if (down.type == PointerType.Eraser) Tool.ERASER else vm.tool
                    val hit = state.hitPage(down.position, n)

                    // Fingers on the ruler / set square move and rotate it.
                    if (!isPen && state.guide.type != null && state.guide.contains(down.position)) {
                        guideGesture(down, state.guide)
                        return@awaitEachGesture
                    }

                    if (canInk && hit != null && tool != Tool.TEXT) {
                        when (tool) {
                            Tool.PEN, Tool.HIGHLIGHTER -> drawGesture(down, hit.first, tool, vm, state, isPen, 40.dp.toPx())
                            Tool.ERASER -> eraseGesture(down, hit.first, vm, state)
                            Tool.LASSO -> lassoGesture(down, hit.first, vm, state)
                            Tool.TEXT -> Unit
                        }
                    } else {
                        val tapped = transformGesture(down, state, n, scope)
                        if (tapped) {
                            val tapHit = state.hitPage(down.position, n)
                            val cellHit = tapHit?.let { vm.tableAt(it.first, it.second, it.third) }
                            when {
                                cellHit != null && tool != Tool.LASSO ->
                                    vm.startEditingCell(tapHit.first, cellHit.first.id, cellHit.second.first, cellHit.second.second)
                                vm.selection != null -> vm.clearSelection()
                                tool == Tool.TEXT && tapHit != null ->
                                    if (vm.textAuto) vm.startFlowText(tapHit.first)
                                    else vm.addTextBox(tapHit.first, tapHit.second, tapHit.third)
                            }
                        }
                    }
                }
            }
    ) {
        val visible by remember(state) {
            derivedStateOf {
                val n = vm.pages.size
                if (state.pageH <= 0f || n == 0) IntRange.EMPTY else {
                    val top = -state.panY / state.zoom
                    val bottom = top + state.viewport.height / state.zoom
                    val first = ((top - state.topPad) / (state.pageH + state.gap)).toInt().coerceIn(0, n - 1)
                    val last = ((bottom - state.topPad) / (state.pageH + state.gap)).toInt().coerceIn(0, n - 1)
                    first..last
                }
            }
        }
        if (state.viewport != IntSize.Zero) {
            val contentH = state.contentHeight(pageCount)
            Box(
                Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .requiredSize(with(density) { state.contentW.toDp() }, with(density) { contentH.toDp() })
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = state.zoom; scaleY = state.zoom
                        translationX = state.panX; translationY = state.panY
                    }
            ) {
                for (i in visible) {
                    val page = vm.pages.getOrNull(i) ?: continue
                    androidx.compose.runtime.key(page.id) {
                        PageView(vm, state, i, page)
                    }
                }
            }
        }
        if (state.guide.type != null) {
            val measurer = androidx.compose.ui.text.rememberTextMeasurer()
            val body = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            val edgeColor = MaterialTheme.colorScheme.primary
            val inkColor = MaterialTheme.colorScheme.onPrimaryContainer
            Canvas(Modifier.fillMaxSize()) {
                // Ticks show real millimetres of the A4 page at the current zoom.
                val pxPerMm = state.pxPerUnit * state.zoom * (PAGE_WIDTH / 210f)
                drawGuide(state.guide, pxPerMm, body, edgeColor, inkColor, measurer)
            }
        }
    }
}

@Composable
private fun PageView(vm: EditorViewModel, state: CanvasState, index: Int, page: PageState) {
    val density = LocalDensity.current
    val k = state.pxPerUnit
    val primary = MaterialTheme.colorScheme.primary
    val wDp = with(density) { state.pageW.toDp() }
    val hDp = with(density) { state.pageH.toDp() }
    Box(
        Modifier
            .offset { IntOffset(state.pageLeft().roundToInt(), state.pageTop(index).roundToInt()) }
            .size(wDp, hDp)
            .shadow(6.dp, RoundedCornerShape(6.dp))
            .clip(RoundedCornerShape(6.dp))
    ) {
        // Paper + committed ink
        Canvas(Modifier.fillMaxSize()) {
            val content = page.content
            scale(k, Offset.Zero) {
                drawPaperUnits(page.paper)
                drawImagesUnits(content.images)
                content.tables.forEach { drawTableGridUnits(it) }
                drawStrokesUnits(content.strokes, page.ink)
            }
            page.ink.prune(content.strokes)
        }
        // Live overlay: active stroke, lasso, selection, eraser cursor
        Canvas(Modifier.fillMaxSize()) {
            state.activeVersion; state.lassoVersion
            scale(k, Offset.Zero) {
                clipRect(0f, 0f, PAGE_WIDTH, PAGE_HEIGHT) {
                    if (state.activePage == index && state.activeCount > 0) {
                        if (state.activeKind == StrokeKind.PEN) {
                            drawPath(buildPenPath(state.activePoints, state.activeCount, vm.penSize.width), Color(vm.penColor))
                        } else {
                            drawPath(
                                buildCenterPath(state.activePoints, state.activeCount),
                                Color(vm.highlighterColor).copy(alpha = HIGHLIGHTER_ALPHA),
                                style = DrawStroke(22f, cap = androidx.compose.ui.graphics.StrokeCap.Square),
                            )
                        }
                    }
                    if (state.lassoPage == index && state.lassoCount > 1) {
                        val path = buildCenterPath(state.lassoPoints, state.lassoCount, stride = 2)
                        path.close()
                        drawPath(path, primary.copy(alpha = 0.08f))
                        drawPath(path, primary, style = DrawStroke(2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))))
                    }
                    val sel = vm.selection
                    if (sel != null && sel.pageIndex == index) {
                        val r = sel.bounds.inflate(8f)
                        drawRoundRect(primary.copy(alpha = 0.10f), r.topLeft, r.size, androidx.compose.ui.geometry.CornerRadius(14f))
                        drawRoundRect(
                            primary, r.topLeft, r.size, androidx.compose.ui.geometry.CornerRadius(14f),
                            style = DrawStroke(3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))),
                        )
                    }
                    if (sel != null && sel.pageIndex == index && sel.singleImage != null) {
                        val corner = sel.bounds.bottomRight
                        drawCircle(Color.White, 20f, corner)
                        drawCircle(primary, 20f, corner, style = DrawStroke(5f))
                        drawCircle(primary, 8f, corner)
                    }
                    if (state.eraserPage == index) {
                        drawCircle(Color.Gray.copy(alpha = 0.18f), ERASER_RADIUS, state.eraserPos)
                        drawCircle(Color.DarkGray, ERASER_RADIUS, state.eraserPos, style = DrawStroke(1.5f))
                    }
                }
            }
        }
        // Tables: cell text on top of the grid drawn above
        for (table in page.content.tables) {
            androidx.compose.runtime.key(table.id) { TableView(vm, index, table, k) }
        }
        // Typed text boxes
        for (box in page.content.texts) {
            androidx.compose.runtime.key(box.id) {
                TextBoxView(vm, index, box, k)
            }
        }
    }
}

@Composable
private fun TextBoxView(vm: EditorViewModel, pageIndex: Int, box: TextBox, k: Float) {
    val density = LocalDensity.current
    val editing = vm.editingTextId == box.id
    val primary = MaterialTheme.colorScheme.primary
    val style = textBoxStyle(box, with(density) { k.toSp().value })
    val widthDp = with(density) { (box.width * k).toDp() }
    Box(Modifier.offset { IntOffset((box.x * k).roundToInt(), (box.y * k).roundToInt()) }) {
        if (editing) {
            val fr = remember { FocusRequester() }
            var hadFocus by remember { mutableStateOf(false) }
            var value by remember {
                val c = (vm.pendingCursor ?: box.text.length).coerceIn(0, box.text.length)
                mutableStateOf(TextFieldValue(box.text, TextRange(c)))
            }
            // Keep in sync when the text is changed from outside (e.g. overflow moved to next page).
            if (value.text != box.text) {
                value = value.copy(text = box.text, selection = TextRange(value.selection.end.coerceAtMost(box.text.length)))
            }
            LaunchedEffect(Unit) { fr.requestFocus(); vm.pendingCursor = null }
            LaunchedEffect(vm.pendingInsert) {
                val ins = vm.pendingInsert ?: return@LaunchedEffect
                vm.pendingInsert = null
                value = value.insert(ins)
                vm.updateText(pageIndex, box.id, value.text)
            }
            val maxLines = if (box.flow) vm.flowMaxLines(pageIndex, box) else Int.MAX_VALUE
            BasicTextField(
                value = value,
                onValueChange = { value = it; vm.updateText(pageIndex, box.id, it.text) },
                textStyle = style,
                cursorBrush = SolidColor(primary),
                onTextLayout = { r ->
                    if (box.flow && r.lineCount > maxLines) vm.overflowFlow(pageIndex, box.id, r.getLineStart(maxLines))
                },
                modifier = Modifier
                    .width(widthDp)
                    .then(
                        if (box.flow) Modifier.background(primary.copy(alpha = 0.035f))
                        else Modifier.border(2.dp, primary, RoundedCornerShape(8.dp)).background(primary.copy(alpha = 0.04f), RoundedCornerShape(8.dp))
                    )
                    .padding(horizontal = 2.dp)
                    .focusRequester(fr)
                    .onFocusChanged {
                        if (it.isFocused) hadFocus = true
                        else if (hadFocus && vm.editingTextId == box.id) vm.finishEditingText(pageIndex)
                    },
            )
            // Floating handle: drag to move, × to delete (auto text stays where it was placed)
            if (!box.flow) Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer,
                shadowElevation = 3.dp,
                modifier = Modifier.offset(y = (-40).dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.DragIndicator, "Przesuń",
                        Modifier.size(36.dp).padding(6.dp).pointerInput(box.id) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                vm.moveText(pageIndex, box.id, drag.x / k, drag.y / k)
                            }
                        },
                    )
                    Icon(
                        Icons.Rounded.Close, "Usuń tekst",
                        Modifier.size(36.dp).clip(RoundedCornerShape(50)).clickable { vm.deleteText(pageIndex, box.id) }.padding(8.dp),
                    )
                }
            }
        } else {
            val clickable = if (vm.tool == Tool.TEXT) Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null,
            ) { vm.startEditingText(pageIndex, box.id) } else Modifier
            Text(box.text, style = style, modifier = Modifier.width(widthDp).padding(horizontal = 2.dp).then(clickable))
        }
    }
}

// ------------------------------------------------------------------------------------------
// Gestures
// ------------------------------------------------------------------------------------------

private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.drawGesture(
    down: PointerInputChange, page: Int, tool: Tool, vm: EditorViewModel, state: CanvasState, isPen: Boolean,
    snapReach: Float,
) {
    val kind = if (tool == Tool.HIGHLIGHTER) StrokeKind.HIGHLIGHTER else StrokeKind.PEN
    state.startActive(page, kind)
    // Pen started on/near a ruler edge → the whole stroke follows that edge.
    val edge = state.guide.snapEdge(down.position, snapReach)
    val widthUnits = if (kind == StrokeKind.PEN) vm.penSize.width else 22f
    val gap = widthUnits * state.pxPerUnit * state.zoom / 2f + 1.5f
    val snap: (Offset) -> Offset = { pos -> edge?.project(pos, gap) ?: pos }
    val p0 = state.toPageUnits(snap(down.position), page)
    state.addActive(p0.x, p0.y, down.inkPressure())
    down.consume()
    val id = down.id
    while (true) {
        val event = awaitPointerEvent()
        // With finger-drawing, a second finger means "I want to zoom" – abandon the stroke.
        if (!isPen && event.changes.count { it.pressed } > 1) {
            state.takeActive(); return
        }
        val change = event.changes.firstOrNull { it.id == id } ?: break
        for (h in change.historical) {
            val p = state.toPageUnits(snap(h.position), page)
            state.addActive(p.x, p.y, change.inkPressure())
        }
        val p = state.toPageUnits(snap(change.position), page)
        state.addActive(p.x, p.y, change.inkPressure())
        change.consume()
        if (!change.pressed) break
    }
    val pts = state.takeActive()
    if (pts.isNotEmpty()) vm.addStroke(page, pts, kind)
}

private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.eraseGesture(
    down: PointerInputChange, page: Int, vm: EditorViewModel, state: CanvasState,
) {
    vm.beginChange(page)
    val id = down.id
    var last = state.toPageUnits(down.position, page)
    state.eraserPage = page; state.eraserPos = last
    vm.eraseAt(page, last.x, last.y, ERASER_RADIUS)
    down.consume()
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == id } ?: break
        val p = state.toPageUnits(change.position, page)
        // Sample along the segment so fast swipes don't skip strokes.
        val dist = hypot(p.x - last.x, p.y - last.y)
        val steps = (dist / (ERASER_RADIUS * 0.7f)).toInt().coerceAtLeast(1)
        for (s in 1..steps) {
            val t = s / steps.toFloat()
            vm.eraseAt(page, last.x + (p.x - last.x) * t, last.y + (p.y - last.y) * t, ERASER_RADIUS)
        }
        last = p
        state.eraserPos = p
        change.consume()
        if (!change.pressed) break
    }
    state.eraserPage = -1
    vm.commitChange(page)
}

private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.lassoGesture(
    down: PointerInputChange, page: Int, vm: EditorViewModel, state: CanvasState,
) {
    val id = down.id
    val start = state.toPageUnits(down.position, page)
    val sel = vm.selection
    down.consume()
    if (sel != null && sel.pageIndex == page && sel.singleImage != null && (sel.bounds.bottomRight - start).getDistance() < 48f) {
        // Resize the image from its corner
        vm.beginChange(page)
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == id } ?: break
            val p = state.toPageUnits(change.position, page)
            vm.resizeSelectedImage(p.x - sel.bounds.left)
            change.consume()
            if (!change.pressed) break
        }
        vm.commitChange(page)
        return
    }
    if (sel != null && sel.pageIndex == page && sel.bounds.inflate(12f).contains(start)) {
        // Drag the selection
        vm.beginChange(page)
        var last = start
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == id } ?: break
            val p = state.toPageUnits(change.position, page)
            vm.moveSelection(p.x - last.x, p.y - last.y)
            last = p
            change.consume()
            if (!change.pressed) break
        }
        vm.commitChange(page)
        return
    }
    vm.clearSelection()
    state.startLasso(page)
    state.addLasso(start.x, start.y)
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == id } ?: break
        val p = state.toPageUnits(change.position, page)
        state.addLasso(p.x, p.y)
        change.consume()
        if (!change.pressed) break
    }
    var extent = 0f
    for (i in 1 until state.lassoCount) {
        extent = maxOf(extent, abs(state.lassoPoints[i * 2] - start.x) + abs(state.lassoPoints[i * 2 + 1] - start.y))
    }
    if (extent < 12f) vm.selectObjectAt(page, start.x, start.y)   // a tap picks the image/table under it
    else vm.selectInPolygon(page, state.lassoPoints.copyOf(state.lassoCount * 2), state.lassoCount)
    state.endLasso()
}

/** One finger slides the guide, two fingers also rotate it (snapping to 15° steps). */
private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.guideGesture(
    down: PointerInputChange, guide: GuideState,
) {
    down.consume()
    var rawAngle = guide.angle
    while (true) {
        val event = awaitPointerEvent()
        val pressed = event.changes.count { it.pressed }
        if (pressed == 0) break
        val pan = event.calculatePan()
        val rot = if (pressed > 1) event.calculateRotation() else 0f
        val centroid = event.calculateCentroid(useCurrent = true)
        rawAngle += rot
        val newAngle = snapAngle(rawAngle)
        val applied = newAngle - guide.angle
        val rad = applied * kotlin.math.PI.toFloat() / 180f
        val rel = guide.center - centroid
        val rotated = Offset(
            rel.x * kotlin.math.cos(rad) - rel.y * kotlin.math.sin(rad),
            rel.x * kotlin.math.sin(rad) + rel.y * kotlin.math.cos(rad),
        )
        guide.center = (if (pressed > 1) centroid + rotated else guide.center) + pan
        guide.angle = newAngle
        event.changes.forEach { it.consume() }
    }
}

/** Finger pan / pinch-zoom with fling. Returns true when the gesture was a tap. */
private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.transformGesture(
    down: PointerInputChange, state: CanvasState, n: Int, scope: CoroutineScope,
): Boolean {
    val slop = viewConfiguration.touchSlop
    var moved = 0f
    var pastSlop = false
    var multi = false
    val tracker = VelocityTracker()
    tracker.addPosition(down.uptimeMillis, down.position)
    while (true) {
        val event = awaitPointerEvent()
        if (event.changes.any { it.isConsumed }) break
        val pressed = event.changes.count { it.pressed }
        if (pressed == 0) break
        if (pressed > 1) multi = true
        val zoomChange = event.calculateZoom()
        val pan = event.calculatePan()
        val centroid = event.calculateCentroid(useCurrent = true)
        if (!pastSlop) {
            moved += pan.getDistance()
            if (moved > slop || abs(1f - zoomChange) > 0.02f) pastSlop = true
        }
        if (pastSlop) {
            val newZoom = (state.zoom * zoomChange).coerceIn(0.5f, 4f)
            val f = newZoom / state.zoom
            state.panX = centroid.x - (centroid.x - state.panX) * f + pan.x
            state.panY = centroid.y - (centroid.y - state.panY) * f + pan.y
            state.zoom = newZoom
            state.clamp(n)
            event.changes.forEach { if (it.positionChange() != Offset.Zero) it.consume() }
        }
        if (pressed == 1) event.changes.firstOrNull { it.pressed }?.let { tracker.addPosition(it.uptimeMillis, it.position) }
    }
    if (!pastSlop) return true
    if (!multi) {
        val v = tracker.calculateVelocity()
        state.flingJob = scope.launch {
            var lastY = state.panY
            AnimationState(initialValue = state.panY, initialVelocity = v.y).animateDecay(exponentialDecay(frictionMultiplier = 1.4f)) {
                state.panY += value - lastY
                lastY = value
                val before = state.panY
                state.clamp(n)
                if (state.panY != before) cancelAnimation()
            }
        }
    }
    return false
}

/** Smoothly animates the zoom back to 100 %. */
fun CanvasState.resetZoom(scope: CoroutineScope, n: Int) {
    scope.launch {
        val anchorY = -panY / zoom
        AnimationState(zoom).animateTo(1f) {
            zoom = value
            panY = -anchorY * value
            clamp(n)
        }
    }
}

@Composable
private fun TableView(vm: EditorViewModel, pageIndex: Int, table: pl.kajet.model.TableItem, k: Float) {
    val density = LocalDensity.current
    val primary = MaterialTheme.colorScheme.primary
    val editing = vm.editingCell?.takeIf { it.tableId == table.id && it.pageIndex == pageIndex }
    val spPerUnit = with(density) { k.toSp().value }
    val baseStyle = TextStyle(color = TableTextColor, fontSize = (table.fontSize * spPerUnit).sp)
    val headerStyle = baseStyle.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
    val rowH = with(density) { (table.rowHeight * k).toDp() }
    for (r in 0 until table.rows) for (c in 0 until table.cols) {
        val isEditing = editing != null && editing.row == r && editing.col == c
        val style = if (table.header && r == 0) headerStyle else baseStyle
        val cellW = with(density) { ((table.colWidths[c] - 2 * TABLE_PAD) * k).toDp() }
        Box(
            Modifier
                .offset { IntOffset(((table.colX(c) + TABLE_PAD) * k).roundToInt(), ((table.y + r * table.rowHeight) * k).roundToInt()) }
                .width(cellW)
                .height(rowH),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (isEditing) {
                androidx.compose.runtime.key(r, c) {
                    val fr = remember { FocusRequester() }
                    var value by remember { mutableStateOf(TextFieldValue(table.cells[r][c], TextRange(table.cells[r][c].length))) }
                    LaunchedEffect(Unit) { fr.requestFocus() }
                    LaunchedEffect(vm.pendingInsert) {
                        val ins = vm.pendingInsert ?: return@LaunchedEffect
                        vm.pendingInsert = null
                        value = value.insert(ins)
                        vm.updateCell(value.text)
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = { value = it; vm.updateCell(it.text) },
                        textStyle = style,
                        singleLine = true,
                        cursorBrush = SolidColor(primary),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Next),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onNext = { vm.nextCell() }),
                        modifier = Modifier.width(cellW).focusRequester(fr),
                    )
                }
            } else if (table.cells[r][c].isNotEmpty()) {
                Text(table.cells[r][c], style = style, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
    }
    if (editing != null) {
        // Highlight of the active cell
        Box(
            Modifier
                .offset { IntOffset((table.colX(editing.col) * k).roundToInt(), ((table.y + editing.row * table.rowHeight) * k).roundToInt()) }
                .size(with(density) { (table.colWidths.getOrElse(editing.col) { 0f } * k).toDp() }, rowH)
                .border(2.5.dp, primary, RoundedCornerShape(4.dp))
        )
        // Table toolbar above the table
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.secondaryContainer,
            shadowElevation = 4.dp,
            modifier = Modifier.offset { IntOffset((table.x * k).roundToInt(), (table.y * k).roundToInt() - 56.dp.roundToPx()) },
        ) {
            Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                TableAction("+ wiersz") { vm.addRow() }
                TableAction("+ kolumna") { vm.addColumn() }
                TableAction("− wiersz") { vm.removeRow() }
                TableAction("− kolumna") { vm.removeColumn() }
                Icon(
                    Icons.Rounded.Close, "Usuń tabelę",
                    Modifier.size(40.dp).clip(RoundedCornerShape(50)).clickable { vm.deleteTable() }.padding(10.dp),
                )
            }
        }
    }
}

@Composable
private fun TableAction(label: String, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
    )
}

/** Replaces the selection (or inserts at the cursor) and puts the cursor after the new text. */
private fun TextFieldValue.insert(t: String): TextFieldValue {
    val start = minOf(selection.start, selection.end).coerceIn(0, text.length)
    val end = maxOf(selection.start, selection.end).coerceIn(0, text.length)
    val newText = text.substring(0, start) + t + text.substring(end)
    return TextFieldValue(newText, TextRange(start + t.length))
}
