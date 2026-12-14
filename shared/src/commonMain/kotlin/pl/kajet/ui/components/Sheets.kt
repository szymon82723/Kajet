package pl.kajet.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.kajet.model.PaperType
import pl.kajet.ui.editor.PaperPreview
import pl.kajet.ui.theme.SubjectColors
import pl.kajet.ui.theme.SubjectShapes
import pl.kajet.ui.theme.subjectColor
import pl.kajet.ui.theme.subjectShape

data class SubjectDraft(val name: String, val color: Int, val emoji: String, val shape: Int)

@Composable
fun SubjectSheet(
    initial: SubjectDraft?,
    onDismiss: () -> Unit,
    onSave: (SubjectDraft) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var color by remember { mutableIntStateOf(initial?.color ?: 0) }
    var emoji by remember { mutableStateOf(initial?.emoji ?: SubjectEmojis.first()) }
    var shape by remember { mutableIntStateOf(initial?.shape ?: 0) }
    val dark = isSystemInDarkTheme()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, sheetMaxWidth = 720.dp) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp).navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MorphingBadge(subjectShape(shape), subjectColor(color).container(dark), emoji, 88.dp, active = false, spin = true)
                Spacer(Modifier.width(20.dp))
                Column {
                    Text(
                        if (initial == null) "Nowy przedmiot" else "Edytuj przedmiot",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        "Przedmiot to folder na zeszyty",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nazwa, np. Matematyka") },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            if (initial == null) {
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SubjectPresets.forEach { p ->
                        androidx.compose.material3.SuggestionChip(
                            onClick = { name = p.name; emoji = p.emoji; color = p.color; shape = p.shape },
                            label = { Text("${p.emoji}  ${p.name}") },
                            shape = RoundedCornerShape(50),
                        )
                    }
                }
            }

            SectionLabel("Kolor")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SubjectColors.forEachIndexed { i, c ->
                    val selected = i == color
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(c.container(dark))
                            .border(if (selected) 3.dp else 0.dp, MaterialTheme.colorScheme.primary, CircleShape)
                            .clickable { color = i },
                        contentAlignment = Alignment.Center,
                    ) { if (selected) Icon(Icons.Rounded.Check, null, tint = c.onContainer(dark)) }
                }
            }

            SectionLabel("Kształt")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SubjectShapes.forEachIndexed { i, s ->
                    val selected = i == shape
                    Box(
                        Modifier.size(52.dp).clip(RoundedCornerShape(16.dp))
                            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { shape = i },
                        contentAlignment = Alignment.Center,
                    ) {
                        ShapeBox(s, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, 34.dp)
                    }
                }
            }

            SectionLabel("Ikona")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SubjectEmojis.forEach { e ->
                    val selected = e == emoji
                    Box(
                        Modifier.size(48.dp).clip(RoundedCornerShape(if (selected) 24.dp else 14.dp))
                            .background(if (selected) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { emoji = e },
                        contentAlignment = Alignment.Center,
                    ) { Text(e, fontSize = 24.sp) }
                }
            }

            Spacer(Modifier.height(24.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text("Anuluj") }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { onSave(SubjectDraft(name.trim(), color, emoji, shape)) },
                    enabled = name.isNotBlank(),
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = ButtonDefaults.MediumContentPadding,
                    modifier = Modifier.height(ButtonDefaults.MediumContainerHeight),
                ) {
                    Icon(Icons.Rounded.Check, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (initial == null) "Utwórz" else "Zapisz", style = MaterialTheme.typography.titleMedium)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

data class NotebookDraft(val title: String, val paper: PaperType, val cover: Int)

@Composable
fun NotebookSheet(
    initial: NotebookDraft?,
    subjectColorIndex: Int,
    onDismiss: () -> Unit,
    onSave: (NotebookDraft) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var paper by remember { mutableStateOf(initial?.paper ?: PaperType.LINED) }
    var cover by remember { mutableIntStateOf(initial?.cover ?: subjectColorIndex) }
    val dark = isSystemInDarkTheme()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, sheetMaxWidth = 720.dp) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NotebookCover(
                    title = title.ifBlank { "Zeszyt" }, colorIndex = cover, shapeIndex = cover,
                    modifier = Modifier.width(96.dp).height(128.dp), compact = true,
                )
                Spacer(Modifier.width(20.dp))
                Column {
                    Text(if (initial == null) "Nowy zeszyt" else "Edytuj zeszyt", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        if (initial == null) "Wybierz nazwę i rodzaj kartek" else "Zmień nazwę lub okładkę",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = title, onValueChange = { title = it },
                label = { Text("Tytuł, np. Funkcje kwadratowe") },
                singleLine = true, shape = RoundedCornerShape(20.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            if (initial == null) {
                SectionLabel("Kartki")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    PaperType.entries.forEachIndexed { i, p ->
                        SegmentedButton(
                            selected = paper == p,
                            onClick = { paper = p },
                            shape = SegmentedButtonDefaults.itemShape(i, PaperType.entries.size),
                            icon = { PaperPreview(p, selected = paper == p, size = 22) },
                            label = { Text(p.label) },
                        )
                    }
                }
            }
            SectionLabel("Okładka")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SubjectColors.forEachIndexed { i, c ->
                    val selected = i == cover
                    Box(
                        Modifier.size(44.dp).clip(if (selected) RoundedCornerShape(14.dp) else CircleShape).background(c.container(dark))
                            .border(if (selected) 3.dp else 0.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                            .clickable { cover = i },
                        contentAlignment = Alignment.Center,
                    ) { if (selected) Icon(Icons.Rounded.Check, null, tint = c.onContainer(dark)) }
                }
            }
            Spacer(Modifier.height(24.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text("Anuluj") }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { onSave(NotebookDraft(title.trim(), paper, cover)) },
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = ButtonDefaults.MediumContentPadding,
                    modifier = Modifier.height(ButtonDefaults.MediumContainerHeight),
                ) {
                    Icon(Icons.Rounded.Check, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (initial == null) "Utwórz i pisz" else "Zapisz", style = MaterialTheme.typography.titleMedium)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 22.dp, bottom = 10.dp),
    )
}

/** Notebook cover: subject colour, a big Material shape peeking out, a paper label with the title. */
@Composable
fun NotebookCover(
    title: String,
    colorIndex: Int,
    shapeIndex: Int,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    compact: Boolean = false,
) {
    val dark = isSystemInDarkTheme()
    val c = subjectColor(colorIndex)
    val bg = c.container(dark)
    val on = c.onContainer(dark)
    Box(
        modifier
            .clip(RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 28.dp, bottomEnd = 28.dp))
            .background(bg)
    ) {
        // decorative shapes
        ShapeBox(
            subjectShape(shapeIndex), on.copy(alpha = 0.10f), if (compact) 90.dp else 180.dp,
            Modifier.align(Alignment.BottomEnd).padding(0.dp).offsetFraction(0.35f, 0.3f),
        )
        ShapeBox(
            MaterialShapes.Circle, on.copy(alpha = 0.07f), if (compact) 30.dp else 60.dp,
            Modifier.align(Alignment.TopEnd).padding(if (compact) 8.dp else 18.dp),
        )
        // spine
        Box(Modifier.width(if (compact) 8.dp else 14.dp).height(2000.dp).background(on.copy(alpha = 0.16f)))
        // label
        Column(
            Modifier.align(Alignment.CenterStart).padding(start = if (compact) 16.dp else 28.dp, end = 12.dp)
                .clip(RoundedCornerShape(if (compact) 8.dp else 14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f))
                .padding(horizontal = if (compact) 8.dp else 14.dp, vertical = if (compact) 6.dp else 10.dp)
        ) {
            Text(
                title,
                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            if (subtitle != null && !compact) {
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun Modifier.offsetFraction(fx: Float, fy: Float) = this.then(
    Modifier.layout { measurable, constraints ->
        val p = measurable.measure(constraints)
        layout(p.width, p.height) { p.place((p.width * fx).toInt(), (p.height * fy).toInt()) }
    }
)
