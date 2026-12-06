package app.mnemosyne.ui.visual

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import app.mnemosyne.coursepackage.model.IconLibrary
import java.util.concurrent.ConcurrentHashMap

/**
 * Built-in pictograms referenced by name from packages. The drawings ship with the app
 * ([IconLibrary]); a package only chooses a name, so nothing it contains is drawn as-is.
 */
object Pictograms {
    private val cache = ConcurrentHashMap<String, Path>()

    /** Path in the symbol grid (x 0..960, y -960..0), or null for an unknown name. */
    fun path(name: String?): Path? {
        if (name == null) return null
        cache[name]?.let { return it }
        val d = IconLibrary.path(name) ?: return null
        val path = runCatching { PathParser().parsePathString(d).toPath() }.getOrNull() ?: return null
        cache[name] = path
        return path
    }

    fun exists(name: String?): Boolean = name != null && IconLibrary.path(name) != null
}

/** Draws the icon [name] in a square of side [sizePx] whose top-left corner is [topLeft]. */
fun DrawScope.drawPictogram(name: String?, topLeft: Offset, sizePx: Float, color: Color) {
    val source = Pictograms.path(name) ?: return
    val scale = sizePx / IconLibrary.VIEWBOX_SIZE
    val placed = Path().apply { addPath(source) }
    placed.transform(Matrix().apply {
        translate(topLeft.x, topLeft.y)
        scale(scale, scale)
        translate(0f, IconLibrary.VIEWBOX_SIZE)
    })
    drawPath(placed, color)
}

/** A decorative-to-TalkBack glyph: the surrounding label carries the meaning. */
@Composable
fun Pictogram(name: String?, color: Color, size: Dp, modifier: Modifier = Modifier) {
    if (!Pictograms.exists(name)) return
    Canvas(modifier.size(size).clearAndSetSemantics { }) {
        drawPictogram(name, Offset.Zero, this.size.minDimension, color)
    }
}
