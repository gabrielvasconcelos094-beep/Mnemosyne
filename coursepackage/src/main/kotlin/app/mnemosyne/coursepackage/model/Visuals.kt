package app.mnemosyne.coursepackage.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator

/**
 * Declarative visuals, polymorphic on `kind`. The app renders them with native Compose
 * components; nothing in a visual is executed. Semantic kinds (flow, timeline…) are
 * preferred over [CanvasVisual] because the app controls their layout and typography.
 */
@Serializable
@JsonClassDiscriminator("kind")
sealed interface Visual

@Serializable
data class FlowStep(
    val label: String,
    val detail: String? = null,
    val tone: Tone? = null,
    /** Name from [IconLibrary] (format 1.1). */
    val icon: String? = null,
)

@Serializable
@SerialName("flow")
data class FlowVisual(val steps: List<FlowStep>) : Visual

@Serializable
data class TimelineEvent(
    val date: String,
    val label: String,
    val detail: String? = null,
    val tone: Tone? = null,
    val icon: String? = null,
)

@Serializable
@SerialName("timeline")
data class TimelineVisual(val events: List<TimelineEvent>) : Visual

@Serializable
data class ComparisonColumn(val title: String, val tone: Tone? = null, val icon: String? = null)

@Serializable
data class ComparisonRow(val label: String, val values: List<String>)

@Serializable
@SerialName("comparison")
data class ComparisonVisual(
    val columns: List<ComparisonColumn>,
    val rows: List<ComparisonRow>,
) : Visual

@Serializable
data class HierarchyNode(
    val label: String,
    val detail: String? = null,
    val tone: Tone? = null,
    val children: List<HierarchyNode> = emptyList(),
    val icon: String? = null,
)

@Serializable
@SerialName("hierarchy")
data class HierarchyVisual(val root: HierarchyNode) : Visual

@Serializable
data class CycleStep(val label: String, val detail: String? = null, val icon: String? = null)

@Serializable
@SerialName("cycle")
data class CycleVisual(val steps: List<CycleStep>, val center: String? = null) : Visual

@Serializable
data class Bar(val label: String, val value: Double, val tone: Tone? = null)

@Serializable
@SerialName("bar_chart")
data class BarChartVisual(
    val bars: List<Bar>,
    val unit: String? = null,
    /** Upper bound of the scale. Defaults to the largest value. */
    val max: Double? = null,
) : Visual

@Serializable
data class ChartPoint(val x: Double, val y: Double)

@Serializable
data class ChartSeries(val label: String, val points: List<ChartPoint>, val tone: Tone? = null)

@Serializable
@SerialName("line_chart")
data class LineChartVisual(
    val series: List<ChartSeries>,
    val xLabel: String? = null,
    val yLabel: String? = null,
    val yMin: Double? = null,
    val yMax: Double? = null,
) : Visual

@Serializable
data class SpectrumMarker(val label: String, val position: Double, val detail: String? = null, val tone: Tone? = null)

@Serializable
@SerialName("spectrum")
data class SpectrumVisual(
    val from: String,
    val to: String,
    val markers: List<SpectrumMarker>,
) : Visual

@Serializable
data class IconItem(
    /** Name from [IconLibrary]. */
    val icon: String,
    val label: String? = null,
    val detail: String? = null,
    val tone: Tone? = null,
)

@Serializable
enum class IconConnector {
    @SerialName("none") NONE,
    @SerialName("plus") PLUS,
    @SerialName("arrow") ARROW,
    @SerialName("equals") EQUALS,
    @SerialName("versus") VERSUS,
}

/**
 * Pictograms with short labels (format 1.1): a single emblem for a key idea, a small set
 * of related things, or a compact relation such as "A + B → C" when [connector] is set.
 */
@Serializable
@SerialName("icons")
data class IconsVisual(
    val items: List<IconItem>,
    val connector: IconConnector = IconConnector.NONE,
) : Visual

/**
 * Low-level vector illustration on a fixed coordinate system (`width` × `height`), scaled
 * to fit the screen. For diagrams, prefer the semantic kinds.
 */
@Serializable
@SerialName("canvas")
data class CanvasVisual(
    val width: Double,
    val height: Double,
    val elements: List<CanvasElement>,
) : Visual

@Serializable
@JsonClassDiscriminator("shape")
sealed interface CanvasElement

@Serializable
enum class ArrowHead {
    @SerialName("none") NONE,
    @SerialName("end") END,
    @SerialName("start") START,
    @SerialName("both") BOTH,
}

@Serializable
enum class TextSize {
    @SerialName("small") SMALL,
    @SerialName("medium") MEDIUM,
    @SerialName("large") LARGE,
}

@Serializable
enum class TextAlign {
    @SerialName("start") START,
    @SerialName("center") CENTER,
    @SerialName("end") END,
}

@Serializable
@SerialName("rect")
data class RectElement(
    val x: Double, val y: Double, val width: Double, val height: Double,
    val radius: Double = 0.0,
    val tone: Tone? = null,
    val filled: Boolean = true,
) : CanvasElement

@Serializable
@SerialName("circle")
data class CircleElement(
    val cx: Double, val cy: Double, val r: Double,
    val tone: Tone? = null,
    val filled: Boolean = true,
) : CanvasElement

@Serializable
@SerialName("line")
data class LineElement(
    val x1: Double, val y1: Double, val x2: Double, val y2: Double,
    val tone: Tone? = null,
    val arrow: ArrowHead = ArrowHead.NONE,
    val dashed: Boolean = false,
) : CanvasElement

/** SVG path data (`d` attribute syntax only). Parsed by the app, never by an SVG engine. */
@Serializable
@SerialName("path")
data class PathElement(
    val d: String,
    val tone: Tone? = null,
    val filled: Boolean = false,
) : CanvasElement

@Serializable
@SerialName("text")
data class TextElement(
    val x: Double, val y: Double,
    val text: String,
    val size: TextSize = TextSize.MEDIUM,
    val align: TextAlign = TextAlign.START,
    val bold: Boolean = false,
    val tone: Tone? = null,
) : CanvasElement

/** A built-in pictogram (format 1.1); ([x], [y]) is its top-left corner. */
@Serializable
@SerialName("icon")
data class IconElement(
    val name: String,
    val x: Double, val y: Double,
    val size: Double = 48.0,
    val tone: Tone? = null,
) : CanvasElement
