package app.mnemosyne.srs

import io.github.openspacedrepetition.Card as FsrsCard
import io.github.openspacedrepetition.Rating as FsrsRating
import io.github.openspacedrepetition.Scheduler as FsrsScheduler
import io.github.openspacedrepetition.State as FsrsState
import java.time.Duration
import java.time.Instant

enum class Rating(val value: Int) { AGAIN(1), HARD(2), GOOD(3), EASY(4);
    companion object { fun of(value: Int) = entries.first { it.value == value } }
}

enum class Phase { LEARNING, REVIEW, RELEARNING }

/** Scheduler-independent view of a flashcard's memory state. */
data class SrsState(
    val phase: Phase,
    val step: Int?,
    val stability: Double?,
    val difficulty: Double?,
    val due: Instant,
    val lastReview: Instant?,
    val reps: Int = 0,
    val lapses: Int = 0,
)

/**
 * Replaceable scheduling contract. The app depends only on this interface, so the
 * algorithm (or its parameters, e.g. after per-user optimisation) can change without
 * touching the UI or the database schema.
 */
interface SpacedRepetitionScheduler {
    val name: String
    fun newState(now: Instant): SrsState
    fun review(state: SrsState, rating: Rating, now: Instant): SrsState
    /** Probability of recall now, if the algorithm models it. */
    fun retrievability(state: SrsState, now: Instant): Double?
    fun preview(state: SrsState, now: Instant): Map<Rating, Instant> =
        Rating.entries.associateWith { review(state, it, now).due }
}

/**
 * FSRS through the official `java-fsrs` library (open-spaced-repetition, MIT licence),
 * with its default FSRS-6 parameters. Mnemosyne does not reimplement the algorithm.
 */
class FsrsSpacedRepetition(
    desiredRetention: Double = 0.9,
    enableFuzzing: Boolean = true,
) : SpacedRepetitionScheduler {

    private val scheduler: FsrsScheduler = FsrsScheduler.builder()
        .desiredRetention(desiredRetention.coerceIn(0.7, 0.97))
        .enableFuzzing(enableFuzzing)
        .build()

    override val name = "FSRS (java-fsrs 1.0.0)"

    override fun newState(now: Instant) = SrsState(
        phase = Phase.LEARNING, step = 0, stability = null, difficulty = null,
        due = now, lastReview = null,
    )

    override fun review(state: SrsState, rating: Rating, now: Instant): SrsState {
        val result = scheduler.reviewCard(state.toFsrs(), rating.toFsrs(), now)
        val card = result.card()
        val lapse = state.phase == Phase.REVIEW && rating == Rating.AGAIN
        return SrsState(
            phase = card.state.toPhase(),
            step = card.step,
            stability = card.stability,
            difficulty = card.difficulty,
            due = card.due,
            lastReview = card.lastReview,
            reps = state.reps + 1,
            lapses = state.lapses + if (lapse) 1 else 0,
        )
    }

    override fun retrievability(state: SrsState, now: Instant): Double? =
        if (state.lastReview == null || state.stability == null) null
        else scheduler.getCardRetrievability(state.toFsrs(), now)

    private fun SrsState.toFsrs(): FsrsCard = FsrsCard.builder()
        .cardId(0)
        .state(phase.toFsrs())
        .step(step)
        .stability(stability)
        .difficulty(difficulty)
        .due(due)
        .lastReview(lastReview)
        .build()

    private fun Phase.toFsrs() = when (this) {
        Phase.LEARNING -> FsrsState.LEARNING
        Phase.REVIEW -> FsrsState.REVIEW
        Phase.RELEARNING -> FsrsState.RELEARNING
    }

    private fun FsrsState.toPhase() = when (this) {
        FsrsState.LEARNING -> Phase.LEARNING
        FsrsState.REVIEW -> Phase.REVIEW
        FsrsState.RELEARNING -> Phase.RELEARNING
    }

    private fun Rating.toFsrs() = when (this) {
        Rating.AGAIN -> FsrsRating.AGAIN
        Rating.HARD -> FsrsRating.HARD
        Rating.GOOD -> FsrsRating.GOOD
        Rating.EASY -> FsrsRating.EASY
    }
}

/** Human-friendly interval label, e.g. "10 min", "3 d", "2 meses". */
fun formatInterval(from: Instant, to: Instant): String {
    val d = Duration.between(from, to)
    val minutes = d.toMinutes().coerceAtLeast(1)
    return when {
        minutes < 60 -> "$minutes min"
        minutes < 60 * 24 -> "${minutes / 60} h"
        minutes < 60 * 24 * 31 -> "${(minutes / (60 * 24)).coerceAtLeast(1)} d"
        minutes < 60 * 24 * 365 -> (minutes / (60 * 24 * 30)).let { if (it == 1L) "1 mês" else "$it meses" }
        else -> "%.1f anos".format(minutes / (60.0 * 24 * 365))
    }
}
