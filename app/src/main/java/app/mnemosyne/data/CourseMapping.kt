package app.mnemosyne.data

import app.mnemosyne.coursepackage.PackageFormat
import app.mnemosyne.coursepackage.model.*
import app.mnemosyne.coursepackage.text.InlineMarkup
import app.mnemosyne.data.db.CardEntity
import app.mnemosyne.data.db.CourseEntity
import app.mnemosyne.data.db.FlashcardEntity
import app.mnemosyne.data.db.LessonEntity
import app.mnemosyne.data.db.ModuleEntity
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/** Converts a validated package into content rows. Pure functions, unit-tested. */
object CourseMapping {
    private val json = PackageFormat.storageJson
    private val stringList = ListSerializer(String.serializer())
    private val sourceList = ListSerializer(Source.serializer())

    data class Content(
        val course: CourseEntity,
        val modules: List<ModuleEntity>,
        val lessons: List<LessonEntity>,
        val cards: List<CardEntity>,
        val flashcards: List<FlashcardEntity>,
    )

    fun importedFlashcardId(courseId: String, flashcardId: String) = "$courseId/$flashcardId"

    fun toContent(pkg: CoursePackage, now: Long, importedAt: Long = now): Content {
        val modules = pkg.modules.mapIndexed { i, m -> ModuleEntity(pkg.id, m.id, i, m.title, m.summary) }
        val lessons = mutableListOf<LessonEntity>()
        val cards = mutableListOf<CardEntity>()
        var lessonPosition = 0
        for (m in pkg.modules) {
            for (l in m.lessons) {
                lessons += LessonEntity(
                    courseId = pkg.id, id = l.id, moduleId = m.id, position = lessonPosition++,
                    title = l.title, summary = l.summary, estimatedMinutes = l.estimatedMinutes,
                    objectivesJson = json.encodeToString(stringList, l.objectives),
                    cardCount = l.cards.size,
                    questionCount = l.cards.count { it is QuestionCard },
                )
                l.cards.forEachIndexed { i, card ->
                    cards += CardEntity(
                        courseId = pkg.id, id = card.id, lessonId = l.id, position = i,
                        type = typeOf(card),
                        json = encodeCard(card),
                        searchText = searchText(card),
                    )
                }
            }
        }
        val course = CourseEntity(
            id = pkg.id, title = pkg.title, subtitle = pkg.subtitle, description = pkg.description,
            authors = pkg.authors.joinToString("\n"), producedWith = pkg.producedWith,
            discipline = pkg.discipline, category = pkg.category,
            depth = pkg.depth.name, language = pkg.language, estimatedMinutes = pkg.estimatedMinutes,
            contentVersion = pkg.version, formatVersion = pkg.formatVersion,
            objectivesJson = json.encodeToString(stringList, pkg.objectives),
            prerequisitesJson = json.encodeToString(stringList, pkg.prerequisites),
            tagsJson = json.encodeToString(stringList, pkg.tags),
            sourcesJson = json.encodeToString(sourceList, pkg.sources),
            coverTone = pkg.cover?.tone?.name, coverImage = pkg.cover?.image,
            moduleCount = pkg.modules.size, lessonCount = lessons.size, cardCount = cards.size,
            questionCount = lessons.sumOf { it.questionCount },
            importedAt = importedAt, updatedAt = now,
        )
        val flashcards = pkg.flashcards.map {
            FlashcardEntity(
                id = importedFlashcardId(pkg.id, it.id), courseId = pkg.id, origin = "IMPORTED",
                front = it.front, back = it.back, explanation = it.explanation, lessonId = it.lessonId,
                sourceCardId = null, createdAt = now, updatedAt = now,
            )
        }
        return Content(course, modules, lessons, cards, flashcards)
    }

    fun encodeCard(card: Card): String = json.encodeToString(Card.serializer(), card)
    fun decodeCard(text: String): Card = json.decodeFromString(Card.serializer(), text)
    fun decodeStrings(text: String): List<String> = json.decodeFromString(stringList, text)
    fun decodeSources(text: String): List<Source> = json.decodeFromString(sourceList, text)

    fun typeOf(card: Card): String = when (card) {
        is ContentCard -> "content"
        is SingleChoiceCard -> "single_choice"
        is MultipleChoiceCard -> "multiple_choice"
        is TrueFalseCard -> "true_false"
        is FreeRecallCard -> "free_recall"
        is OrderingCard -> "ordering"
        is ReflectionCard -> "reflection"
    }

    fun searchText(card: Card): String {
        val parts = mutableListOf<String>()
        fun blocks(list: List<Block>) = list.forEach { b ->
            when (b) {
                is HeadingBlock -> parts += b.text
                is ParagraphBlock -> parts += b.text
                is ListBlock -> parts += b.items
                is QuoteBlock -> { parts += b.text; b.attribution?.let { parts += it } }
                is DefinitionBlock -> { parts += b.term; parts += b.text }
                is CalloutBlock -> { b.title?.let { parts += it }; parts += b.text }
                is ImageBlock -> { parts += b.alt; b.caption?.let { parts += it } }
                is VisualBlock -> { parts += b.alt; b.caption?.let { parts += it } }
            }
        }
        when (card) {
            is ContentCard -> { card.title?.let { parts += it }; blocks(card.blocks) }
            is QuestionCard -> { parts += card.prompt; blocks(card.context) }
            is ReflectionCard -> { parts += card.prompt; blocks(card.context) }
        }
        return parts.joinToString(" ") { InlineMarkup.plain(it) }
    }

    /** Title-like summary of a card, for bookmarks and search results. */
    fun headline(card: Card): String = when (card) {
        is ContentCard -> card.title ?: card.blocks.firstNotNullOfOrNull {
            when (it) {
                is HeadingBlock -> it.text
                is ParagraphBlock -> it.text
                is DefinitionBlock -> it.term
                is QuoteBlock -> it.text
                else -> null
            }
        } ?: ""
        is QuestionCard -> card.prompt
        is ReflectionCard -> card.prompt
    }.let { InlineMarkup.plain(it) }.take(160)
}
