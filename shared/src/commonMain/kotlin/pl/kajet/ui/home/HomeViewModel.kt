package pl.kajet.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pl.kajet.data.NotesRepository
import pl.kajet.di.AppContainer
import pl.kajet.model.AppSettings
import pl.kajet.model.Notebook
import pl.kajet.model.PaperType
import pl.kajet.model.SearchHit
import pl.kajet.model.Subject
import kotlin.time.Clock
import kotlin.time.Instant

class HomeViewModel(private val repo: NotesRepository = AppContainer.repository) : ViewModel() {

    /** Ids hidden while the "Cofnij" snackbar is showing; deleted for real when it goes away. */
    private val pendingDelete = MutableStateFlow<Set<Long>>(emptySet())

    val subjects: StateFlow<List<Subject>?> = combine(repo.observeSubjects(), pendingDelete) { list, hidden ->
        list.filterNot { it.id in hidden }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val recent: StateFlow<List<Pair<Notebook, Subject?>>> =
        combine(repo.observeRecent(24), repo.observeSubjects(), pendingDelete) { nbs, subs, hidden ->
            val byId = subs.associateBy { it.id }
            nbs.filterNot { it.subjectId in hidden }.map { it to byId[it.subjectId] }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<AppSettings> =
        repo.observeSettings().stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    // ---- Search ----
    val query = MutableStateFlow("")
    var searching by mutableStateOf(false); private set

    @OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val results: StateFlow<List<SearchHit>> = query.debounce(220).mapLatest { q ->
        searching = true
        val r = repo.search(q)
        searching = false
        r
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun createSubject(name: String, color: Int, emoji: String, shape: Int) {
        if (name.isBlank()) return
        viewModelScope.launch { repo.createSubject(name, color, emoji, shape) }
    }

    fun updateSubject(id: Long, name: String, color: Int, emoji: String, shape: Int) {
        viewModelScope.launch { repo.updateSubject(id, name, color, emoji, shape) }
    }

    fun hideSubject(id: Long) { pendingDelete.value += id }
    fun restoreSubject(id: Long) { pendingDelete.value -= id }
    fun confirmDeleteSubject(id: Long) {
        AppContainer.appScope.launch {
            repo.deleteSubject(id)
            pendingDelete.value -= id
        }
    }

    /** One tap → a fresh notebook in "Szybkie notatki", opened straight away. */
    fun quickNote(onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val subjects = subjects.value.orEmpty()
            val subjectId = subjects.firstOrNull { it.name == QUICK_SUBJECT }?.id
                ?: repo.createSubject(QUICK_SUBJECT, 5, "⚡", 7)
            val nbId = repo.createNotebook(subjectId, "Notatka ${today()}", PaperType.LINED, 5)
            onCreated(nbId)
        }
    }

    fun saveSettings(s: AppSettings) { viewModelScope.launch { repo.saveSettings(s) } }

    companion object {
        const val QUICK_SUBJECT = "Szybkie notatki"
    }
}

fun today(): String = formatDate(Clock.System.now().toEpochMilliseconds())

/** dd.MM.yyyy without pulling kotlinx-datetime (UTC is fine for a label). */
fun formatDate(epochMillis: Long): String {
    val days = Instant.fromEpochMilliseconds(epochMillis).epochSeconds / 86_400
    // Civil-from-days (Howard Hinnant)
    val z = days + 719_468
    val era = (if (z >= 0) z else z - 146_096) / 146_097
    val doe = z - era * 146_097
    val yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365
    val y = yoe + era * 400
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = doy - (153 * mp + 2) / 5 + 1
    val m = if (mp < 10) mp + 3 else mp - 9
    val year = if (m <= 2) y + 1 else y
    return "${d.toString().padStart(2, '0')}.${m.toString().padStart(2, '0')}.$year"
}

fun relativeTime(epochMillis: Long): String {
    val diff = Clock.System.now().toEpochMilliseconds() - epochMillis
    val min = diff / 60_000
    return when {
        min < 1 -> "przed chwilą"
        min < 60 -> "$min min temu"
        min < 60 * 24 -> "${min / 60} godz. temu"
        min < 60 * 24 * 2 -> "wczoraj"
        min < 60 * 24 * 7 -> "${min / (60 * 24)} dni temu"
        else -> formatDate(epochMillis)
    }
}
