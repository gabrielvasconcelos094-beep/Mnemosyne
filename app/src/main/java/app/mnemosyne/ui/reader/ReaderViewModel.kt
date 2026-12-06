package app.mnemosyne.ui.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.mnemosyne.AppContainer
import app.mnemosyne.coursepackage.model.*
import app.mnemosyne.data.CourseMapping
import app.mnemosyne.data.LessonContent
import app.mnemosyne.data.Outcome
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Per-card interaction state, kept for the whole reading session (survives paging). */
sealed interface AnswerState {
    data class Choice(
        val selected: Set<String> = emptySet(),
        val confidence: Int? = null,
        val outcome: Outcome? = null,
    ) : AnswerState { val checked get() = outcome != null }

    data class Ordering(
        val order: List<String>,
        val confidence: Int? = null,
        val outcome: Outcome? = null,
    ) : AnswerState { val checked get() = outcome != null }

    data class Recall(
        val text: String = "",
        val revealed: Boolean = false,
        val criteriaMet: Set<Int> = emptySet(),
        val outcome: Outcome? = null,
    ) : AnswerState

    data class Reflection(
        val text: String = "",
        val hintShown: Boolean = false,
        val revealed: Boolean = false,
    ) : AnswerState
}

/** Grading rules, pure and unit-tested. */
object Grading {
    fun single(card: SingleChoiceCard, selected: Set<String>): Outcome =
        if (selected.size == 1 && card.options.first { it.correct }.id in selected) Outcome.CORRECT else Outcome.INCORRECT

    fun trueFalse(card: TrueFalseCard, selected: Set<String>): Outcome =
        if (selected == setOf(if (card.answer) "true" else "false")) Outcome.CORRECT else Outcome.INCORRECT

    /** Correct choices found minus wrong choices made, over the number of correct choices. */
    fun multiple(card: MultipleChoiceCard, selected: Set<String>): Outcome {
        val correct = card.options.filter { it.correct }.map { it.id }.toSet()
        val hits = selected.count { it in correct }
        val wrong = selected.count { it !in correct }
        val score = (hits - wrong).toDouble() / correct.size
        return when {
            hits == correct.size && wrong == 0 -> Outcome.CORRECT
            score > 0 -> Outcome.PARTIAL
            else -> Outcome.INCORRECT
        }
    }

    /** Correct when every item is in place; partial when at least half are. */
    fun ordering(card: OrderingCard, order: List<String>): Outcome {
        val inPlace = card.items.indices.count { order.getOrNull(it) == card.items[it].id }
        return when {
            inPlace == card.items.size -> Outcome.CORRECT
            inPlace * 2 >= card.items.size -> Outcome.PARTIAL
            else -> Outcome.INCORRECT
        }
    }

    /** Deterministic shuffle that never starts in the correct order. */
    fun initialOrder(card: OrderingCard): List<String> {
        val ids = card.items.map { it.id }
        val shuffled = ids.shuffled(java.util.Random(card.id.hashCode().toLong()))
        return if (shuffled == ids) ids.drop(1) + ids.first() else shuffled
    }
}

data class CompletionInfo(val flashcardsIntroduced: Int)

