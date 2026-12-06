package app.mnemosyne.coursepackage.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Root document of a Mnemosyne Course Package (`course.json`), format 1.x.
 *
 * The whole course lives in a single JSON document on purpose (see ADR-0003): a single
 * file is far easier for an external AI to produce consistently than several files that
 * cross-reference each other.
 */
@Serializable
data class CoursePackage(
    @SerialName("\$schema") val schema: String? = null,
    val format: String,
    val formatVersion: String,
    val id: String,
    val version: String = "1.0.0",
    val language: String = "pt-BR",
    val title: String,
    val subtitle: String? = null,
    val description: String,
    val authors: List<String> = emptyList(),
    /** Free text describing how the course was produced, e.g. "Claude, a partir de ...". */
    val producedWith: String? = null,
    val discipline: String? = null,
    /** A known category key (see [KnownCategories]) or free text. */
    val category: String? = null,
    val depth: Depth,
    val estimatedMinutes: Int? = null,
    val objectives: List<String> = emptyList(),
    val prerequisites: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val cover: Cover? = null,
    val modules: List<Module>,
    val flashcards: List<Flashcard> = emptyList(),
    val sources: List<Source> = emptyList(),
)

@Serializable
enum class Depth {
    @SerialName("essential") ESSENTIAL,
    @SerialName("intermediate") INTERMEDIATE,
    @SerialName("advanced") ADVANCED,
}

object KnownCategories {
    val keys = listOf(
        "literature", "philosophy", "linguistics", "history", "psychology",
        "arts_film", "sciences", "languages", "general",
    )
}

@Serializable
data class Cover(
    val tone: Tone? = null,
    /** Path of an image inside the package, e.g. `assets/cover.webp`. */
    val image: String? = null,
)

@Serializable
data class Module(
    val id: String,
    val title: String,
    val summary: String? = null,
    val lessons: List<Lesson>,
)

@Serializable
data class Lesson(
    val id: String,
    val title: String,
    val summary: String? = null,
    val estimatedMinutes: Int? = null,
    val objectives: List<String> = emptyList(),
    val cards: List<Card>,
)

@Serializable
data class Flashcard(
    val id: String,
    val front: String,
    val back: String,
    val explanation: String? = null,
    /** Lesson this flashcard consolidates, if any. */
    val lessonId: String? = null,
    val sourceIds: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
)

@Serializable
data class Source(
    val id: String,
    /** Full formatted reference (APA or similar). */
    val citation: String,
    val type: SourceType? = null,
    val year: Int? = null,
    val doi: String? = null,
    val url: String? = null,
    /** What this source supports in the course, or caveats about it. */
    val note: String? = null,
)

@Serializable
enum class SourceType {
    @SerialName("book") BOOK,
    @SerialName("chapter") CHAPTER,
    @SerialName("article") ARTICLE,
    @SerialName("review") REVIEW,
    @SerialName("website") WEBSITE,
    @SerialName("other") OTHER,
}

/** Semantic colour roles. Packages never carry raw colours: the app theme maps tones to colours. */
@Serializable
enum class Tone {
    @SerialName("neutral") NEUTRAL,
    @SerialName("accent") ACCENT,
    @SerialName("sage") SAGE,
    @SerialName("clay") CLAY,
    @SerialName("sky") SKY,
    @SerialName("ochre") OCHRE,
    @SerialName("plum") PLUM,
}
