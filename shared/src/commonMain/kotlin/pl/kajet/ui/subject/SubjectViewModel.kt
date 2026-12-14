package pl.kajet.ui.subject

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pl.kajet.data.NotesRepository
import pl.kajet.di.AppContainer
import pl.kajet.model.Notebook
import pl.kajet.model.PaperType
import pl.kajet.model.Subject

class SubjectViewModel(
    private val subjectId: Long,
    private val repo: NotesRepository = AppContainer.repository,
) : ViewModel() {

    private val hidden = MutableStateFlow<Set<Long>>(emptySet())

    val subject: StateFlow<Subject?> =
        repo.observeSubject(subjectId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val notebooks: StateFlow<List<Notebook>?> = combine(repo.observeNotebooks(subjectId), hidden) { list, h ->
        list.filterNot { it.id in h }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun createNotebook(title: String, paper: PaperType, cover: Int, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val id = repo.createNotebook(subjectId, title.ifBlank { "Zeszyt" }, paper, cover)
            onCreated(id)
        }
    }

    fun renameNotebook(id: Long, title: String, cover: Int) {
        viewModelScope.launch { repo.renameNotebook(id, title, cover) }
    }

    fun hideNotebook(id: Long) { hidden.value += id }
    fun restoreNotebook(id: Long) { hidden.value -= id }
    fun confirmDeleteNotebook(id: Long) {
        AppContainer.appScope.launch {
            repo.deleteNotebook(id)
            hidden.value -= id
        }
    }

    fun updateSubject(name: String, color: Int, emoji: String, shape: Int) {
        viewModelScope.launch { repo.updateSubject(subjectId, name, color, emoji, shape) }
    }

    fun deleteSubject(onDone: () -> Unit) {
        AppContainer.appScope.launch { repo.deleteSubject(subjectId) }
        onDone()
    }
}
