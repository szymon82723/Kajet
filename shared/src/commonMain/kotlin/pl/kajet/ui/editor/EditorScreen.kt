package pl.kajet.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.SquareFoot
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.HighlightAlt
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import pl.kajet.model.PaperType
import pl.kajet.ui.components.KajetIcons
import pl.kajet.ui.components.MorphingBadge
import pl.kajet.ui.theme.HighlighterColors
import pl.kajet.ui.theme.InkColors
import pl.kajet.ui.theme.subjectColor
import pl.kajet.ui.theme.subjectShape
import androidx.compose.foundation.isSystemInDarkTheme

@Composable
fun EditorScreen(notebookId: Long, startPage: Int, onBack: () -> Unit) {
    val vm: EditorViewModel = viewModel(key = "editor-$notebookId") { EditorViewModel(notebookId) }
    val canvas = remember { CanvasState() }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    // Jump to the requested page once the layout is known (e.g. from search results).
    var jumped by remember { mutableStateOf(false) }
    LaunchedEffect(vm.loading, canvas.viewport, startPage) {
        if (!jumped && !vm.loading && canvas.pageH > 0f && startPage > 0) {
            canvas.scrollToPage(startPage, vm.pages.size)
            jumped = true
        }
    }
    val currentPage by remember { derivedStateOf { canvas.currentPage(vm.pages.size) } }
    var askTextMode by remember { mutableStateOf(false) }
    var askTable by remember { mutableStateOf(false) }
    var showSymbols by remember { mutableStateOf(false) }
    val pickImage = pl.kajet.platform.rememberImagePicker { picked ->
        if (picked != null) vm.insertImage(canvas.currentPage(vm.pages.size), picked)
    }
    LaunchedEffect(vm.scrollRequest) {
        vm.scrollRequest?.let { canvas.scrollToUnit(it.page, it.y, vm.pages.size); vm.scrollRequest = null }
    }
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)) {
        if (vm.loading) {
            ContainedLoadingIndicator(Modifier.align(Alignment.Center).size(96.dp))
        } else {
            NoteCanvas(vm, canvas, topPadding = 96.dp + statusBar)
        }

        // ---------- Top bar (floating pills) ----------
        Row(
            Modifier.safeDrawingPadding().fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shadowElevation = 4.dp,
            ) {
                Row(Modifier.padding(4.dp).padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(onClick = onBack, shapes = IconButtonDefaults.shapes()) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Wróć")
                    }
                    Spacer(Modifier.width(10.dp))
                    vm.subject?.let { s ->
                        MorphingBadge(
                            subjectShape(s.shapeIndex), subjectColor(s.colorIndex).container(isSystemInDarkTheme()),
                            s.emoji, 36.dp, active = false,
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(Modifier.widthIn(max = 360.dp)) {
                        Text(
                            vm.notebook?.title ?: "", style = MaterialTheme.typography.titleMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            vm.subject?.name ?: "", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shadowElevation = 4.dp,
            ) {
                Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(onClick = pickImage, shapes = IconButtonDefaults.shapes()) {
                        Icon(Icons.Rounded.AddPhotoAlternate, "Wstaw obraz z galerii")
                    }
                    Spacer(Modifier.width(4.dp))
                    FilledTonalIconButton(onClick = { askTable = true }, shapes = IconButtonDefaults.shapes()) {
                        Icon(Icons.Rounded.TableChart, "Wstaw tabelę")
                    }
                    Spacer(Modifier.width(4.dp))
                    FilledIconToggleButton(
                        checked = showSymbols, onCheckedChange = { showSymbols = it },
                        shapes = IconButtonDefaults.toggleableShapes(),
                    ) { Icon(Icons.Rounded.Functions, "Symbole (π, Δ, IV…)") }
                    VerticalDivider(Modifier.height(24.dp).padding(horizontal = 6.dp))
                    IconButton(onClick = vm::undo, enabled = vm.canUndo, shapes = IconButtonDefaults.shapes()) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, "Cofnij")
                    }
                    IconButton(onClick = vm::redo, enabled = vm.canRedo, shapes = IconButtonDefaults.shapes()) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, "Ponów")
                    }
                    VerticalDivider(Modifier.height(24.dp).padding(horizontal = 4.dp))
                    Text(
                        "Strona ${currentPage + 1} / ${vm.pages.size}",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 10.dp),
                    )
                    IconButton(onClick = { canvas.resetZoom(scope, vm.pages.size) }, shapes = IconButtonDefaults.shapes()) {
                        Icon(Icons.Rounded.FitScreen, "Dopasuj")
                    }
                    EditorMenu(vm, currentPage, onExportResult = { ok ->
                        scope.launch {
                            snackbar.showSnackbar(if (ok) "PDF gotowy do udostępnienia" else "Nie udało się utworzyć PDF")
                        }
                    }, onPageAdded = { idx ->
                        canvas.scrollToPage(idx, vm.pages.size)
                    })
                }
            }
        }

        // ---------- Selection actions ----------
        AnimatedVisibility(
            visible = vm.selection != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 84.dp),
        ) {
            HorizontalFloatingToolbar(
                expanded = true,
                colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
            ) {
                IconButton(onClick = { vm.deleteSelection(); haptics.performHapticFeedback(HapticFeedbackType.LongPress) }) {
                    Icon(Icons.Rounded.DeleteOutline, "Usuń zaznaczenie")
                }
                IconButton(onClick = vm::duplicateSelection) { Icon(Icons.Rounded.ContentCopy, "Duplikuj") }
                InkColors.take(4).forEach { c ->
                    ColorDot(Color(c), selected = false, size = 28) { vm.recolorSelection(c) }
                }
                IconButton(onClick = vm::clearSelection) { Icon(Icons.Rounded.Deselect, "Odznacz") }
            }
        }

        // ---------- Bottom tool palette ----------
        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ToolOptions(vm)
            Spacer(Modifier.height(12.dp))
            HorizontalFloatingToolbar(
                expanded = true,
                colors = FloatingToolbarDefaults.standardFloatingToolbarColors(),
                floatingActionButton = {
                    FloatingToolbarDefaults.VibrantFloatingActionButton(onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        vm.addPage(vm.pages.size - 1) { idx -> canvas.scrollToPage(idx, vm.pages.size) }
                    }) { Icon(Icons.Rounded.NoteAdd, "Nowa strona") }
                },
            ) {
                ToolButton(Tool.PEN, Icons.Rounded.Draw, vm)
                ToolButton(Tool.HIGHLIGHTER, Icons.Rounded.BorderColor, vm)
                ToolButton(Tool.ERASER, KajetIcons.Eraser, vm)
                ToolButton(Tool.LASSO, Icons.Rounded.HighlightAlt, vm)
                ToolButton(Tool.TEXT, Icons.Rounded.TextFields, vm, onSelect = { askTextMode = true })
                VerticalDivider(Modifier.height(32.dp).padding(horizontal = 6.dp))
                val center = androidx.compose.ui.geometry.Offset(canvas.viewport.width / 2f, canvas.viewport.height / 2f)
                FilledIconToggleButton(
                    checked = canvas.guide.type == GuideType.RULER,
                    onCheckedChange = { canvas.guide.toggle(GuideType.RULER, center) },
                    shapes = IconButtonDefaults.toggleableShapes(),
                    modifier = Modifier.size(52.dp),
                ) { Icon(Icons.Rounded.Straighten, "Linijka") }
                FilledIconToggleButton(
                    checked = canvas.guide.type == GuideType.SET_SQUARE,
                    onCheckedChange = { canvas.guide.toggle(GuideType.SET_SQUARE, center) },
                    shapes = IconButtonDefaults.toggleableShapes(),
                    modifier = Modifier.size(52.dp),
                ) { Icon(Icons.Rounded.SquareFoot, "Ekierka") }
                VerticalDivider(Modifier.height(32.dp).padding(horizontal = 6.dp))
                FilledIconToggleButton(
                    checked = vm.settings.fingerDrawing,
                    onCheckedChange = { vm.setFingerDrawing(it) },
                    shapes = IconButtonDefaults.toggleableShapes(),
                ) { Icon(Icons.Rounded.TouchApp, "Pisz palcem") }
            }
        }

        if (vm.exporting) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                Surface(shape = RoundedCornerShape(36.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        LoadingIndicator(Modifier.size(72.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("Tworzę PDF…", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 180.dp))

        AnimatedVisibility(
            visible = showSymbols,
            enter = scaleIn(transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)) + fadeIn(),
            exit = scaleOut(transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)) + fadeOut(),
            modifier = Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(top = 84.dp, end = 16.dp),
        ) {
            SymbolPanel(
                onSymbol = { vm.insertSymbol(it, currentPage) },
                onClose = { showSymbols = false },
            )
        }

        if (askTable) {
            TableDialog(
                onDismiss = { askTable = false },
                onCreate = { rows, cols, header ->
                    askTable = false
                    vm.insertTable(currentPage, rows, cols, header)
                },
            )
        }

        if (askTextMode) {
            TextModeDialog(
                onDismiss = { askTextMode = false },
                onChoose = { auto ->
                    askTextMode = false
                    vm.clearSelection()
                    vm.tool = Tool.TEXT
                    vm.textAuto = auto
                    if (auto) vm.startFlowText(currentPage)
                },
            )
        }
    }
}

