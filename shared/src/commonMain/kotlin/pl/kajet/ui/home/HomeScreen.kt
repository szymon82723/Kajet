package pl.kajet.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import pl.kajet.model.Notebook
import pl.kajet.model.Subject
import pl.kajet.sharedBounds
import pl.kajet.ui.components.MorphingBadge
import pl.kajet.ui.components.NotebookCover
import pl.kajet.ui.components.SubjectDraft
import pl.kajet.ui.components.SubjectPresets
import pl.kajet.ui.components.SubjectSheet
import pl.kajet.ui.search.SearchTab
import pl.kajet.ui.settings.SettingsTab
import pl.kajet.ui.theme.subjectColor
import pl.kajet.ui.theme.subjectShape

enum class HomeTab(val label: String, val icon: ImageVector, val iconSelected: ImageVector) {
    SUBJECTS("Przedmioty", Icons.Outlined.Folder, Icons.Rounded.Folder),
    RECENT("Ostatnie", Icons.Rounded.History, Icons.Rounded.History),
    SEARCH("Szukaj", Icons.Outlined.Search, Icons.Rounded.Search),
    SETTINGS("Ustawienia", Icons.Outlined.Settings, Icons.Rounded.Settings),
}

@Composable
fun HomeScreen(onOpenSubject: (Long) -> Unit, onOpenNotebook: (Long, Int) -> Unit) {
    val vm: HomeViewModel = viewModel { HomeViewModel() }
    var tab by rememberSaveable { mutableStateOf(HomeTab.SUBJECTS) }
    val haptics = LocalHapticFeedback.current

    Row(Modifier.fillMaxSize()) {
        WideNavigationRail(
            header = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(96.dp).padding(vertical = 12.dp)) {
                    MorphingBadge(
                        MaterialShapes.Cookie12Sided, MaterialTheme.colorScheme.primaryContainer, "📓", 56.dp,
                        active = false, spin = true,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Kajet", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
            },
        ) {
            HomeTab.entries.forEach { t ->
                WideNavigationRailItem(
                    selected = tab == t,
                    onClick = { tab = t; haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) },
                    icon = { Icon(if (tab == t) t.iconSelected else t.icon, null) },
                    label = { Text(t.label) },
                    railExpanded = false,
                )
            }
        }
        val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        val fastEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                (fadeIn(effects) + scaleIn(spatial, initialScale = 0.97f)) togetherWith fadeOut(fastEffects)
            },
            modifier = Modifier.weight(1f),
        ) { t ->
            when (t) {
                HomeTab.SUBJECTS -> SubjectsTab(vm, onOpenSubject, onOpenNotebook)
                HomeTab.RECENT -> RecentTab(vm, onOpenNotebook)
                HomeTab.SEARCH -> SearchTab(vm, onOpenSubject, onOpenNotebook)
                HomeTab.SETTINGS -> SettingsTab(vm)
            }
        }
    }
}