class ReaderViewModel(
    private val c: AppContainer,
    val courseId: String,
    val lessonId: String,
    private val startCardId: String?,
) : ViewModel() {
    var content by mutableStateOf<LessonContent?>(null)
        private set
    var sources by mutableStateOf<Map<String, Source>>(emptyMap())
        private set
    var initialPage by mutableIntStateOf(0)
        private set
    var askConfidence by mutableStateOf(true)
        private set
    var completion by mutableStateOf<CompletionInfo?>(null)
        private set
    var understanding by mutableStateOf<Int?>(null)
        private set

    val answers = mutableStateMapOf<String, AnswerState>()
    val bookmarks = mutableStateMapOf<String, Boolean>()

    init {
        viewModelScope.launch {
            askConfidence = c.settings.settings.first().askConfidence
            val loaded = c.study.loadLesson(courseId, lessonId) ?: return@launch
            sources = CourseMapping.decodeSources(loaded.course.sourcesJson).associateBy { it.id }
            loaded.bookmarks.forEach { bookmarks[it] = true }
            loaded.reflections.forEach { (id, text) -> answers[id] = AnswerState.Reflection(text = text) }
            initialPage = when {
                startCardId != null -> loaded.cards.indexOfFirst { it.id == startCardId }.coerceAtLeast(0)
                loaded.progress != null && loaded.progress.completedAt == null ->
                    loaded.cards.indexOfFirst { it.id == loaded.progress.lastCardId }.takeIf { it >= 0 }
                        ?: loaded.progress.lastCardIndex.coerceIn(0, loaded.cards.lastIndex)
                else -> 0
            }
            content = loaded
            c.library.markOpened(courseId, lessonId)
        }
    }

    fun onPage(index: Int) {
        val cards = content?.cards ?: return
        viewModelScope.launch {
            if (index >= cards.size) {
                if (completion == null) completion = CompletionInfo(c.study.completeLesson(courseId, lessonId))
            } else {
                c.study.savePosition(courseId, lessonId, cards[index].id, index)
            }
        }
    }

    fun toggleBookmark(card: Card) {
        val on = bookmarks[card.id] != true
        bookmarks[card.id] = on
        viewModelScope.launch { c.study.setBookmark(courseId, lessonId, card.id, on) }
    }

    fun update(cardId: String, state: AnswerState) { answers[cardId] = state }

    fun check(card: QuestionCard) {
        val outcome: Outcome
        val response: String
        val confidence: Int?
        when (card) {
            is SingleChoiceCard, is TrueFalseCard, is MultipleChoiceCard -> {
                val s = answers[card.id] as? AnswerState.Choice ?: return
                if (s.selected.isEmpty() || s.checked) return
                outcome = when (card) {
                    is SingleChoiceCard -> Grading.single(card, s.selected)
                    is TrueFalseCard -> Grading.trueFalse(card, s.selected)
                    is MultipleChoiceCard -> Grading.multiple(card, s.selected)
                }
                answers[card.id] = s.copy(outcome = outcome)
                response = s.selected.sorted().joinToString(",")
                confidence = s.confidence
            }
            is OrderingCard -> {
                val s = answers[card.id] as? AnswerState.Ordering ?: AnswerState.Ordering(Grading.initialOrder(card))
                if (s.checked) return
                outcome = Grading.ordering(card, s.order)
                answers[card.id] = s.copy(outcome = outcome)
                response = s.order.joinToString(",")
                confidence = s.confidence
            }
            is FreeRecallCard -> return
        }
        record(card, outcome, selfAssessed = false, confidence = confidence, response = response)
    }

    fun selfAssess(card: FreeRecallCard, outcome: Outcome) {
        val s = answers[card.id] as? AnswerState.Recall ?: return
        if (s.outcome != null) return
        answers[card.id] = s.copy(outcome = outcome)
        record(card, outcome, selfAssessed = true, confidence = null, response = s.text)
    }

    fun saveReflection(card: ReflectionCard) {
        val s = answers[card.id] as? AnswerState.Reflection ?: return
        if (s.text.isBlank()) return
        viewModelScope.launch { c.study.saveReflection(courseId, lessonId, card.id, s.text) }
    }

    fun rateUnderstanding(value: Int) {
        understanding = value
        viewModelScope.launch { c.study.rateUnderstanding(courseId, lessonId, value) }
    }

    private fun record(card: QuestionCard, outcome: Outcome, selfAssessed: Boolean, confidence: Int?, response: String?) {
        viewModelScope.launch {
            c.study.recordAttempt(courseId, lessonId, card, CourseMapping.typeOf(card), card.purpose, outcome, selfAssessed, confidence, response)
        }
    }

    /** Results of this reading session, for the completion page. */
    fun sessionResults(): List<Pair<QuestionCard, Outcome?>> =
        content?.cards.orEmpty().filterIsInstance<QuestionCard>().map { q ->
            q to when (val s = answers[q.id]) {
                is AnswerState.Choice -> s.outcome
                is AnswerState.Ordering -> s.outcome
                is AnswerState.Recall -> s.outcome
                else -> null
            }
        }
}