@Composable
private fun ToolButton(tool: Tool, icon: ImageVector, vm: EditorViewModel, onSelect: (() -> Unit)? = null) {
    val haptics = LocalHapticFeedback.current
    FilledIconToggleButton(
        checked = vm.tool == tool,
        onCheckedChange = {
            if (onSelect != null) onSelect() else vm.tool = tool
            if (tool != Tool.LASSO) vm.clearSelection()
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        },
        shapes = IconButtonDefaults.toggleableShapes(),
        modifier = Modifier.size(52.dp),
    ) { Icon(icon, tool.label) }
}

/** Secondary pill above the toolbar: colours and sizes for the active tool. */
@Composable
private fun ToolOptions(vm: EditorViewModel) {
    val visible = vm.tool == Tool.PEN || vm.tool == Tool.HIGHLIGHTER || vm.tool == Tool.TEXT
    AnimatedVisibility(visible, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 6.dp,
        ) {
            Row(
                Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (vm.tool == Tool.HIGHLIGHTER) {
                    HighlighterColors.forEach { c ->
                        ColorDot(Color(c), vm.highlighterColor == c) { vm.highlighterColor = c }
                    }
                } else {
                    InkColors.forEach { c -> ColorDot(Color(c), vm.penColor == c) { vm.penColor = c } }
                }
                if (vm.tool == Tool.PEN) {
                    VerticalDivider(Modifier.height(28.dp).padding(horizontal = 4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                        PenSize.entries.forEachIndexed { i, size ->
                            ToggleButton(
                                checked = vm.penSize == size,
                                onCheckedChange = { vm.penSize = size },
                                shapes = when (i) {
                                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                    PenSize.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                },
                                colors = androidx.compose.material3.FilledTonalToggleButtonDefaults.colors(),
                            ) {
                                Box(
                                    Modifier.size((6 + i * 4).dp).clip(CircleShape)
                                        .background(Color(vm.penColor))
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(size.label)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ColorDot(color: Color, selected: Boolean, size: Int = 34, onClick: () -> Unit) {
    val ring by animateDpAsState(if (selected) 3.dp else 0.dp, MaterialTheme.motionScheme.fastSpatialSpec())
    val inner by animateDpAsState(if (selected) (size - 12).dp else (size - 4).dp, MaterialTheme.motionScheme.fastSpatialSpec())
    Box(
        Modifier.size(size.dp).clip(CircleShape)
            .border(ring, MaterialTheme.colorScheme.primary, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(inner).clip(CircleShape).background(color))
        if (selected) Icon(
            Icons.Rounded.Check, null, Modifier.size(16.dp),
            tint = if (color.red + color.green + color.blue > 2f) Color.Black else Color.White,
        )
    }
}

@Composable
private fun EditorMenu(vm: EditorViewModel, currentPage: Int, onExportResult: (Boolean) -> Unit, onPageAdded: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, shapes = IconButtonDefaults.shapes()) { Icon(Icons.Rounded.MoreVert, "Więcej") }
        DropdownMenu(open, onDismissRequest = { open = false }, shape = RoundedCornerShape(24.dp)) {
            Text(
                "Kartka na tej stronie", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            PaperType.entries.forEach { p ->
                DropdownMenuItem(
                    text = { Text(p.label) },
                    onClick = { vm.setPaper(currentPage, p); open = false },
                    leadingIcon = { PaperPreview(p, selected = vm.pages.getOrNull(currentPage)?.paper == p) },
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            DropdownMenuItem(
                text = { Text("Wstaw stronę po tej") },
                onClick = { open = false; vm.addPage(currentPage, onPageAdded) },
                leadingIcon = { Icon(Icons.Rounded.Add, null) },
            )
            DropdownMenuItem(
                text = { Text("Usuń tę stronę") },
                onClick = { open = false; vm.deletePage(currentPage) },
                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) },
                enabled = vm.pages.size > 1,
            )
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            DropdownMenuItem(
                text = { Text("Eksportuj zeszyt do PDF") },
                onClick = { open = false; vm.exportPdf(onExportResult) },
                leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null) },
            )
            DropdownMenuItem(
                text = { Text("Pisz palcem") },
                onClick = { vm.setFingerDrawing(!vm.settings.fingerDrawing) },
                leadingIcon = { Icon(Icons.Rounded.TouchApp, null) },
                trailingIcon = { Switch(vm.settings.fingerDrawing, onCheckedChange = { vm.setFingerDrawing(it) }) },
            )
        }
    }
}

/** Tiny paper swatch used in menus and the "new notebook" sheet. */
@Composable
fun PaperPreview(paper: PaperType, selected: Boolean, size: Int = 32) {
    val border = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    androidx.compose.foundation.Canvas(
        Modifier.size(size.dp).clip(RoundedCornerShape(8.dp)).border(if (selected) 2.5.dp else 1.dp, border, RoundedCornerShape(8.dp))
    ) {
        // Show the top-left corner of a page (≈ 260 × 260 units), enough to recognise the ruling.
        scale(this.size.width / 260f, androidx.compose.ui.geometry.Offset.Zero) {
            translate(left = -40f, top = -60f) { drawPaperUnits(paper) }
        }
    }
}

/** Asked every time the text tool is picked: let the text place itself, or tap where it goes. */
@Composable
private fun TextModeDialog(onDismiss: () -> Unit, onChoose: (auto: Boolean) -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.TextFields, null) },
        title = { Text("Jak chcesz pisać tekst?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TextModeOption(
                    emoji = "✨",
                    title = "Automatycznie",
                    body = "Tekst sam znajdzie miejsce: zacznie od pierwszej wolnej linijki, będzie pisany po liniach " +
                        "do końca strony, a potem przejdzie na następną.",
                    recommended = true,
                    onClick = { onChoose(true) },
                )
                TextModeOption(
                    emoji = "👆",
                    title = "Ręcznie",
                    body = "Dotkniesz kartki tam, gdzie ma się pojawić tekst. Pole możesz potem przesunąć.",
                    recommended = false,
                    onClick = { onChoose(false) },
                )
            }
        },
        confirmButton = {},
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Anuluj") } },
        shape = RoundedCornerShape(36.dp),
    )
}

@Composable
private fun TextModeOption(emoji: String, title: String, body: String, recommended: Boolean, onClick: () -> Unit) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(if (pressed) 32.dp else 20.dp),
        color = if (recommended) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.widthIn(max = 480.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            MorphingBadge(
                if (recommended) androidx.compose.material3.MaterialShapes.Sunny else androidx.compose.material3.MaterialShapes.Cookie6Sided,
                MaterialTheme.colorScheme.surfaceContainerLowest, emoji, 52.dp, active = pressed,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    if (recommended) {
                        Spacer(Modifier.width(8.dp))
                        androidx.compose.material3.Badge(containerColor = MaterialTheme.colorScheme.primary) {
                            Text("polecane", modifier = Modifier.padding(horizontal = 4.dp))
                        }
                    }
                }
                Text(body, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun TableDialog(onDismiss: () -> Unit, onCreate: (rows: Int, cols: Int, header: Boolean) -> Unit) {
    var rows by remember { mutableStateOf(3) }
    var cols by remember { mutableStateOf(3) }
    var header by remember { mutableStateOf(true) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.TableChart, null) },
        title = { Text("Nowa tabela") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Stepper("Wiersze", rows, 1..20) { rows = it }
                Stepper("Kolumny", cols, 1..8) { cols = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Pierwszy wiersz jako nagłówek", Modifier.weight(1f))
                    Switch(header, { header = it })
                }
                // Live preview
                androidx.compose.foundation.Canvas(Modifier.size(width = 260.dp, height = (18 * rows.coerceAtMost(8)).dp)) {
                    val cw = size.width / cols
                    val rh = size.height / rows.coerceAtMost(8)
                    if (header) drawRect(TableHeaderColor, size = androidx.compose.ui.geometry.Size(size.width, rh))
                    for (r in 0..rows.coerceAtMost(8)) drawLine(TableLineColor, androidx.compose.ui.geometry.Offset(0f, r * rh), androidx.compose.ui.geometry.Offset(size.width, r * rh), 2f)
                    for (c in 0..cols) drawLine(TableLineColor, androidx.compose.ui.geometry.Offset(c * cw, 0f), androidx.compose.ui.geometry.Offset(c * cw, size.height), 2f)
                }
                Text(
                    "Tabela pojawi się sama pod tym, co już jest na stronie. Dotknij komórki, żeby pisać.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.Button(onClick = { onCreate(rows, cols, header) }, shapes = androidx.compose.material3.ButtonDefaults.shapes()) {
                Text("Wstaw")
            }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Anuluj") } },
        shape = RoundedCornerShape(36.dp),
    )
}

@Composable
private fun Stepper(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(110.dp))
        FilledTonalIconButton(onClick = { onChange((value - 1).coerceIn(range)) }, enabled = value > range.first, shapes = IconButtonDefaults.shapes()) {
            Icon(Icons.Rounded.Remove, "Mniej")
        }
        Text("$value", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.width(56.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        FilledTonalIconButton(onClick = { onChange((value + 1).coerceIn(range)) }, enabled = value < range.last, shapes = IconButtonDefaults.shapes()) {
            Icon(Icons.Rounded.Add, "Więcej")
        }
    }
}
