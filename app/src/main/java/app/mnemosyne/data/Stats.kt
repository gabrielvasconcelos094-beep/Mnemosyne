package app.mnemosyne.data

import app.mnemosyne.data.db.CourseEntity
import app.mnemosyne.data.db.LessonEntity
import app.mnemosyne.data.db.LessonProgressEntity
import app.mnemosyne.data.db.MnemosyneDatabase
import app.mnemosyne.data.db.QuestionAttemptEntity
import app.mnemosyne.data.db.ReviewLogEntity
import app.mnemosyne.data.db.SrsStateEntity
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/*
 * All statistics are simple, documented counts and proportions over the learner's own
 * history. They describe behaviour in this app; they are not measurements of ability.
 * Scoring of one attempt: correct = 1, partial = 0.5, incorrect = 0.
 */

data class Score(val attempts: Int, val points: Double) {
    val rate: Double? get() = if (attempts == 0) null else points / attempts
}

data class PurposeStat(val purpose: String, val score: Score)
data class CalibrationStat(val confidence: Int, val score: Score)
data class ConceptStat(val concept: String, val score: Score)
data class LessonCalibration(val courseTitle: String, val lessonTitle: String, val understanding: Int, val score: Score)

data class LearningStats(
    val coursesStarted: Int,
    val coursesCompleted: Int,
    val lessonsCompleted: Int,
    val overall: Score,
    val selfAssessedShare: Double?,
    val byPurpose: List<PurposeStat>,
    val calibration: List<CalibrationStat>,
    /** Attempts declared "confident" that were wrong. */
    val confidentErrors: Int,
    val lessonCalibration: List<LessonCalibration>,
    val difficultConcepts: List<ConceptStat>,
    val reviewsLast7Days: Int,
    val reviewsLast30Days: Int,
    /** Share of reviews of mature (REVIEW phase) cards not rated "again", last 30 days. */
    val reviewRetention30Days: Score,
    val activeFlashcards: Int,
    val dueNow: Int,
    val dueNext7Days: Int,
    /** Practice events (answers + reviews) per day, oldest first, last 14 days. */
    val activity14Days: List<Int>,
)

object StatsCalculator {
    fun points(outcome: String) = when (outcome) {
        Outcome.CORRECT.name -> 1.0
        Outcome.PARTIAL.name -> 0.5
        else -> 0.0
    }

    private fun score(list: List<QuestionAttemptEntity>) = Score(list.size, list.sumOf { points(it.outcome) })

