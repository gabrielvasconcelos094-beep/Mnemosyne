package app.mnemosyne.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.mnemosyne.coursepackage.model.Tone
import app.mnemosyne.coursepackage.text.InlineMarkup
import app.mnemosyne.ui.theme.LocalTones
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Renders the package inline markup (`**bold**`, `*italic*`). */
fun markup(text: String): AnnotatedString = buildAnnotatedString {
    for (span in InlineMarkup.parse(text)) {
        val style = SpanStyle(
            fontWeight = if (span.bold) FontWeight(650) else null,
            fontStyle = if (span.italic) FontStyle.Italic else null,
        )
        withStyle(style) { append(span.text) }
    }
}

@Composable
fun MarkupText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text = remember(text) { markup(text) },
        modifier = modifier,
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Small-caps style kicker above titles ("CONCEITO", "PRÁTICA · TRANSFERÊNCIA"). */
@Composable
fun Kicker(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.secondary) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = modifier,
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall,
        modifier = modifier.semantics { heading() },
    )
}

/** Thin progress line with rounded ends. */
@Composable
fun ProgressLine(
    fraction: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    track: Color = MaterialTheme.colorScheme.outlineVariant,
    thickness: Dp = 4.dp,
    label: String? = null,
) {
    val f = fraction.coerceIn(0f, 1f)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(thickness)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(f, 0f..1f)
                if (label != null) contentDescription = label
            },
    ) {
        val y = size.height / 2
        val w = size.height
        drawLine(track, Offset(w / 2, y), Offset(size.width - w / 2, y), strokeWidth = w, cap = StrokeCap.Round)
        if (f > 0f) drawLine(color, Offset(w / 2, y), Offset(w / 2 + (size.width - w) * f, y), strokeWidth = w, cap = StrokeCap.Round)
    }
}

/**
 * Generated cover: tone field, concentric arcs (the Mnemosyne motif) and the initial.
 * Used when a package has no cover image, which is the common case.
 */
@Composable
fun CoverArt(title: String, tone: Tone?, modifier: Modifier = Modifier, large: Boolean = false, image: File? = null) {
    val tones = LocalTones.current
    val loader = app.mnemosyne.ui.LocalContainer.current.images
    val picture by produceState<Bitmap?>(null, image) { value = image?.let { loader.load(it, 720) } }
    val t = tone ?: TonePaletteAuto.forTitle(title)
    val colors = tones[t]
    Box(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(colors.soft)
            .then(if (picture != null) Modifier.testTag("cover-image") else Modifier)
            .clearAndSetSemantics { },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension
            val center = Offset(size.width * 0.78f, size.height * 0.80f)
            for (i in 1..4) {
                drawCircle(
                    color = colors.strong.copy(alpha = 0.10f + 0.05f * i),
                    radius = r * 0.16f * i,
                    center = center,
                    style = Stroke(width = r * 0.018f),
                )
            }
        }
        Text(
            text = title.trim().take(1).uppercase(),
            style = if (large) MaterialTheme.typography.displayLarge else MaterialTheme.typography.headlineLarge,
            color = colors.strong,
            modifier = Modifier.padding(if (large) 20.dp else 10.dp),
        )
        // A package cover image, when present and decodable, replaces the generated art.
        picture?.let {
            Image(bitmap = remember(it) { it.asImageBitmap() }, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        }
    }
}

object TonePaletteAuto {
    private val tones = listOf(Tone.ACCENT, Tone.CLAY, Tone.SAGE, Tone.OCHRE, Tone.SKY, Tone.PLUM)
    fun forTitle(title: String): Tone = tones[(title.hashCode() and 0x7fffffff) % tones.size]
}

@Composable
fun MetaRow(items: List<String>, modifier: Modifier = Modifier) {
    Text(
        text = items.filter { it.isNotBlank() }.joinToString("  ·  "),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier, actions: @Composable () -> Unit = {}) {
    Column(modifier.padding(horizontal = 28.dp, vertical = 40.dp)) {
        Box(Modifier.size(72.dp)) { CoverArt(title = "M", tone = Tone.ACCENT, modifier = Modifier.fillMaxSize()) }
        Spacer(Modifier.height(24.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(10.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        actions()
    }
}

@Composable
fun Bullet(text: String, modifier: Modifier = Modifier, marker: String = "•", style: TextStyle = MaterialTheme.typography.bodyMedium) {
    Row(modifier.fillMaxWidth()) {
        Text(marker, style = style, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.width(22.dp))
        MarkupText(text, style = style, modifier = Modifier.weight(1f))
    }
}

// ---------- Images ----------

/**
 * Loads course images from private storage, downsampled to the display width. Decoding
 * happens off the main thread; dimensions were already checked at import time.
 */
class ImageLoader(maxBytes: Int) {
    private val cache = object : LruCache<String, Bitmap>(maxBytes) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }

    suspend fun load(file: File, targetWidthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        val key = "${file.path}@$targetWidthPx"
        cache.get(key)?.let { return@withContext it }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0) return@withContext null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= targetWidthPx) sample *= 2
        val bitmap = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return@withContext null
        cache.put(key, bitmap)
        bitmap
    }
}

@Composable
fun AssetImage(
    file: File?,
    loader: ImageLoader,
    contentDescription: String,
    modifier: Modifier = Modifier,
    targetWidthPx: Int = 1440,
    contentScale: ContentScale = ContentScale.FillWidth,
) {
    val bitmap by produceState<Bitmap?>(null, file, targetWidthPx) {
        value = file?.let { loader.load(it, targetWidthPx) }
    }
    val b = bitmap
    if (b != null) {
        Image(
            bitmap = remember(b) { b.asImageBitmap() },
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
    } else {
        Box(
            modifier
                .fillMaxWidth()
                .height(160.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .semantics { this.contentDescription = contentDescription },
            contentAlignment = Alignment.Center,
        ) {}
    }
}
