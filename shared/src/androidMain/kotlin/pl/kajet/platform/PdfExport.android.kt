package pl.kajet.platform

import android.content.Intent
import android.graphics.pdf.PdfDocument
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.kajet.model.Page
import pl.kajet.ui.editor.drawWholePage
import java.io.File

// A4 in PostScript points.
private const val A4_W = 595
private const val A4_H = 842

actual suspend fun exportAndSharePdf(title: String, pages: List<Page>): Boolean {
    val ctx = AndroidPlatform.context
    val file = withContext(Dispatchers.Default) {
        val doc = PdfDocument()
        val density = Density(1f)
        val measurer = TextMeasurer(createFontFamilyResolver(ctx), density, LayoutDirection.Ltr)
        try {
            pages.sortedBy { it.position }.forEachIndexed { i, page ->
                val info = PdfDocument.PageInfo.Builder(A4_W, A4_H, i + 1).create()
                val pdfPage = doc.startPage(info)
                CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(pdfPage.canvas), Size(A4_W.toFloat(), A4_H.toFloat())) {
                    drawWholePage(page.paper, page.content, measurer)
                }
                doc.finishPage(pdfPage)
            }
            val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
            val safe = title.replace(Regex("[^\\p{L}\\p{N} _-]"), "_").trim().ifBlank { "notatki" }
            File(dir, "$safe.pdf").also { out -> out.outputStream().use { doc.writeTo(it) } }
        } finally {
            doc.close()
        }
    }
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(send, "Udostępnij „$title”").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    ctx.startActivity(chooser)
    return true
}