@Composable
private fun SubjectsTab(vm: HomeViewModel, onOpenSubject: (Long) -> Unit, onOpenNotebook: (Long, Int) -> Unit) {
    val subjects by vm.subjects.collectAsState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var sheet by remember { mutableStateOf<Pair<Boolean, Subject?>?>(null) }
    var fabOpen by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun deleteWithUndo(s: Subject) {
        vm.hideSubject(s.id)
        scope.launch {
            val r = snackbar.showSnackbar(
                "Usunięto „${s.name}” i jego zeszyty", actionLabel = "Cofnij", duration = SnackbarDuration.Long,
            )
            if (r == SnackbarResult.ActionPerformed) vm.restoreSubject(s.id) else vm.confirmDeleteSubject(s.id)
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            val list = subjects.orEmpty()
            LargeFlexibleTopAppBar(
                title = { Text("Twoje przedmioty") },
                subtitle = {
                    Text(
                        when (list.size) {
                            0 -> "Zacznij od dodania przedmiotu"
                            else -> "${list.size} ${plural(list.size, "przedmiot", "przedmioty", "przedmiotów")} · " +
                                "${list.sumOf { it.notebookCount }} ${plural(list.sumOf { it.notebookCount }, "zeszyt", "zeszyty", "zeszytów")}"
                        }
                    )
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButtonMenu(
                expanded = fabOpen,
                button = {
                    ToggleFloatingActionButton(checked = fabOpen, onCheckedChange = { fabOpen = !fabOpen }) {
                        val icon = if (checkedProgress > 0.5f) Icons.Rounded.Close else Icons.Rounded.Add
                        Icon(rememberVectorPainter(icon), "Dodaj", Modifier.animateIcon({ checkedProgress }))
                    }
                },
            ) {
                FloatingActionButtonMenuItem(
                    onClick = { fabOpen = false; vm.quickNote { onOpenNotebook(it, 0) } },
                    text = { Text("Szybka notatka") },
                    icon = { Icon(Icons.Rounded.Bolt, null) },
                )
                FloatingActionButtonMenuItem(
                    onClick = { fabOpen = false; sheet = true to null },
                    text = { Text("Nowy przedmiot") },
                    icon = { Icon(Icons.Rounded.CreateNewFolder, null) },
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        val list = subjects
        when {
            list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ContainedLoadingIndicator(Modifier.size(84.dp))
            }
            list.isEmpty() -> EmptySubjects(padding, onPreset = { p -> vm.createSubject(p.name, p.color, p.emoji, p.shape) }) {
                sheet = true to null
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(220.dp),
                contentPadding = PaddingValues(
                    start = 24.dp, end = 24.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 120.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(list, key = { it.id }) { s ->
                    SubjectCard(
                        s,
                        onClick = { onOpenSubject(s.id) },
                        onEdit = { sheet = true to s },
                        onDelete = { deleteWithUndo(s) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    sheet?.let { (_, editing) ->
        SubjectSheet(
            initial = editing?.let { SubjectDraft(it.name, it.colorIndex, it.emoji, it.shapeIndex) },
            onDismiss = { sheet = null },
            onSave = { d ->
                if (editing == null) vm.createSubject(d.name, d.color, d.emoji, d.shape)
                else vm.updateSubject(editing.id, d.name, d.color, d.emoji, d.shape)
                sheet = null
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SubjectCard(s: Subject, onClick: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val color = subjectColor(s.colorIndex)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by animateDpAsState(if (pressed) 48.dp else 28.dp, MaterialTheme.motionScheme.fastSpatialSpec())
    var menu by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    Card(
        shape = RoundedCornerShape(corner),
        colors = CardDefaults.cardColors(containerColor = color.container(dark), contentColor = color.onContainer(dark)),
        modifier = modifier
            .aspectRatio(1.05f)
            .combinedClickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
                onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menu = true },
            ),
    ) {
        Box(Modifier.fillMaxSize().padding(20.dp)) {
            MorphingBadge(
                subjectShape(s.shapeIndex),
                MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
                s.emoji, 92.dp, active = pressed,
                modifier = Modifier.sharedBounds("subject-badge-${s.id}"),
            )
            Box(Modifier.align(Alignment.TopEnd)) {
                IconButton(onClick = { menu = true }, shapes = IconButtonDefaults.shapes()) {
                    Icon(Icons.Rounded.MoreVert, "Opcje", tint = color.onContainer(dark))
                }
                DropdownMenu(menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(20.dp)) {
                    DropdownMenuItem(text = { Text("Edytuj") }, onClick = { menu = false; onEdit() }, leadingIcon = { Icon(Icons.Rounded.Edit, null) })
                    DropdownMenuItem(text = { Text("Usuń") }, onClick = { menu = false; onDelete() }, leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) })
                }
            }
            Column(Modifier.align(Alignment.BottomStart)) {
                Text(
                    s.name, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold),
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Badge(containerColor = color.onContainer(dark), contentColor = color.container(dark)) {
                    Text(
                        "${s.notebookCount} ${plural(s.notebookCount, "zeszyt", "zeszyty", "zeszytów")}",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptySubjects(padding: PaddingValues, onPreset: (pl.kajet.ui.components.SubjectPreset) -> Unit, onCustom: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(padding).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        MorphingBadge(MaterialShapes.Cookie9Sided, MaterialTheme.colorScheme.tertiaryContainer, "🎒", 160.dp, active = false, spin = true)
        Spacer(Modifier.height(24.dp))
        Text("Gotowy na lekcje?", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "Dodaj przedmioty jednym dotknięciem albo stwórz własny.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        FlowRow(
            Modifier.widthIn(max = 720.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SubjectPresets.forEach { p ->
                SuggestionChip(onClick = { onPreset(p) }, label = { Text("${p.emoji}  ${p.name}") }, shape = RoundedCornerShape(50))
            }
            SuggestionChip(onClick = onCustom, label = { Text("＋  Własny…") }, shape = RoundedCornerShape(50))
        }
    }
}

@Composable
private fun RecentTab(vm: HomeViewModel, onOpenNotebook: (Long, Int) -> Unit) {
    val recent by vm.recent.collectAsState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Ostatnio otwierane") },
                subtitle = { Text("Wróć tam, gdzie skończyłeś") },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        if (recent.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                MorphingBadge(MaterialShapes.Clover8Leaf, MaterialTheme.colorScheme.secondaryContainer, "🕒", 120.dp, active = false, spin = true)
                Spacer(Modifier.height(16.dp))
                Text("Nic tu jeszcze nie ma", style = MaterialTheme.typography.headlineSmall)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(180.dp),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                items(recent, key = { it.first.id }) { (nb, s) ->
                    NotebookTile(nb, s, onClick = { onOpenNotebook(nb.id, 0) }, modifier = Modifier.animateItem())
                }
                item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(8.dp)) }
            }
        }
    }
}

@Composable
fun NotebookTile(nb: Notebook, subject: Subject?, onClick: () -> Unit, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lift by animateDpAsState(if (pressed) 1.dp else 6.dp, MaterialTheme.motionScheme.fastSpatialSpec())
    Column(modifier) {
        ElevatedCard(
            onClick = onClick,
            interactionSource = interaction,
            shape = RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 28.dp, bottomEnd = 28.dp),
            elevation = CardDefaults.elevatedCardElevation(defaultElevation = lift),
            modifier = Modifier.fillMaxWidth().aspectRatio(0.74f),
        ) {
            NotebookCover(
                title = nb.title, colorIndex = nb.coverIndex, shapeIndex = subject?.shapeIndex ?: nb.coverIndex,
                subtitle = "${nb.pageCount} ${plural(nb.pageCount, "strona", "strony", "stron")}",
                modifier = Modifier.fillMaxSize(),
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (subject != null) {
                    Text(
                        "${subject.emoji} ${subject.name}", style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(relativeTime(nb.updatedAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            trailing()
        }
    }
}

fun plural(n: Int, one: String, few: String, many: String): String {
    val mod10 = n % 10; val mod100 = n % 100
    return when {
        n == 1 -> one
        mod10 in 2..4 && mod100 !in 12..14 -> few
        else -> many
    }
}
