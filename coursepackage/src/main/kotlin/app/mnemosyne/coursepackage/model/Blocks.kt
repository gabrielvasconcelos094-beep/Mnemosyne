package app.mnemosyne.coursepackage.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Content building blocks of a card, polymorphic on `type`.
 *
 * Text fields accept a minimal inline markup: `**bold**` and `*italic*`. Nothing else is
 * interpreted — no HTML, no links, no scripts.
 */
@Serializable
sealed interface Block

@Serializable
@SerialName("heading")
data class HeadingBlock(val text: String) : Block

@Serializable
@SerialName("paragraph")
data class ParagraphBlock(val text: String) : Block

@Serializable
enum class ListStyle {
    @SerialName("bullet") BULLET,
    @SerialName("number") NUMBER,
}

@Serializable
@SerialName("list")
data class ListBlock(
    val items: List<String>,
    val style: ListStyle = ListStyle.BULLET,
) : Block

@Serializable
@SerialName("quote")
data class QuoteBlock(
    val text: String,
    val attribution: String? = null,
    val sourceId: String? = null,
) : Block

@Serializable
@SerialName("definition")
data class DefinitionBlock(
    val term: String,
    val text: String,
) : Block

@Serializable
enum class CalloutKind {
    @SerialName("note") NOTE,
    @SerialName("key") KEY,
    @SerialName("example") EXAMPLE,
    @SerialName("warning") WARNING,
}

@Serializable
@SerialName("callout")
data class CalloutBlock(
    val text: String,
    val kind: CalloutKind = CalloutKind.NOTE,
    val title: String? = null,
) : Block

@Serializable
@SerialName("image")
data class ImageBlock(
    /** Path inside the package, e.g. `assets/figure-1.webp`. */
    val src: String,
    /** Text alternative for screen readers. Required. */
    val alt: String,
    val caption: String? = null,
    val credit: String? = null,
) : Block

@Serializable
@SerialName("visual")
data class VisualBlock(
    /** Text alternative for screen readers. Required. */
    val alt: String,
    val visual: Visual,
    val caption: String? = null,
) : Block
