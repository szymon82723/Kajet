package pl.kajet.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import pl.kajet.model.AppSettings
import pl.kajet.model.Notebook
import pl.kajet.model.Page
import pl.kajet.model.PageContent
import pl.kajet.model.PaperType
import pl.kajet.model.SearchHit
import pl.kajet.model.Subject
import pl.kajet.model.ThemeMode
import kotlin.time.Clock

private fun now() = Clock.System.now().toEpochMilliseconds()

val ContentJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
}

fun encodeContent(content: PageContent): String = ContentJson.encodeToString(PageContent.serializer(), content)

fun decodeContent(raw: String): PageContent =
    if (raw.isBlank()) PageContent() else runCatching {
        ContentJson.decodeFromString(PageContent.serializer(), raw)
    }.getOrElse { PageContent() }

private fun paperOf(raw: String) = PaperType.entries.firstOrNull { it.name == raw } ?: PaperType.LINED

private fun SubjectWithCount.toModel() = Subject(id, name, colorIndex, emoji, shapeIndex, notebookCount)
private fun SubjectEntity.toModel() = Subject(id, name, colorIndex, emoji, shapeIndex)
private fun NotebookWithCount.toModel() = Notebook(id, subjectId, title, paperOf(paper), coverIndex, updatedAt, pageCount)
private fun NotebookEntity.toModel() = Notebook(id, subjectId, title, paperOf(paper), coverIndex, updatedAt)
private fun PageEntity.toModel() = Page(id, notebookId, position, paperOf(paper), decodeContent(content))

class NotesRepository(private val db: KajetDatabase) {

    // ---- Subjects ----
    fun observeSubjects(): Flow<List<Subject>> = db.subjects().observeAll().map { list -> list.map { it.toModel() } }

    fun observeSubject(id: Long): Flow<Subject?> = db.subjects().observe(id).map { it?.toModel() }

    suspend fun createSubject(name: String, colorIndex: Int, emoji: String, shapeIndex: Int): Long =
        db.subjects().insert(
            SubjectEntity(
                name = name.trim(),
                colorIndex = colorIndex,
                emoji = emoji,
                shapeIndex = shapeIndex,
                position = db.subjects().nextPosition(),
                createdAt = now(),
            )
        )

    suspend fun updateSubject(id: Long, name: String, colorIndex: Int, emoji: String, shapeIndex: Int) {
        val current = db.subjects().get(id) ?: return
        db.subjects().update(current.copy(name = name.trim(), colorIndex = colorIndex, emoji = emoji, shapeIndex = shapeIndex))
    }

    suspend fun deleteSubject(id: Long) = db.subjects().delete(id)

    // ---- Notebooks ----
    fun observeNotebooks(subjectId: Long): Flow<List<Notebook>> =
        db.notebooks().observeForSubject(subjectId).map { list -> list.map { it.toModel() } }

    fun observeRecent(limit: Int = 12): Flow<List<Notebook>> =
        db.notebooks().observeRecent(limit).map { list -> list.map { it.toModel() } }

    suspend fun getNotebook(id: Long): Notebook? = db.notebooks().get(id)?.toModel()

    suspend fun getSubject(id: Long): Subject? = db.subjects().get(id)?.toModel()

    suspend fun createNotebook(subjectId: Long, title: String, paper: PaperType, coverIndex: Int): Long {
        val time = now()
        val id = db.notebooks().insert(
            NotebookEntity(
                subjectId = subjectId,
                title = title.trim(),
                paper = paper.name,
                coverIndex = coverIndex,
                createdAt = time,
                updatedAt = time,
            )
        )
        addPage(id, 0, paper)
        return id
    }

    suspend fun renameNotebook(id: Long, title: String, coverIndex: Int) {
        val current = db.notebooks().get(id) ?: return
        db.notebooks().update(current.copy(title = title.trim(), coverIndex = coverIndex))
    }

    suspend fun deleteNotebook(id: Long) = db.notebooks().delete(id)

    // ---- Pages ----
    suspend fun loadPages(notebookId: Long): List<Page> = db.pages().forNotebook(notebookId).map { it.toModel() }

    suspend fun addPage(notebookId: Long, position: Int, paper: PaperType): Page {
        val existing = db.pages().forNotebook(notebookId)
        existing.filter { it.position >= position }.forEach { db.pages().updatePosition(it.id, it.position + 1) }
        val entity = PageEntity(
            notebookId = notebookId,
            position = position,
            paper = paper.name,
            content = "",
            searchText = "",
            updatedAt = now(),
        )
        val id = db.pages().insert(entity)
        db.notebooks().touch(notebookId, now())
        return entity.copy(id = id).toModel()
    }

    suspend fun savePage(notebookId: Long, pageId: Long, paper: PaperType, content: PageContent) {
        val time = now()
        db.pages().updateContent(pageId, encodeContent(content), content.searchText, paper.name, time)
        db.notebooks().touch(notebookId, time)
    }

    suspend fun deletePage(notebookId: Long, pageId: Long) {
        db.pages().delete(pageId)
        db.pages().forNotebook(notebookId).forEachIndexed { index, page ->
            if (page.position != index) db.pages().updatePosition(page.id, index)
        }
        db.notebooks().touch(notebookId, now())
    }

    // ---- Search ----
    suspend fun search(query: String): List<SearchHit> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val subjects = db.subjects().all().associateBy { it.id }
        val notebooks = db.notebooks().all().associateBy { it.id }
        val hits = mutableListOf<SearchHit>()
        subjects.values.filter { it.name.contains(q, ignoreCase = true) }
            .forEach { hits += SearchHit.SubjectHit(it.toModel()) }
        db.notebooks().search(q).forEach { nb ->
            val s = subjects[nb.subjectId] ?: return@forEach
            hits += SearchHit.NotebookHit(nb.toModel(), s.toModel())
        }
        db.pages().search(q).forEach { row ->
            val nb = notebooks[row.notebookId] ?: return@forEach
            val s = subjects[nb.subjectId] ?: return@forEach
            hits += SearchHit.PageHit(nb.toModel(), s.toModel(), row.position, snippet(row.searchText, q))
        }
        return hits
    }

    private fun snippet(text: String, q: String): String {
        val idx = text.indexOf(q, ignoreCase = true).coerceAtLeast(0)
        val start = (idx - 40).coerceAtLeast(0)
        val end = (idx + q.length + 60).coerceAtMost(text.length)
        return (if (start > 0) "…" else "") + text.substring(start, end).replace('\n', ' ') + (if (end < text.length) "…" else "")
    }

    // ---- Settings ----
    fun observeSettings(): Flow<AppSettings> = db.settings().observe().map { e ->
        if (e == null) AppSettings() else AppSettings(
            themeMode = ThemeMode.entries.firstOrNull { it.name == e.themeMode } ?: ThemeMode.SYSTEM,
            dynamicColor = e.dynamicColor,
            fingerDrawing = e.fingerDrawing,
        )
    }

    suspend fun saveSettings(settings: AppSettings) = db.settings().upsert(
        SettingsEntity(
            themeMode = settings.themeMode.name,
            dynamicColor = settings.dynamicColor,
            fingerDrawing = settings.fingerDrawing,
        )
    )
}
