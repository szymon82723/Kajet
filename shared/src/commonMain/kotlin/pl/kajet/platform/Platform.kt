package pl.kajet.platform

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.room.RoomDatabase
import pl.kajet.data.KajetDatabase
import pl.kajet.model.Page

/** Room builder pointing at the platform's private storage. */
expect fun databaseBuilder(): RoomDatabase.Builder<KajetDatabase>

/** Whether the OS offers wallpaper-based (Material You) colours. */
expect val supportsDynamicColor: Boolean

/** Material You scheme from the wallpaper, or null when unavailable. */
@Composable
expect fun dynamicColorScheme(dark: Boolean): ColorScheme?

/** Renders the pages to a PDF and opens the system share sheet. Returns false on failure. */
expect suspend fun exportAndSharePdf(title: String, pages: List<Page>): Boolean

/** Picked image, already copied into private storage. [file] is a name for [loadImage]. */
data class PickedImage(val file: String, val width: Int, val height: Int)

/** Returns a launcher that opens the system photo picker (no permissions needed). */
@Composable
expect fun rememberImagePicker(onPicked: (PickedImage?) -> Unit): () -> Unit

/** Decodes an image saved by the picker. */
expect fun loadImage(file: String): ImageBitmap?

/** Decoded images are reused across pages, redraws and PDF export. */
object ImageCache {
    private val map = HashMap<String, ImageBitmap?>()
    fun get(file: String): ImageBitmap? = map.getOrPut(file) { runCatching { loadImage(file) }.getOrNull() }
}
