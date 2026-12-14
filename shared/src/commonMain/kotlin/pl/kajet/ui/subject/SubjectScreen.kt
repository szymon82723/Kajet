package pl.kajet.ui.subject

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumExtendedFloatingActionButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import pl.kajet.model.Notebook
import pl.kajet.sharedBounds
import pl.kajet.ui.components.MorphingBadge
import pl.kajet.ui.components.NotebookDraft
import pl.kajet.ui.components.NotebookSheet
import pl.kajet.ui.components.SubjectDraft
import pl.kajet.ui.components.SubjectSheet
import pl.kajet.ui.home.NotebookTile
import pl.kajet.ui.home.plural
import pl.kajet.ui.theme.subjectColor
import pl.kajet.ui.theme.subjectShape

@Composable
fun SubjectScreen(subjectId: Long, onBack: () -> Unit, onOpenNotebook: (Long) -> Unit) {
    val vm: SubjectViewModel = viewModel(key = "subject-$subjectId") { SubjectViewModel(subjectId) }
    val subject by vm.subject.collectAsState()
    val notebooks by vm.notebooks.collectAsState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val dark = isSystemInDarkTheme()
    val color = subjectColor(subject?.colorIndex ?: 0)
    var newSheet by remember { mutableStateOf(false) }
    var editNotebook by remember { mutableStateOf<Notebook?>(null) }
    var editSubject by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val fabExpanded by remember { derivedStateOf { gridState.firstVisibleItemIndex == 0 } }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        subject?.let { s ->
                            MorphingBadge(
                                subjectShape(s.shapeIndex), color.container(dark), s.emoji, 56.dp, active = false,
                                modifier = Modifier.sharedBounds("subject-badge-${s.id}"),
                            )
                            Spacer(Modifier.width(16.dp))
                        }
                        Text(subject?.name ?: "")
                    }
                },
                subtitle = {
                    val n = notebooks?.size ?: 0
                    Text("$n ${plural(n, "zeszyt", "zeszyty", "zeszytów")}")
                },
                navigationIcon = {
                    FilledTonalIconButton(onClick = onBack, shapes = IconButtonDefaults.shapes(), modifier = Modifier.padding(start = 8.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Wróć")
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { menu = true }, shapes = IconButtonDefaults.shapes()) { Icon(Icons.Rounded.MoreVert, "Opcje") }
                        DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(20.dp)) {
                            DropdownMenuItem(
                                text = { Text("Edytuj przedmiot") }, onClick = { menu = false; editSubject = true },
                                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                            )
                            DropdownMenuItem(
                                text = { Text("Usuń przedmiot") }, onClick = { menu = false; confirmDelete = true },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) },
                            )
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = color.container(dark).copy(alpha = 0.45f),
                    scrolledContainerColor = color.container(dark),
                ),
            )
        },
        floatingActionButton = {
            MediumExtendedFloatingActionButton(
                text = { Text("Nowy zeszyt") },
                icon = { Icon(Icons.Rounded.NoteAdd, null) },
                onClick = { newSheet = true },
                expanded = fabExpanded,
                shape = MaterialShapes.Cookie4Sided.toShape().takeIf { !fabExpanded } ?: FloatingActionButtonDefaults.mediumExtendedFabShape,
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val list = notebooks
        when {
            list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ContainedLoadingIndicator() }
            list.isEmpty() -> Column(
                Modifier.fillMaxSize().padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                MorphingBadge(MaterialShapes.Puffy, color.container(dark), "📝", 140.dp, active = false, spin = true)
                Spacer(Modifier.height(20.dp))
                Text("Pusto! Załóż pierwszy zeszyt", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { newSheet = true }, shapes = ButtonDefaults.shapes(),
                    contentPadding = ButtonDefaults.MediumContentPadding,
                    modifier = Modifier.height(ButtonDefaults.MediumContainerHeight),
                ) {
                    Icon(Icons.Rounded.NoteAdd, null); Spacer(Modifier.width(8.dp)); Text("Nowy zeszyt")
                }
            }
            else -> LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(190.dp),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = padding.calculateTopPadding() + 16.dp, bottom = 140.dp),
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalArrangement = Arrangement.spacedBy(26.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(list, key = { it.id }) { nb ->
                    var itemMenu by remember { mutableStateOf(false) }
                    NotebookTile(nb, subject, onClick = { onOpenNotebook(nb.id) }, modifier = Modifier.animateItem()) {
                        Box {
                            IconButton(onClick = { itemMenu = true }, modifier = Modifier.size(36.dp)) { Icon(Icons.Rounded.MoreVert, "Opcje") }
                            DropdownMenu(itemMenu, { itemMenu = false }, shape = RoundedCornerShape(20.dp)) {
                                DropdownMenuItem(
                                    text = { Text("Zmień nazwę / okładkę") }, onClick = { itemMenu = false; editNotebook = nb },
                                    leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, null) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Usuń") },
                                    onClick = {
                                        itemMenu = false
                                        vm.hideNotebook(nb.id)
                                        scope.launch {
                                            val r = snackbar.showSnackbar("Usunięto „${nb.title}”", "Cofnij", duration = SnackbarDuration.Long)
                                            if (r == SnackbarResult.ActionPerformed) vm.restoreNotebook(nb.id) else vm.confirmDeleteNotebook(nb.id)
                                        }
                                    },
                                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (newSheet) {
        NotebookSheet(
            initial = null, subjectColorIndex = subject?.colorIndex ?: 0,
            onDismiss = { newSheet = false },
            onSave = { d -> newSheet = false; vm.createNotebook(d.title, d.paper, d.cover, onOpenNotebook) },
        )
    }
    editNotebook?.let { nb ->
        NotebookSheet(
            initial = NotebookDraft(nb.title, nb.paper, nb.coverIndex), subjectColorIndex = nb.coverIndex,
            onDismiss = { editNotebook = null },
            onSave = { d -> vm.renameNotebook(nb.id, d.title, d.cover); editNotebook = null },
        )
    }
    if (editSubject) subject?.let { s ->
        SubjectSheet(
            initial = SubjectDraft(s.name, s.colorIndex, s.emoji, s.shapeIndex),
            onDismiss = { editSubject = false },
            onSave = { d -> vm.updateSubject(d.name, d.color, d.emoji, d.shape); editSubject = false },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Rounded.DeleteOutline, null) },
            title = { Text("Usunąć „${subject?.name}”?") },
            text = { Text("Wszystkie zeszyty i notatki z tego przedmiotu zostaną trwale usunięte.") },
            confirmButton = {
                Button(
                    onClick = { confirmDelete = false; vm.deleteSubject(onBack) },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shapes = ButtonDefaults.shapes(),
                ) { Text("Usuń") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Anuluj") } },
            shape = RoundedCornerShape(36.dp),
        )
    }
}
