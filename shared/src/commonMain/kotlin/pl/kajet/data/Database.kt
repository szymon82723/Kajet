package pl.kajet.data

import androidx.room.ConstructedBy
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorIndex: Int,
    val emoji: String,
    val shapeIndex: Int,
    val position: Int,
    val createdAt: Long,
)

@Entity(
    tableName = "notebooks",
    foreignKeys = [ForeignKey(
        entity = SubjectEntity::class,
        parentColumns = ["id"],
        childColumns = ["subjectId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("subjectId")],
)
data class NotebookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val title: String,
    val paper: String,
    val coverIndex: Int,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "pages",
    foreignKeys = [ForeignKey(
        entity = NotebookEntity::class,
        parentColumns = ["id"],
        childColumns = ["notebookId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("notebookId")],
)
data class PageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val notebookId: Long,
    val position: Int,
    val paper: String,
    val content: String,
    val searchText: String,
    val updatedAt: Long,
)

@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 0,
    val themeMode: String,
    val dynamicColor: Boolean,
    val fingerDrawing: Boolean,
)

data class SubjectWithCount(
    val id: Long,
    val name: String,
    val colorIndex: Int,
    val emoji: String,
    val shapeIndex: Int,
    val notebookCount: Int,
)

data class NotebookWithCount(
    val id: Long,
    val subjectId: Long,
    val title: String,
    val paper: String,
    val coverIndex: Int,
    val updatedAt: Long,
    val pageCount: Int,
)

data class PageSearchRow(
    val notebookId: Long,
    val position: Int,
    val searchText: String,
)

@Dao
interface SubjectDao {
    @Query(
        """SELECT s.id, s.name, s.colorIndex, s.emoji, s.shapeIndex,
           (SELECT COUNT(*) FROM notebooks n WHERE n.subjectId = s.id) AS notebookCount
           FROM subjects s ORDER BY s.position, s.id"""
    )
    fun observeAll(): Flow<List<SubjectWithCount>>

    @Query("SELECT * FROM subjects WHERE id = :id")
    fun observe(id: Long): Flow<SubjectEntity?>

    @Query("SELECT * FROM subjects WHERE id = :id")
    suspend fun get(id: Long): SubjectEntity?

    @Query("SELECT * FROM subjects")
    suspend fun all(): List<SubjectEntity>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM subjects")
    suspend fun nextPosition(): Int

    @Insert
    suspend fun insert(subject: SubjectEntity): Long

    @Update
    suspend fun update(subject: SubjectEntity)

    @Query("DELETE FROM subjects WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface NotebookDao {
    @Query(
        """SELECT n.id, n.subjectId, n.title, n.paper, n.coverIndex, n.updatedAt,
           (SELECT COUNT(*) FROM pages p WHERE p.notebookId = n.id) AS pageCount
           FROM notebooks n WHERE n.subjectId = :subjectId ORDER BY n.updatedAt DESC"""
    )
    fun observeForSubject(subjectId: Long): Flow<List<NotebookWithCount>>

    @Query(
        """SELECT n.id, n.subjectId, n.title, n.paper, n.coverIndex, n.updatedAt,
           (SELECT COUNT(*) FROM pages p WHERE p.notebookId = n.id) AS pageCount
           FROM notebooks n ORDER BY n.updatedAt DESC LIMIT :limit"""
    )
    fun observeRecent(limit: Int): Flow<List<NotebookWithCount>>

    @Query("SELECT * FROM notebooks WHERE id = :id")
    suspend fun get(id: Long): NotebookEntity?

    @Query("SELECT * FROM notebooks")
    suspend fun all(): List<NotebookEntity>

    @Query("SELECT * FROM notebooks WHERE title LIKE '%' || :q || '%' ORDER BY updatedAt DESC")
    suspend fun search(q: String): List<NotebookEntity>

    @Insert
    suspend fun insert(notebook: NotebookEntity): Long

    @Update
    suspend fun update(notebook: NotebookEntity)

    @Query("UPDATE notebooks SET updatedAt = :time WHERE id = :id")
    suspend fun touch(id: Long, time: Long)

    @Query("DELETE FROM notebooks WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface PageDao {
    @Query("SELECT * FROM pages WHERE notebookId = :notebookId ORDER BY position")
    suspend fun forNotebook(notebookId: Long): List<PageEntity>

    @Query("SELECT notebookId, position, searchText FROM pages WHERE searchText LIKE '%' || :q || '%'")
    suspend fun search(q: String): List<PageSearchRow>

    @Insert
    suspend fun insert(page: PageEntity): Long

    @Upsert
    suspend fun upsert(page: PageEntity)

    @Query("UPDATE pages SET content = :content, searchText = :searchText, paper = :paper, updatedAt = :time WHERE id = :id")
    suspend fun updateContent(id: Long, content: String, searchText: String, paper: String, time: Long)

    @Query("UPDATE pages SET position = :position WHERE id = :id")
    suspend fun updatePosition(id: Long, position: Int)

    @Query("DELETE FROM pages WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE id = 0")
    fun observe(): Flow<SettingsEntity?>

    @Upsert
    suspend fun upsert(settings: SettingsEntity)
}

@Database(
    entities = [SubjectEntity::class, NotebookEntity::class, PageEntity::class, SettingsEntity::class],
    version = 1,
)
@ConstructedBy(KajetDatabaseConstructor::class)
abstract class KajetDatabase : RoomDatabase() {
    abstract fun subjects(): SubjectDao
    abstract fun notebooks(): NotebookDao
    abstract fun pages(): PageDao
    abstract fun settings(): SettingsDao
}

@Suppress("KotlinNoActualForExpect")
expect object KajetDatabaseConstructor : RoomDatabaseConstructor<KajetDatabase> {
    override fun initialize(): KajetDatabase
}
