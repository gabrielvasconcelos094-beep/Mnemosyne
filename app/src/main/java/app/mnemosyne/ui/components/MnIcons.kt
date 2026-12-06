package app.mnemosyne.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Small set of line icons drawn for Mnemosyne (24×24 grid, 1.8 stroke). */
object MnIcons {
    private fun icon(name: String, vararg paths: String, filled: Boolean = false): ImageVector {
        val b = ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        for (d in paths) {
            b.addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                fill = if (filled) SolidColor(Color.Black) else null,
                stroke = if (filled) null else SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return b.build()
    }

    val Today = icon("today", "M4 11.5 12 5l8 6.5", "M6.5 10v8.5h11V10", "M10 18.5v-4.5h4v4.5")
    val Library = icon("library", "M5 4.5h3v15H5z", "M10 4.5h3v15h-3z", "M15.2 5.3l2.9-.8 3.4 14.4-2.9.7z")
    val Review = icon("review", "M7 7.5h11a1.5 1.5 0 0 1 1.5 1.5v9A1.5 1.5 0 0 1 18 19.5H7A1.5 1.5 0 0 1 5.5 18V9A1.5 1.5 0 0 1 7 7.5z", "M8 4.5h10.5A1.5 1.5 0 0 1 20 6v.5")
    val Progress = icon("progress", "M4.5 19.5h15", "M7 16v-4", "M12 16V7", "M17 16v-6.5")
    val Bookmark = icon("bookmark", "M7 4.5h10v15l-5-3.6-5 3.6z")
    val BookmarkFilled = icon("bookmark_filled", "M7 4.5h10v15l-5-3.6-5 3.6z", filled = true)
    val Import = icon("import", "M12 4.5v10", "M8 10.5l4 4 4-4", "M5 15.5v3h14v-3")
    val Spark = icon("spark", "M12 4v4", "M12 16v4", "M4 12h4", "M16 12h4", "M6.7 6.7l2.2 2.2", "M15.1 15.1l2.2 2.2", "M6.7 17.3l2.2-2.2", "M15.1 8.9l2.2-2.2")
    val Up = icon("up", "M6.5 14.5 12 9l5.5 5.5")
    val Down = icon("down", "M6.5 9.5 12 15l5.5-5.5")
    val Lightbulb = icon("hint", "M9 17.5h6", "M10 20h4", "M12 3.5a5.5 5.5 0 0 0-3.3 9.9c.5.4.8 1 .8 1.6v.5h5v-.5c0-.6.3-1.2.8-1.6A5.5 5.5 0 0 0 12 3.5z")
    val Listen = icon("listen", "M4.5 9.5h3.2l4.3-3.8v12.6l-4.3-3.8H4.5z", "M15.3 9.2a4 4 0 0 1 0 5.6", "M17.8 6.7a7.5 7.5 0 0 1 0 10.6")
    val Stop = icon("stop", "M7.5 7.5h9v9h-9z", filled = true)
    val Flashcard = icon("flashcard", "M4.5 6.5h15v11h-15z", "M8.5 12h7")
    val StarLine = icon("star_line", "M12 3.8l2.5 5.2 5.7.8-4.1 4 1 5.6-5.1-2.7-5.1 2.7 1-5.6-4.1-4 5.7-.8z")
    val Sources = icon("sources", "M6 4.5h9.5L19 8v11.5H6z", "M15 4.5V8.5h4", "M9 12.5h7", "M9 15.5h5")
}
