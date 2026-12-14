package pl.kajet.ui.search

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import pl.kajet.model.SearchHit
import pl.kajet.ui.components.MorphingBadge
import pl.kajet.ui.home.HomeViewModel
import pl.kajet.ui.theme.subjectColor
import pl.kajet.ui.theme.subjectShape

@Composable
fun SearchTab(vm: HomeViewModel, onOpenSubject: (Long) -> Unit, onOpenNotebook: (Long, Int) -> Unit) {
    val query by vm.query.collectAsState()
    val results by vm.results.collectAsState()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val dark = isSystemInDarkTheme()

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(28.dp))
        Text("Szukaj w notatkach", style = MaterialTheme.typography.displaySmall, modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth())
        Spacer(Modifier.height(16.dp))
        TextField(
            value = query,
            onValueChange = { vm.query.value = it },
            placeholder = { Text("Przedmiot, tytuł zeszytu lub wpisany tekst…") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick = { vm.query.value = "" }) { Icon(Icons.Rounded.Clear, "Wyczyść") }
            },
            singleLine = true,
            shape = RoundedCornerShape(50),
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
            modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth().height(64.dp).focusRequester(focus),
        )
        Spacer(Modifier.height(16.dp))
        Box(Modifier.widthIn(max = 840.dp).fillMaxSize()) {
            when {
                vm.searching -> LoadingIndicator(Modifier.align(Alignment.TopCenter).padding(top = 40.dp).size(64.dp))
                query.isBlank() -> Hint("🔎", "Wpisz, czego szukasz", "Przeszukam nazwy przedmiotów, zeszytów i tekst wpisany z klawiatury.")
                results.isEmpty() -> Hint("🤷", "Brak wyników", "Spróbuj innego słowa.")
                else -> LazyColumn(contentPadding = PaddingValues(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    itemsIndexed(results) { i, hit ->
                        val shape = when {
                            results.size == 1 -> RoundedCornerShape(28.dp)
                            i == 0 -> RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                            i == results.lastIndex -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 28.dp, bottomEnd = 28.dp)
                            else -> RoundedCornerShape(6.dp)
                        }
                        val (subject, title, supporting, onClick) = when (hit) {
                            is SearchHit.SubjectHit -> Quad(hit.subject, highlight(hit.subject.name, query), AnnotatedString("Przedmiot"), { onOpenSubject(hit.subject.id) })
                            is SearchHit.NotebookHit -> Quad(hit.subject, highlight(hit.notebook.title, query), AnnotatedString("Zeszyt · ${hit.subject.name}"), { onOpenNotebook(hit.notebook.id, 0) })
                            is SearchHit.PageHit -> Quad(
                                hit.subject, AnnotatedString("${hit.notebook.title} · strona ${hit.pageIndex + 1}"),
                                highlight(hit.snippet, query), { onOpenNotebook(hit.notebook.id, hit.pageIndex) },
                            )
                        }
                        Surface(onClick = onClick, shape = shape, color = MaterialTheme.colorScheme.surfaceContainer) {
                            ListItem(
                                headlineContent = { Text(title, style = MaterialTheme.typography.titleMedium) },
                                supportingContent = { Text(supporting, maxLines = 2) },
                                leadingContent = {
                                    MorphingBadge(subjectShape(subject.shapeIndex), subjectColor(subject.colorIndex).container(dark), subject.emoji, 48.dp, active = false)
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier.clip(shape),
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

@Composable
private fun highlight(text: String, q: String): AnnotatedString {
    val color = MaterialTheme.colorScheme.primary
    return buildAnnotatedString {
        if (q.isBlank()) { append(text); return@buildAnnotatedString }
        var start = 0
        while (true) {
            val i = text.indexOf(q, start, ignoreCase = true)
            if (i < 0) { append(text.substring(start)); break }
            append(text.substring(start, i))
            withStyle(SpanStyle(color = color, fontWeight = FontWeight.Black)) { append(text.substring(i, i + q.length)) }
            start = i + q.length
        }
    }
}

@Composable
private fun Hint(emoji: String, title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        MorphingBadge(MaterialShapes.SoftBurst, MaterialTheme.colorScheme.secondaryContainer, emoji, 120.dp, active = false, spin = true)
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
