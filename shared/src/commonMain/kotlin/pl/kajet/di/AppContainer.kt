package pl.kajet.di

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import pl.kajet.data.NotesRepository
import pl.kajet.platform.databaseBuilder

/** Tiny manual DI container – no framework needed,. */
object AppContainer {
    /** Outlives screens, so pending saves survive navigation. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val repository: NotesRepository by lazy {
        val db = databaseBuilder()
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        NotesRepository(db)
    }
}
