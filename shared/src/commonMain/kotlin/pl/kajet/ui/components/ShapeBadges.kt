package pl.kajet.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon

/** A [Shape] that is a point along a morph between two Material shapes. */
class MorphShape(private val morph: Morph, private val progress: Float, private val rotation: Float = 0f) : Shape {
    private val path = Path()
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        path.rewind()
        morph.toPath(progress, path)
        val m = Matrix()
        m.scale(size.width, size.height)
        if (rotation != 0f) {
            m.translate(0.5f, 0.5f)
            m.rotateZ(rotation)
            m.translate(-0.5f, -0.5f)
        }
        path.transform(m)
        return Outline.Generic(path)
    }
}

/**
 * Emoji inside a Material Shape. When [active] (pressed / selected) it morphs smoothly into a
 * second shape – the signature motion of M3 Expressive.
 */
@Composable
fun MorphingBadge(
    shape: RoundedPolygon,
    color: Color,
    emoji: String,
    size: Dp,
    active: Boolean,
    modifier: Modifier = Modifier,
    activeShape: RoundedPolygon = MaterialShapes.Circle,
    spin: Boolean = false,
) {
    val morph = remember(shape, activeShape) { Morph(shape, activeShape) }
    val progress by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
    )
    val rotation = if (spin) {
        val transition = rememberInfiniteTransition()
        val r by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing), RepeatMode.Restart),
        )
        r
    } else 0f
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(size)
                .rotate(rotation)
                .clip(MorphShape(morph, progress))
                .background(color)
        )
        Text(emoji, style = TextStyle(fontSize = (size.value * 0.42f).sp))
    }
}

/** Static shape helper. */
@Composable
fun ShapeBox(shape: RoundedPolygon, color: Color, size: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit = {}) {
    val s = shape.toShape()
    Box(modifier.size(size).clip(s).background(color), contentAlignment = Alignment.Center) { content() }
}

val SubjectEmojis = listOf(
    "📐", "📖", "🇬🇧", "🧬", "⚗️", "🌍", "🏛️", "⚛️", "💻", "🎨", "🎵", "⚽",
    "🇩🇪", "🇪🇸", "🇫🇷", "🧮", "✝️", "🧠", "💼", "📝", "🔬", "🗺️", "🎭", "📚",
)

data class SubjectPreset(val name: String, val emoji: String, val color: Int, val shape: Int)

val SubjectPresets = listOf(
    SubjectPreset("Matematyka", "📐", 1, 0),
    SubjectPreset("Język polski", "📖", 7, 1),
    SubjectPreset("Język angielski", "🇬🇧", 8, 2),
    SubjectPreset("Biologia", "🧬", 3, 3),
    SubjectPreset("Chemia", "⚗️", 2, 4),
    SubjectPreset("Fizyka", "⚛️", 0, 5),
    SubjectPreset("Historia", "🏛️", 6, 9),
    SubjectPreset("Geografia", "🌍", 4, 8),
    SubjectPreset("Informatyka", "💻", 9, 6),
)
