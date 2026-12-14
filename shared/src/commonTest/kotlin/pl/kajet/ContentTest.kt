package pl.kajet

import pl.kajet.data.decodeContent
import pl.kajet.data.encodeContent
import pl.kajet.model.PageContent
import pl.kajet.model.Stroke
import pl.kajet.model.StrokeKind
import pl.kajet.model.TextBox
import pl.kajet.ui.editor.pointInPolygon
import pl.kajet.ui.editor.strokeHitsCircle
import pl.kajet.ui.home.formatDate
import pl.kajet.ui.home.plural
import kotlin.test.Test
import pl.kajet.ui.editor.project
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ContentTest {
    private val stroke = Stroke(7, StrokeKind.PEN, 0xFF1E4FD8, 3.6f, floatArrayOf(10f, 10f, 0.5f, 100f, 10f, 0.8f))

    @Test
    fun contentRoundTripsThroughJson() {
        val content = PageContent(listOf(stroke), listOf(TextBox(1, 120f, 200f, 600f, "Twierdzenie Pitagorasa")))
        val decoded = decodeContent(encodeContent(content))
        assertEquals(1, decoded.strokes.size)
        assertTrue(decoded.strokes[0].points.contentEquals(stroke.points))
        assertEquals(StrokeKind.PEN, decoded.strokes[0].kind)
        assertEquals("Twierdzenie Pitagorasa", decoded.texts[0].text)
        assertEquals("Twierdzenie Pitagorasa", decoded.searchText)
    }

    @Test
    fun brokenJsonGivesEmptyPage() {
        assertTrue(decodeContent("{not json").isEmpty)
        assertTrue(decodeContent("").isEmpty)
    }

    @Test
    fun eraserHitsSegmentBetweenPoints() {
        assertTrue(strokeHitsCircle(stroke, 55f, 14f, 5f))
        assertFalse(strokeHitsCircle(stroke, 55f, 60f, 5f))
    }

    @Test
    fun lassoPolygonContainment() {
        val square = floatArrayOf(0f, 0f, 100f, 0f, 100f, 100f, 0f, 100f)
        assertTrue(pointInPolygon(50f, 50f, square, 4))
        assertFalse(pointInPolygon(150f, 50f, square, 4))
    }

    @Test
    fun polishPluralsAndDates() {
        assertEquals("zeszyt", plural(1, "zeszyt", "zeszyty", "zeszytów"))
        assertEquals("zeszyty", plural(3, "zeszyt", "zeszyty", "zeszytów"))
        assertEquals("zeszytów", plural(12, "zeszyt", "zeszyty", "zeszytów"))
        assertEquals("zeszyty", plural(22, "zeszyt", "zeszyty", "zeszytów"))
        assertEquals("14.12.2026", formatDate(1_797_249_600_000))
    }

    @Test
    fun tableCellLookupAndSearch() {
        val t = pl.kajet.model.TableItem(1, 100f, 200f, listOf(100f, 200f), 40f, listOf(listOf("x", "y"), listOf("1", "")))
        assertEquals(0 to 0, t.cellAt(150f, 210f))
        assertEquals(1 to 1, t.cellAt(350f, 270f))
        assertEquals(null, t.cellAt(50f, 210f))
        val content = PageContent(tables = listOf(t.withCell(1, 1, "delta")))
        assertTrue("delta" in content.searchText)
    }

    @Test
    fun notesSavedBeforeImagesAndTablesStillLoad() {
        val old = """{"strokes":[],"texts":[{"id":1,"x":1.0,"y":2.0,"width":300.0,"text":"stare"}]}"""
        val c = decodeContent(old)
        assertEquals("stare", c.texts.single().text)
        assertTrue(c.images.isEmpty() && c.tables.isEmpty())
    }

    @Test
    fun rulerSnapsPenToItsEdge() {
        val g = pl.kajet.ui.editor.GuideState()
        g.length = 400f; g.thickness = 80f
        g.toggle(pl.kajet.ui.editor.GuideType.RULER, androidx.compose.ui.geometry.Offset(500f, 500f))
        assertTrue(g.contains(androidx.compose.ui.geometry.Offset(500f, 500f)))
        // Just below the bottom edge (y = 540): snaps to it, projected points keep y constant.
        val edge = g.snapEdge(androidx.compose.ui.geometry.Offset(450f, 555f), 40f)!!
        val p1 = edge.project(androidx.compose.ui.geometry.Offset(420f, 562f), 2f)
        val p2 = edge.project(androidx.compose.ui.geometry.Offset(600f, 549f), 2f)
        assertEquals(p1.y, p2.y, 0.01f)
        assertEquals(542f, p1.y, 0.01f)
        // Far away: no snapping.
        assertEquals(null, g.snapEdge(androidx.compose.ui.geometry.Offset(450f, 700f), 40f))
    }
}
