package app.mnemosyne.coursepackage.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A card is one page of a lesson. Cards are polymorphic on the `type` field.
 *
 * Content cards are built from [Block]s, so the layout follows the content instead of a
 * fixed template. Practice cards ([QuestionCard], [ReflectionCard]) are interactive.
 */
@Serializable
sealed interface Card {
    val id: String
    val sourceIds: List<String>
    /** Concept tags, used to group difficulties in the statistics. */
    val concepts: List<String>
}

/** Pedagogical intent of a content card. It changes the kicker label and some layout details. */
@Serializable
enum class CardRole {
    @SerialName("introduction") INTRODUCTION,
    @SerialName("concept") CONCEPT,
    @SerialName("context") CONTEXT,
    @SerialName("theory") THEORY,
    @SerialName("example") EXAMPLE,
    @SerialName("comparison") COMPARISON,
    @SerialName("quote") QUOTE,
    @SerialName("illustration") ILLUSTRATION,
    @SerialName("application") APPLICATION,
    @SerialName("synthesis") SYNTHESIS,
}

@Serializable
@SerialName("content")
data class ContentCard(
    override val id: String,
    val role: CardRole? = null,
    val title: String? = null,
    val blocks: List<Block> = emptyList(),
    override val sourceIds: List<String> = emptyList(),
    override val concepts: List<String> = emptyList(),
) : Card

/** What a question is meant to check. Statistics are reported per purpose. */
@Serializable
enum class QuestionPurpose {
    /** Retrieve a fact or definition. */
    @SerialName("recall") RECALL,
    /** Explain, relate, distinguish. */
    @SerialName("understanding") UNDERSTANDING,
    /** Use the idea in a situation like the ones taught. */
    @SerialName("application") APPLICATION,
    /** Use the idea in a situation different from the ones taught. */
    @SerialName("transfer") TRANSFER,
}

/** Common shape of every graded practice card. */
@Serializable
sealed interface QuestionCard : Card {
    val prompt: String
    val purpose: QuestionPurpose
    /** Optional material shown above the prompt: a scenario, a visual, a quote. */
    val context: List<Block>
    /** Explanation shown after answering, whatever the answer. */
    val explanation: String?
    /** Card to revisit when the answer is wrong. */
    val reviewCardId: String?
}

@Serializable
data class ChoiceOption(
    val id: String,
    val text: String,
    val correct: Boolean = false,
    /** Feedback specific to this option: why it is right, or which misconception it reflects. */
    val feedback: String? = null,
)

@Serializable
@SerialName("single_choice")
data class SingleChoiceCard(
    override val id: String,
    override val prompt: String,
    val options: List<ChoiceOption>,
    override val purpose: QuestionPurpose = QuestionPurpose.RECALL,
    override val context: List<Block> = emptyList(),
    override val explanation: String? = null,
    override val reviewCardId: String? = null,
    override val sourceIds: List<String> = emptyList(),
    override val concepts: List<String> = emptyList(),
) : QuestionCard

@Serializable
@SerialName("multiple_choice")
data class MultipleChoiceCard(
    override val id: String,
    override val prompt: String,
    val options: List<ChoiceOption>,
    override val purpose: QuestionPurpose = QuestionPurpose.UNDERSTANDING,
    override val context: List<Block> = emptyList(),
    override val explanation: String? = null,
    override val reviewCardId: String? = null,
    override val sourceIds: List<String> = emptyList(),
    override val concepts: List<String> = emptyList(),
) : QuestionCard

@Serializable
@SerialName("true_false")
data class TrueFalseCard(
    override val id: String,
    /** The statement to judge. */
    override val prompt: String,
    val answer: Boolean,
    override val purpose: QuestionPurpose = QuestionPurpose.RECALL,
    override val context: List<Block> = emptyList(),
    override val explanation: String? = null,
    override val reviewCardId: String? = null,
    override val sourceIds: List<String> = emptyList(),
    override val concepts: List<String> = emptyList(),
) : QuestionCard

/**
 * Open question. There is no automatic grading: the learner compares their answer with a
 * reference answer and a list of criteria, then assesses it themselves.
 */
@Serializable
@SerialName("free_recall")
data class FreeRecallCard(
    override val id: String,
    override val prompt: String,
    val modelAnswer: String,
    val criteria: List<String> = emptyList(),
    override val purpose: QuestionPurpose = QuestionPurpose.RECALL,
    override val context: List<Block> = emptyList(),
    override val explanation: String? = null,
    override val reviewCardId: String? = null,
    override val sourceIds: List<String> = emptyList(),
    override val concepts: List<String> = emptyList(),
) : QuestionCard

@Serializable
data class OrderItem(val id: String, val text: String)

/** Put items in order. Items are authored in the correct order; the app shuffles them. */
@Serializable
@SerialName("ordering")
data class OrderingCard(
    override val id: String,
    override val prompt: String,
    val items: List<OrderItem>,
    override val purpose: QuestionPurpose = QuestionPurpose.UNDERSTANDING,
    override val context: List<Block> = emptyList(),
    override val explanation: String? = null,
    override val reviewCardId: String? = null,
    override val sourceIds: List<String> = emptyList(),
    override val concepts: List<String> = emptyList(),
) : QuestionCard

/**
 * Self-explanation prompt. Not graded: the learner writes, then compares with an
 * example explanation. Does not count towards accuracy.
 */
@Serializable
@SerialName("reflection")
data class ReflectionCard(
    override val id: String,
    val prompt: String,
    val hint: String? = null,
    val modelAnswer: String? = null,
    val criteria: List<String> = emptyList(),
    val context: List<Block> = emptyList(),
    override val sourceIds: List<String> = emptyList(),
    override val concepts: List<String> = emptyList(),
) : Card
