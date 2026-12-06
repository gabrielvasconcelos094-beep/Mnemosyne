package app.mnemosyne.ui.reader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mnemosyne.coursepackage.model.*
import app.mnemosyne.ui.Labels
import app.mnemosyne.ui.LocalContainer
import app.mnemosyne.ui.components.AssetImage
import app.mnemosyne.ui.components.Bullet
import app.mnemosyne.ui.components.Kicker
import app.mnemosyne.ui.components.MarkupText
import app.mnemosyne.ui.theme.LocalTones
import app.mnemosyne.ui.visual.VisualView

/** True when the card is best presented centred, as a single statement. */
fun ContentCard.isStatement(): Boolean =
    role == CardRole.QUOTE || (role == CardRole.INTRODUCTION && blocks.size <= 2) ||
        (blocks.size == 1 && blocks[0] is QuoteBlock)

/** Words of running text in the card (visual labels excluded). */
fun ContentCard.wordCount(): Int = blocks.sumOf { b ->
    fun words(t: String) = t.split(Regex("\\s+")).count { it.isNotBlank() }
    when (b) {
        is HeadingBlock -> words(b.text)
        is ParagraphBlock -> words(b.text)
        is ListBlock -> b.items.sumOf { words(it) }
        is QuoteBlock -> words(b.text)
        is DefinitionBlock -> words(b.term) + words(b.text)
        is CalloutBlock -> words(b.text)
        is ImageBlock, is VisualBlock -> 0
    }
}

/**
 * A short card made of a few sentences (and possibly one visual): shown with larger text
 * and centred vertically, so one small idea fills the screen instead of a dense page.
 */
fun ContentCard.isShort(): Boolean =
    blocks.any { it is ParagraphBlock } &&
        blocks.all { it is ParagraphBlock || it is VisualBlock || it is ImageBlock } &&
        blocks.count { it is VisualBlock || it is ImageBlock } <= 1 &&
        wordCount() <= SHORT_CARD_WORDS

const val SHORT_CARD_WORDS = 45

@Composable
fun ContentCardView(card: ContentCard, courseId: String, sources: Map<String, Source>) {
    val statement = card.isStatement()
    val lead = !statement && card.isShort()
    val synthesis = card.role == CardRole.SYNTHESIS
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (statement) Alignment.CenterHorizontally else Alignment.Start) {
        Labels.role(card.role)?.let {
            Kicker(it)
            Spacer(Modifier.height(10.dp))
        }
        card.title?.let {
            Text(
                it,
                style = if (card.role == CardRole.INTRODUCTION) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium,
                textAlign = if (statement) TextAlign.Center else TextAlign.Start,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(18.dp))
        }
        val body = @Composable {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                card.blocks.forEach { BlockView(it, courseId, sources, centered = statement, lead = lead) }
            }
        }
        if (synthesis) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) { body() }
            }
        } else {
            body()
        }
        SourceNote(card.sourceIds, sources)
    }
}

@Composable
fun SourceNote(ids: List<String>, sources: Map<String, Source>) {
    val cited = ids.mapNotNull { sources[it] }
    if (cited.isEmpty()) return
    Spacer(Modifier.height(24.dp))
    Column {
        Kicker("Fontes", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        cited.forEach {
            Text(it.citation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 2.dp))
        }
    }
}

@Composable
fun BlockView(block: Block, courseId: String, sources: Map<String, Source>, centered: Boolean = false, lead: Boolean = false) {
    val tones = LocalTones.current
    when (block) {
        is HeadingBlock -> Text(block.text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        is ParagraphBlock -> {
            val base = MaterialTheme.typography.bodyLarge
            val style = if (lead) base.copy(fontSize = base.fontSize * 1.2f, lineHeight = base.lineHeight * 1.2f) else base
            MarkupText(block.text, style = style.copy(textAlign = if (centered) TextAlign.Center else TextAlign.Start))
        }
        is ListBlock -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            block.items.forEachIndexed { i, item ->
                Bullet(item, marker = if (block.style == ListStyle.NUMBER) "${i + 1}." else "•", style = MaterialTheme.typography.bodyLarge)
            }
        }
        is QuoteBlock -> QuoteView(block, sources, centered)
        is DefinitionBlock -> {
            val c = tones[Tone.ACCENT]
            Surface(color = c.soft, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text(block.term, style = MaterialTheme.typography.titleLarge, color = c.strong)
                    Spacer(Modifier.height(6.dp))
                    MarkupText(block.text, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        is CalloutBlock -> {
            val c = tones[
                when (block.kind) {
                    CalloutKind.NOTE -> Tone.NEUTRAL
                    CalloutKind.KEY -> Tone.ACCENT
                    CalloutKind.EXAMPLE -> Tone.SAGE
                    CalloutKind.WARNING -> Tone.CLAY
                },
            ]
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                Canvas(Modifier.width(3.dp).fillMaxHeight()) { drawRect(c.strong) }
                Column(Modifier.padding(start = 16.dp, top = 2.dp, bottom = 2.dp)) {
                    Kicker(block.title ?: Labels.callout(block.kind), color = c.strong)
                    Spacer(Modifier.height(6.dp))
                    MarkupText(block.text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        is ImageBlock -> {
            val container = LocalContainer.current
            val widthPx = LocalWindowInfo.current.containerSize.width
            Column {
                AssetImage(
                    file = container.library.assetFile(courseId, block.src),
                    loader = container.images,
                    contentDescription = block.alt,
                    targetWidthPx = widthPx,
                    modifier = Modifier.fillMaxWidth(),
                )
                val caption = listOfNotNull(block.caption, block.credit?.let { "Crédito: $it" }).joinToString(" — ")
                if (caption.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    MarkupText(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        is VisualBlock -> VisualView(block)
    }
}

@Composable
private fun QuoteView(block: QuoteBlock, sources: Map<String, Source>, centered: Boolean) {
    val attribution = block.attribution ?: block.sourceId?.let { sources[it]?.citation }
    val accent = MaterialTheme.colorScheme.secondary
    if (centered) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("“", style = MaterialTheme.typography.displayLarge.copy(fontSize = 64.sp, lineHeight = 48.sp), color = accent)
            MarkupText(
                block.text,
                style = MaterialTheme.typography.headlineSmall.copy(fontStyle = FontStyle.Italic, textAlign = TextAlign.Center, lineHeight = 32.sp),
            )
            attribution?.let {
                Spacer(Modifier.height(16.dp))
                Text("— $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    } else {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Canvas(Modifier.width(3.dp).fillMaxHeight()) { drawLine(accent, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), strokeWidth = size.width) }
            Column(Modifier.padding(start = 18.dp)) {
                MarkupText(block.text, style = MaterialTheme.typography.titleMedium.copy(fontStyle = FontStyle.Italic, fontWeight = androidx.compose.ui.text.font.FontWeight.Normal, lineHeight = 27.sp))
                attribution?.let {
                    Spacer(Modifier.height(8.dp))
                    Text("— $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
