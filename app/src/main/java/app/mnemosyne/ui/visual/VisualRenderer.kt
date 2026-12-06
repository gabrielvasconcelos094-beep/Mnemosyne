package app.mnemosyne.ui.visual

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign as ComposeTextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mnemosyne.coursepackage.model.*
import app.mnemosyne.ui.components.MarkupText
import app.mnemosyne.ui.theme.LocalTones
import app.mnemosyne.ui.theme.ToneColors
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders a validated [VisualBlock] with native Compose components. Every kind is a
 * closed, whitelisted component: package data only fills parameters, never code.
 *
 * Accessibility: text-based kinds keep their text readable by TalkBack (prefixed by the
 * alt text); drawn kinds expose the alt text plus a textual summary of their data.
 */
@Composable
fun VisualView(block: VisualBlock, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        when (val v = block.visual) {
            is FlowVisual -> Described(block.alt) { FlowView(v) }
            is TimelineVisual -> Described(block.alt) { TimelineView(v) }
            is ComparisonVisual -> Described(block.alt) { ComparisonView(v) }
            is HierarchyVisual -> Described(block.alt) { HierarchyView(v) }
            is BarChartVisual -> Described(block.alt) { BarChartView(v) }
            is CycleVisual -> CycleView(v, block.alt)
            is LineChartVisual -> LineChartView(v, block.alt)
            is SpectrumVisual -> SpectrumView(v, block.alt)
            is IconsVisual -> Described(block.alt) { IconsView(v) }
            is CanvasVisual -> CanvasView(v, block.alt)
        }
        block.caption?.let {
            Spacer(Modifier.height(10.dp))
            MarkupText(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Described(alt: String, content: @Composable () -> Unit) {
    Box(Modifier.semantics { contentDescription = alt }) { content() }
}

private val labelStyle @Composable get() = MaterialTheme.typography.labelLarge
private val detailStyle @Composable get() = MaterialTheme.typography.bodySmall

// ---------------- Flow ----------------

@Composable
private fun FlowView(v: FlowVisual) {
    val tones = LocalTones.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        v.steps.forEachIndexed { i, step ->
            val c = step.tone?.let { tones[it] } ?: tones[Tone.ACCENT]
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(c.soft)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                if (Pictograms.exists(step.icon)) {
                    Box(Modifier.size(32.dp).clip(CircleShape).background(c.strong), contentAlignment = Alignment.Center) {
                        Pictogram(step.icon, MaterialTheme.colorScheme.surface, 20.dp)
                    }
                } else {
                    Box(
                        Modifier.size(24.dp).clip(CircleShape).background(c.strong),
                        contentAlignment = Alignment.Center,
                    ) { Text("${i + 1}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.surface) }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    MarkupText(step.label, style = labelStyle, color = c.strong)
                    step.detail?.let { Spacer(Modifier.height(2.dp)); MarkupText(it, style = detailStyle) }
                }
            }
            if (i < v.steps.lastIndex) Arrow(color = c.strong, modifier = Modifier.height(22.dp).width(16.dp))
        }
    }
}

@Composable
private fun Arrow(color: Color, modifier: Modifier) {
    Canvas(modifier.clearAndSetSemantics { }) {
        val x = size.width / 2
        drawLine(color, Offset(x, 2f), Offset(x, size.height - 4f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        arrowHead(Offset(x, 0f), Offset(x, size.height - 2f), color, 6.dp.toPx())
    }
}

private fun DrawScope.arrowHead(from: Offset, to: Offset, color: Color, length: Float) {
    val angle = atan2(to.y - from.y, to.x - from.x)
    val spread = 0.5f
    val p = Path().apply {
        moveTo(to.x, to.y)
        lineTo(to.x - length * cos(angle - spread), to.y - length * sin(angle - spread))
        lineTo(to.x - length * cos(angle + spread), to.y - length * sin(angle + spread))
        close()
    }
    drawPath(p, color)
}

// ---------------- Timeline ----------------

@Composable
private fun TimelineView(v: TimelineVisual) {
    val tones = LocalTones.current
    val rail = MaterialTheme.colorScheme.outlineVariant
    Column(Modifier.fillMaxWidth()) {
        v.events.forEachIndexed { i, e ->
            val c = e.tone?.let { tones[it] } ?: tones[Tone.ACCENT]
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                Text(
                    e.date,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = c.strong,
                    textAlign = ComposeTextAlign.End,
                    modifier = Modifier.width(68.dp).padding(top = 1.dp),
                )
                Canvas(Modifier.width(28.dp).fillMaxHeight().clearAndSetSemantics { }) {
                    val x = size.width / 2
                    val dotY = 10.dp.toPx()
                    if (i > 0) drawLine(rail, Offset(x, 0f), Offset(x, dotY), strokeWidth = 2.dp.toPx())
                    if (i < v.events.lastIndex) drawLine(rail, Offset(x, dotY), Offset(x, size.height), strokeWidth = 2.dp.toPx())
                    drawCircle(c.soft, radius = 7.dp.toPx(), center = Offset(x, dotY))
                    drawCircle(c.strong, radius = 4.dp.toPx(), center = Offset(x, dotY))
                }
                Column(Modifier.weight(1f).padding(bottom = 18.dp)) {
                    if (Pictograms.exists(e.icon)) {
                        Pictogram(e.icon, c.strong, 22.dp)
                        Spacer(Modifier.height(2.dp))
                    }
                    MarkupText(e.label, style = MaterialTheme.typography.titleSmall)
                    e.detail?.let { Spacer(Modifier.height(2.dp)); MarkupText(it, style = detailStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

// ---------------- Comparison ----------------

@Composable
private fun ComparisonView(v: ComparisonVisual) {
    val tones = LocalTones.current
    val colors = v.columns.mapIndexed { i, col -> col.tone?.let { tones[it] } ?: tones.auto(i) }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            v.columns.forEachIndexed { i, col ->
                Box(
                    Modifier.weight(1f).clip(MaterialTheme.shapes.small).background(colors[i].soft).padding(horizontal = 10.dp, vertical = 10.dp),
                ) {
                    Column {
                        if (Pictograms.exists(col.icon)) {
                            Pictogram(col.icon, colors[i].strong, 26.dp)
                            Spacer(Modifier.height(4.dp))
                        }
                        MarkupText(col.title, style = labelStyle.copy(fontWeight = FontWeight.SemiBold), color = colors[i].strong)
                    }
                }
            }
        }
        v.rows.forEachIndexed { r, row ->
            Spacer(Modifier.height(12.dp))
            Text(row.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.values.forEachIndexed { i, value ->
                    Box(Modifier.weight(1f).padding(horizontal = 2.dp)) {
                        MarkupText(value, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 21.sp))
                    }
                }
            }
            if (r < v.rows.lastIndex) {
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

// ---------------- Hierarchy ----------------

@Composable
private fun HierarchyView(v: HierarchyVisual) {
    Column(Modifier.fillMaxWidth()) { HierarchyNodeView(v.root, depth = 0) }
}

@Composable
private fun HierarchyNodeView(node: HierarchyNode, depth: Int) {
    val tones = LocalTones.current
    val c = node.tone?.let { tones[it] } ?: if (depth == 0) tones[Tone.ACCENT] else tones.auto(depth)
    val rail = MaterialTheme.colorScheme.outlineVariant
    Column {
        Column(
            Modifier
                .clip(MaterialTheme.shapes.small)
                .background(if (depth == 0) c.strong else c.soft)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (Pictograms.exists(node.icon)) {
                    Pictogram(node.icon, if (depth == 0) MaterialTheme.colorScheme.surface else c.strong, 20.dp)
                    Spacer(Modifier.width(8.dp))
                }
                MarkupText(
                    node.label,
                    style = labelStyle.copy(fontWeight = FontWeight.SemiBold),
                    color = if (depth == 0) MaterialTheme.colorScheme.surface else c.strong,
                )
            }
            node.detail?.let {
                MarkupText(it, style = detailStyle, color = if (depth == 0) MaterialTheme.colorScheme.surface.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurface)
            }
        }
        node.children.forEachIndexed { i, child ->
            val last = i == node.children.lastIndex
            Row(Modifier.height(IntrinsicSize.Min)) {
                Canvas(Modifier.width(22.dp).fillMaxHeight().clearAndSetSemantics { }) {
                    val x = 10.dp.toPx()
                    val y = 22.dp.toPx()
                    drawLine(rail, Offset(x, 0f), Offset(x, if (last) y else size.height), strokeWidth = 1.5.dp.toPx())
                    drawLine(rail, Offset(x, y), Offset(size.width, y), strokeWidth = 1.5.dp.toPx())
                }
                Column(Modifier.padding(top = 6.dp)) { HierarchyNodeView(child, depth + 1) }
            }
        }
    }
}

// ---------------- Bar chart ----------------

@Composable
private fun BarChartView(v: BarChartVisual) {
    val tones = LocalTones.current
    val max = v.max ?: v.bars.maxOf { it.value }.takeIf { it > 0 } ?: 1.0
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        v.bars.forEachIndexed { i, bar ->
            val c = bar.tone?.let { tones[it] } ?: tones[Tone.ACCENT] // one quantity, one colour; a tone highlights a bar
            Column {
                MarkupText(bar.label, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BoxWithConstraints(Modifier.weight(1f).height(14.dp)) {
                        Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(c.soft))
                        Box(Modifier.width(maxWidth * (bar.value / max).toFloat().coerceIn(0f, 1f)).height(14.dp).clip(RoundedCornerShape(7.dp)).background(c.strong))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(formatNumber(bar.value) + (v.unit?.let { if (it == "%") it else " $it" } ?: ""), style = MaterialTheme.typography.labelLarge, color = c.strong, modifier = Modifier.widthIn(min = 44.dp))
                }
            }
        }
    }
}

internal fun formatNumber(value: Double): String =
    if (value == Math.rint(value) && kotlin.math.abs(value) < 1e9) value.toLong().toString()
    else "%.2f".format(value).trimEnd('0').trimEnd('.', ',')

// ---------------- Cycle ----------------

@Composable
private fun CycleView(v: CycleVisual, alt: String) {
    val tones = LocalTones.current
    val measurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, textAlign = ComposeTextAlign.Center)
    val centerStyle = MaterialTheme.typography.titleSmall.copy(textAlign = ComposeTextAlign.Center)
    val ink = MaterialTheme.colorScheme.onSurface
    val summary = remember(v) { v.steps.mapIndexed { i, s -> "${i + 1}. ${s.label}" }.joinToString("; ") }
    Column(Modifier.fillMaxWidth()) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .aspectRatio(1f)
                .align(Alignment.CenterHorizontally)
                .clearAndSetSemantics { contentDescription = "$alt. Ciclo: $summary, e de volta ao início." },
        ) {
            val n = v.steps.size
            val center = Offset(size.width / 2, size.height / 2)
            val radius = size.minDimension * 0.34f
            val boxW = size.minDimension * 0.30f
            val accent = tones[Tone.ACCENT]
            // Arcs between consecutive steps.
            val gap = (PI / n * 0.55).toFloat()
            for (i in 0 until n) {
                val a0 = (-PI / 2 + 2 * PI * i / n).toFloat() + gap
                val a1 = (-PI / 2 + 2 * PI * (i + 1) / n).toFloat() - gap
                val steps = 24
                val path = Path()
                for (k in 0..steps) {
                    val a = a0 + (a1 - a0) * k / steps
                    val p = Offset(center.x + radius * cos(a), center.y + radius * sin(a))
                    if (k == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                }
                drawPath(path, accent.strong.copy(alpha = 0.55f), style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                val end = Offset(center.x + radius * cos(a1), center.y + radius * sin(a1))
                val before = Offset(center.x + radius * cos(a1 - 0.05f), center.y + radius * sin(a1 - 0.05f))
                arrowHead(before, end, accent.strong.copy(alpha = 0.8f), 7.dp.toPx())
            }
            v.center?.let {
                val layout = measurer.measure(it, centerStyle.copy(color = ink), constraints = Constraints(maxWidth = (radius * 1.1f).toInt()))
                drawText(layout, topLeft = Offset(center.x - layout.size.width / 2f, center.y - layout.size.height / 2f))
            }
            for (i in 0 until n) {
                val a = (-PI / 2 + 2 * PI * i / n).toFloat()
                val p = Offset(center.x + radius * cos(a), center.y + radius * sin(a))
                val c = tones.auto(i)
                val layout = measurer.measure(v.steps[i].label, textStyle.copy(color = c.strong), constraints = Constraints(maxWidth = boxW.toInt()), maxLines = 3)
                val pad = 8.dp.toPx()
                val iconPx = if (Pictograms.exists(v.steps[i].icon)) 22.dp.toPx() else 0f
                val iconGap = if (iconPx > 0) 3.dp.toPx() else 0f
                val w = max(layout.size.width.toFloat(), iconPx) + pad * 2
                val h = layout.size.height + iconPx + iconGap + pad * 1.4f
                val topLeft = Offset(p.x - w / 2, p.y - h / 2)
                drawRoundRect(c.soft, topLeft, Size(w, h), CornerRadius(10.dp.toPx()))
                val contentTop = p.y - (layout.size.height + iconPx + iconGap) / 2f
                if (iconPx > 0) drawPictogram(v.steps[i].icon, Offset(p.x - iconPx / 2, contentTop), iconPx, c.strong)
                drawText(layout, topLeft = Offset(p.x - layout.size.width / 2f, contentTop + iconPx + iconGap))
            }
        }
        val details = v.steps.withIndex().filter { it.value.detail != null }
        if (details.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            details.forEach { (i, s) ->
                Row(Modifier.padding(vertical = 3.dp)) {
                    Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = tones.auto(i).strong, modifier = Modifier.width(22.dp))
                    MarkupText("**${s.label}** — ${s.detail}", style = detailStyle, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

// ---------------- Icons ----------------

@Composable
private fun IconsView(v: IconsVisual) {
    val tones = LocalTones.current
    val n = v.items.size
    @Composable
    fun Item(i: Int, item: IconItem, circle: androidx.compose.ui.unit.Dp, modifier: Modifier) {
        val c = item.tone?.let { tones[it] } ?: tones.auto(i)
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(circle).clip(CircleShape).background(c.soft), contentAlignment = Alignment.Center) {
                if (Pictograms.exists(item.icon)) Pictogram(item.icon, c.strong, circle * 0.56f)
                else Text("?", style = MaterialTheme.typography.titleLarge, color = c.strong)
            }
            item.label?.let {
                Spacer(Modifier.height(8.dp))
                MarkupText(
                    it,
                    style = (if (n == 1) MaterialTheme.typography.titleMedium else labelStyle).copy(fontWeight = FontWeight.SemiBold, textAlign = ComposeTextAlign.Center),
                    color = c.strong,
                )
            }
            item.detail?.let {
                Spacer(Modifier.height(2.dp))
                MarkupText(it, style = detailStyle.copy(textAlign = ComposeTextAlign.Center), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (v.connector != IconConnector.NONE) {
        val symbol = when (v.connector) {
            IconConnector.PLUS -> "+"
            IconConnector.ARROW -> "→"
            IconConnector.EQUALS -> "="
            IconConnector.VERSUS -> "vs"
            IconConnector.NONE -> ""
        }
        val circle = when (n) { 2 -> 72.dp; 3 -> 60.dp; else -> 48.dp }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            v.items.forEachIndexed { i, item ->
                Item(i, item, circle, Modifier.weight(1f))
                if (i < v.items.lastIndex) {
                    Box(Modifier.height(circle).padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
                        Text(symbol, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clearAndSetSemantics { })
                    }
                }
            }
        }
        return
    }

    if (n == 1) {
        Item(0, v.items[0], 104.dp, Modifier.fillMaxWidth().padding(vertical = 8.dp))
        return
    }
    val columns = when (n) { 2, 3 -> n; 4 -> 2; 5, 6 -> 3; else -> 4 }
    val circle = when (columns) { 2 -> 72.dp; 3 -> 60.dp; else -> 50.dp }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        v.items.withIndex().chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                row.forEach { (i, item) -> Item(i, item, circle, Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

// ---------------- Line chart ----------------

@Composable
private fun LineChartView(v: LineChartVisual, alt: String) {
    val tones = LocalTones.current
    val measurer = rememberTextMeasurer()
    val axisColor = MaterialTheme.colorScheme.outline
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val tickStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 0.sp)
    val all = v.series.flatMap { it.points }
    val xMin = all.minOf { it.x }
    val xMax = all.maxOf { it.x }.let { if (it == xMin) xMin + 1 else it }
    val yLo = v.yMin ?: min(0.0, all.minOf { it.y })
    val yHi = (v.yMax ?: all.maxOf { it.y }).let { if (it <= yLo) yLo + 1 else it }
    val summary = remember(v) {
        v.series.joinToString("; ") { s ->
            "${s.label}: de ${formatNumber(s.points.first().y)} em x=${formatNumber(s.points.first().x)} a ${formatNumber(s.points.last().y)} em x=${formatNumber(s.points.last().x)}"
        }
    }
    Column(Modifier.fillMaxWidth()) {
        v.yLabel?.let { Text(it, style = tickStyle) ; Spacer(Modifier.height(4.dp)) }
        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1.5f)
                .clearAndSetSemantics { contentDescription = "$alt. $summary" },
        ) {
            val left = 34.dp.toPx()
            val bottom = 20.dp.toPx()
            val top = 6.dp.toPx()
            val right = 8.dp.toPx()
            val w = size.width - left - right
            val h = size.height - top - bottom
            fun px(x: Double) = left + ((x - xMin) / (xMax - xMin)).toFloat() * w
            fun py(y: Double) = top + h - ((y.coerceIn(yLo, yHi) - yLo) / (yHi - yLo)).toFloat() * h

            for (k in 0..4) {
                val yv = yLo + (yHi - yLo) * k / 4
                val y = py(yv)
                drawLine(gridColor, Offset(left, y), Offset(left + w, y), strokeWidth = 1f, pathEffect = if (k == 0) null else PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                val t = measurer.measure(formatNumber(yv), tickStyle)
                drawText(t, topLeft = Offset(left - t.size.width - 6.dp.toPx(), y - t.size.height / 2f))
            }
            drawLine(axisColor, Offset(left, top), Offset(left, top + h), strokeWidth = 1.2f)
            listOf(xMin, (xMin + xMax) / 2, xMax).forEach { xv ->
                val t = measurer.measure(formatNumber(xv), tickStyle)
                val x = px(xv)
                drawText(t, topLeft = Offset((x - t.size.width / 2f).coerceIn(left - 6f, size.width - t.size.width.toFloat()), top + h + 4.dp.toPx()))
            }
            v.series.forEachIndexed { i, s ->
                val c = (s.tone?.let { tones[it] } ?: tones.auto(i)).strong
                val path = Path()
                s.points.forEachIndexed { k, p -> if (k == 0) path.moveTo(px(p.x), py(p.y)) else path.lineTo(px(p.x), py(p.y)) }
                drawPath(path, c, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                if (s.points.size <= 24) s.points.forEach { p -> drawCircle(c, 3.dp.toPx(), Offset(px(p.x), py(p.y))) }
            }
        }
        v.xLabel?.let { Text(it, style = tickStyle, modifier = Modifier.align(Alignment.End)) }
        if (v.series.size > 1 || v.series.first().label.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                v.series.forEachIndexed { i, s ->
                    val c = (s.tone?.let { tones[it] } ?: tones.auto(i)).strong
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(width = 14.dp, height = 3.dp).background(c))
                        Spacer(Modifier.width(6.dp))
                        Text(s.label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

// ---------------- Spectrum ----------------

@Composable
private fun SpectrumView(v: SpectrumVisual, alt: String) {
    val tones = LocalTones.current
    val start = tones[Tone.SKY].strong
    val end = tones[Tone.CLAY].strong
    val summary = remember(v) {
        v.markers.sortedBy { it.position }.joinToString("; ") { "${it.label} (${(it.position * 100).toInt()}% do caminho)" }
    }
    Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$alt. De ${v.from} a ${v.to}: $summary" }) {
        Row(Modifier.fillMaxWidth()) {
            Text(v.from, style = MaterialTheme.typography.labelMedium, color = start, modifier = Modifier.weight(1f))
            Text(v.to, style = MaterialTheme.typography.labelMedium, color = end, textAlign = ComposeTextAlign.End, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Canvas(Modifier.fillMaxWidth().height(18.dp)) {
            val y = size.height / 2
            drawLine(Brush.horizontalGradient(listOf(start, end)), Offset(6f, y), Offset(size.width - 6f, y), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
            v.markers.forEachIndexed { i, m ->
                val x = 6f + (size.width - 12f) * m.position.toFloat()
                val c = (m.tone?.let { tones[it] } ?: tones.auto(i)).strong
                drawCircle(Color.White, 8.dp.toPx(), Offset(x, y))
                drawCircle(c, 6.dp.toPx(), Offset(x, y))
            }
        }
        Spacer(Modifier.height(6.dp))
        StaggeredLabels(v.markers.map { it.position.toFloat() }) {
            v.markers.forEachIndexed { i, m ->
                val c = (m.tone?.let { tones[it] } ?: tones.auto(i)).strong
                Column(Modifier.widthIn(max = 130.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(m.label, style = MaterialTheme.typography.labelMedium, color = c, textAlign = ComposeTextAlign.Center)
                    m.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 14.sp), textAlign = ComposeTextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

/** Places each child centred at its fractional x position, stacking rows to avoid overlaps. */
@Composable
private fun StaggeredLabels(positions: List<Float>, content: @Composable () -> Unit) {
    Layout(content = content, modifier = Modifier.fillMaxWidth()) { measurables, constraints ->
        val width = constraints.maxWidth
        val placeables = measurables.map { it.measure(Constraints(maxWidth = width)) }
        val rows = mutableListOf<MutableList<IntRange>>()
        val placement = placeables.mapIndexed { i, p ->
            val cx = (positions[i] * width).toInt()
            val x = (cx - p.width / 2).coerceIn(0, max(0, width - p.width))
            val span = (x - 8)..(x + p.width + 8)
            var row = rows.indexOfFirst { r -> r.none { it.first <= span.last && span.first <= it.last } }
            if (row < 0) { rows += mutableListOf<IntRange>(); row = rows.lastIndex }
            rows[row] += span
            Triple(x, row, p)
        }
        val rowHeights = rows.indices.map { r -> placement.filter { it.second == r }.maxOf { it.third.height } + 6 }
        val height = rowHeights.sum()
        layout(width, height) {
            placement.forEach { (x, row, p) -> p.place(x, rowHeights.take(row).sum()) }
        }
    }
}

// ---------------- Canvas ----------------

@Composable
private fun CanvasView(v: CanvasVisual, alt: String) {
    val tones = LocalTones.current
    val measurer = rememberTextMeasurer()
    val ink = MaterialTheme.colorScheme.onSurface
    val baseStyle = MaterialTheme.typography.labelLarge
    val paths = remember(v) {
        v.elements.filterIsInstance<PathElement>().associateWith { runCatching { PathParser().parsePathString(it.d).toPath() }.getOrNull() }
    }
    Canvas(
        Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp)
            .aspectRatio((v.width / v.height).toFloat().coerceIn(0.4f, 4f))
            .clearAndSetSemantics { contentDescription = alt },
    ) {
        val scale = min(size.width / v.width.toFloat(), size.height / v.height.toFloat())
        fun tone(t: Tone?): ToneColors = tones[t]
        val stroke = 2.dp.toPx()
        v.elements.forEach { e ->
            when (e) {
                is RectElement -> {
                    val tl = Offset(e.x.toFloat() * scale, e.y.toFloat() * scale)
                    val sz = Size(e.width.toFloat() * scale, e.height.toFloat() * scale)
                    val r = CornerRadius(e.radius.toFloat() * scale)
                    if (e.filled) drawRoundRect(tone(e.tone).soft, tl, sz, r)
                    drawRoundRect(tone(e.tone).strong, tl, sz, r, style = Stroke(width = if (e.filled) stroke * 0.6f else stroke))
                }
                is CircleElement -> {
                    val c = Offset(e.cx.toFloat() * scale, e.cy.toFloat() * scale)
                    if (e.filled) drawCircle(tone(e.tone).soft, e.r.toFloat() * scale, c)
                    drawCircle(tone(e.tone).strong, e.r.toFloat() * scale, c, style = Stroke(width = if (e.filled) stroke * 0.6f else stroke))
                }
                is LineElement -> {
                    val a = Offset(e.x1.toFloat() * scale, e.y1.toFloat() * scale)
                    val b = Offset(e.x2.toFloat() * scale, e.y2.toFloat() * scale)
                    val color = tone(e.tone).strong
                    drawLine(color, a, b, strokeWidth = stroke, cap = StrokeCap.Round, pathEffect = if (e.dashed) PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null)
                    val head = 8.dp.toPx()
                    if (e.arrow == ArrowHead.END || e.arrow == ArrowHead.BOTH) arrowHead(a, b, color, head)
                    if (e.arrow == ArrowHead.START || e.arrow == ArrowHead.BOTH) arrowHead(b, a, color, head)
                }
                is PathElement -> paths[e]?.let { p ->
                    val scaled = Path().apply { addPath(p) }
                    scaled.transform(androidx.compose.ui.graphics.Matrix().apply { scale(scale, scale) })
                    if (e.filled) drawPath(scaled, tone(e.tone).soft)
                    drawPath(scaled, tone(e.tone).strong, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                is IconElement -> drawPictogram(
                    e.name,
                    Offset(e.x.toFloat() * scale, e.y.toFloat() * scale),
                    e.size.toFloat() * scale,
                    tone(e.tone).strong,
                )
                is TextElement -> {
                    val base = when (e.size) { TextSize.SMALL -> 11f; TextSize.MEDIUM -> 14f; TextSize.LARGE -> 19f }
                    val style: TextStyle = baseStyle.copy(
                        fontSize = (base * scale).coerceAtLeast(9.dp.toPx()).toSp(),
                        fontWeight = if (e.bold) FontWeight.SemiBold else FontWeight.Normal,
                        color = e.tone?.let { tone(it).strong } ?: ink,
                        letterSpacing = 0.sp,
                    )
                    val layout = measurer.measure(e.text, style)
                    val x = e.x.toFloat() * scale - when (e.align) {
                        TextAlign.START -> 0f
                        TextAlign.CENTER -> layout.size.width / 2f
                        TextAlign.END -> layout.size.width.toFloat()
                    }
                    // y is the text baseline, as in SVG.
                    drawText(layout, topLeft = Offset(x, e.y.toFloat() * scale - layout.firstBaseline))
                }
            }
        }
    }
}