    fun compute(
        now: Instant,
        zone: ZoneId,
        courses: List<CourseEntity>,
        lessons: List<LessonEntity>,
        progress: List<LessonProgressEntity>,
        attempts: List<QuestionAttemptEntity>,
        logs: List<ReviewLogEntity>,
        states: List<SrsStateEntity>,
        activeFlashcardIds: Set<String>,
    ): LearningStats {
        val lessonKeys = lessons.map { it.courseId to it.id }.toSet()
        val validProgress = progress.filter { (it.courseId to it.lessonId) in lessonKeys }
        val completedKeys = validProgress.filter { it.completedAt != null }.map { it.courseId to it.lessonId }.toSet()
        val lessonsByCourse = lessons.groupBy { it.courseId }
        val coursesStarted = validProgress.map { it.courseId }.toSet().size
        val coursesCompleted = lessonsByCourse.count { (courseId, ls) -> ls.isNotEmpty() && ls.all { (courseId to it.id) in completedKeys } }

        val byPurpose = listOf("RECALL", "UNDERSTANDING", "APPLICATION", "TRANSFER").map { p ->
            PurposeStat(p, score(attempts.filter { it.purpose == p }))
        }
        val calibration = (1..3).map { c -> CalibrationStat(c, score(attempts.filter { it.confidence == c })) }
        val confidentErrors = attempts.count { it.confidence == 3 && it.outcome == Outcome.INCORRECT.name }

        val courseTitles = courses.associate { it.id to it.title }
        val lessonTitles = lessons.associate { (it.courseId to it.id) to it.title }
        val lessonCalibration = validProgress.filter { it.understanding != null }
            .sortedByDescending { it.updatedAt }
            .mapNotNull { p ->
                val s = score(attempts.filter { it.courseId == p.courseId && it.lessonId == p.lessonId && !it.selfAssessed })
                if (s.attempts == 0) null
                else LessonCalibration(courseTitles[p.courseId] ?: p.courseId, lessonTitles[p.courseId to p.lessonId] ?: p.lessonId, p.understanding!!, s)
            }
            .take(10)

        val concepts = attempts.flatMap { a -> a.concepts.split('\n').filter { it.isNotBlank() }.map { it.trim() to a } }
            .groupBy({ it.first }, { it.second })
            .map { (concept, list) -> ConceptStat(concept, score(list)) }
            .filter { it.score.attempts >= 2 && (it.score.rate ?: 1.0) < 0.7 }
            .sortedBy { it.score.rate }
            .take(8)

        val nowMs = now.toEpochMilli()
        val day = 24 * 60 * 60 * 1000L
        val recentLogs30 = logs.filter { it.reviewedAt >= nowMs - 30 * day }
        val matureReviews = recentLogs30.filter { it.phaseBefore == "REVIEW" }
        val retention = Score(matureReviews.size, matureReviews.count { it.rating > 1 }.toDouble())

        val activeStates = states.filter { it.flashcardId in activeFlashcardIds }
        val today = now.atZone(zone).toLocalDate()
        val activity = (13 downTo 0).map { back ->
            val date = today.minusDays(back.toLong())
            val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            attempts.count { it.attemptedAt in start until end } + logs.count { it.reviewedAt in start until end }
        }

        return LearningStats(
            coursesStarted = coursesStarted,
            coursesCompleted = coursesCompleted,
            lessonsCompleted = completedKeys.size,
            overall = score(attempts),
            selfAssessedShare = if (attempts.isEmpty()) null else attempts.count { it.selfAssessed }.toDouble() / attempts.size,
            byPurpose = byPurpose,
            calibration = calibration,
            confidentErrors = confidentErrors,
            lessonCalibration = lessonCalibration,
            difficultConcepts = concepts,
            reviewsLast7Days = logs.count { it.reviewedAt >= nowMs - 7 * day },
            reviewsLast30Days = recentLogs30.size,
            reviewRetention30Days = retention,
            activeFlashcards = activeStates.size,
            dueNow = activeStates.count { it.due <= nowMs },
            dueNext7Days = activeStates.count { it.due > nowMs && it.due <= now.plus(7, ChronoUnit.DAYS).toEpochMilli() },
            activity14Days = activity,
        )
    }
}

class StatsRepository(private val db: MnemosyneDatabase, private val clock: () -> Long = System::currentTimeMillis) {
    suspend fun compute(): LearningStats {
        val content = db.contentDao()
        val progress = db.progressDao()
        val flash = db.flashcardDao()
        val courses = mutableListOf<CourseEntity>()
        val lessons = mutableListOf<LessonEntity>()
        val ids = progress.allLessonProgress().map { it.courseId }.toSet() + flash.all().mapNotNull { it.courseId }
        for (id in ids) {
            content.getCourse(id)?.let { courses += it; lessons += content.getLessons(id) }
        }
        val flashcards = flash.all()
        return StatsCalculator.compute(
            now = Instant.ofEpochMilli(clock()), zone = ZoneId.systemDefault(),
            courses = courses, lessons = lessons, progress = progress.allLessonProgress(),
            attempts = progress.allAttempts(), logs = flash.allLogs(), states = flash.allStates(),
            activeFlashcardIds = flashcards.filter { !it.suspended }.map { it.id }.toSet(),
        )
    }
}
