package app.mnemosyne.data

import androidx.room.withTransaction
import app.mnemosyne.coursepackage.model.Card
import app.mnemosyne.coursepackage.model.QuestionPurpose
import app.mnemosyne.coursepackage.model.Source
import app.mnemosyne.data.db.*
import app.mnemosyne.srs.Phase
import app.mnemosyne.srs.Rating
import app.mnemosyne.srs.SpacedRepetitionScheduler
import app.mnemosyne.srs.SrsState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.util.UUID

// ---------------- Library ----------------

data class CourseDetail(
    val course: CourseEntity,
    val objectives: List<String>,
    val prerequisites: List<String>,
    val sources: List<Source>,
    val modules: List<ModuleWithLessons>,
    val userState: CourseUserStateEntity?,
    val bookmarks: List<BookmarkEntity>,
) {
    val lessons get() = modules.flatMap { it.lessons }
    val completedLessons get() = lessons.count { it.progress?.completedAt != null }
    /** First lesson in progress, else first not completed, else the first lesson. */
    val resumeLesson: LessonWithProgress?
        get() = lessons.firstOrNull { it.progress != null && it.progress.completedAt == null }
            ?: lessons.firstOrNull { it.progress?.completedAt == null }
            ?: lessons.firstOrNull()
}

data class ModuleWithLessons(val module: ModuleEntity, val lessons: List<LessonWithProgress>)

data class LessonWithProgress(val lesson: LessonEntity, val progress: LessonProgressEntity?)

class LibraryRepository(
    private val db: MnemosyneDatabase,
    private val files: CourseFiles,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val content = db.contentDao()
    private val progress = db.progressDao()
    private val flashcards = db.flashcardDao()

    fun courses(): Flow<List<CourseSummaryRow>> = content.observeCourseSummaries()

    fun userCategories(): Flow<List<String>> = progress.observeUserCategories().map { list -> list.map { it.name } }

    fun courseDetail(courseId: String): Flow<CourseDetail?> = combine(
        content.observeCourse(courseId),
        content.observeModules(courseId),
        content.observeLessons(courseId),
        progress.observeLessonProgress(courseId),
        combine(progress.observeUserState(courseId), progress.observeBookmarks(courseId)) { u, b -> u to b },
    ) { course, modules, lessons, progressRows, (user, bookmarks) ->
        course ?: return@combine null
        val byLesson = progressRows.associateBy { it.lessonId }
        CourseDetail(
            course = course,
            objectives = CourseMapping.decodeStrings(course.objectivesJson),
            prerequisites = CourseMapping.decodeStrings(course.prerequisitesJson),
            sources = CourseMapping.decodeSources(course.sourcesJson),
            modules = modules.map { m ->
                ModuleWithLessons(m, lessons.filter { it.moduleId == m.id }.map { LessonWithProgress(it, byLesson[it.id]) })
            },
            userState = user,
            bookmarks = bookmarks,
        )
    }

    suspend fun searchCards(query: String): List<CardSearchRow> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        val escaped = q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        return content.searchCards(escaped)
    }

    suspend fun setFavorite(courseId: String, favorite: Boolean) = updateUserState(courseId) { it.copy(favorite = favorite) }

    suspend fun setCustomCategory(courseId: String, category: String?) {
        val name = category?.trim()?.takeIf { it.isNotEmpty() }?.take(40)
        if (name != null) progress.upsertUserCategory(UserCategoryEntity(name, clock()))
        updateUserState(courseId) { it.copy(customCategory = name) }
    }

    suspend fun markOpened(courseId: String, lessonId: String?) =
        updateUserState(courseId) { it.copy(lastOpenedAt = clock(), lastLessonId = lessonId ?: it.lastLessonId) }

    private suspend fun updateUserState(courseId: String, change: (CourseUserStateEntity) -> CourseUserStateEntity) {
        val current = progress.getUserState(courseId) ?: CourseUserStateEntity(courseId)
        progress.upsertUserState(change(current))
    }

    /** Removes a course. Learning history is removed too, because the user asked for it explicitly. */
    suspend fun deleteCourse(courseId: String) {
        db.withTransaction {
            val ids = flashcards.idsForCourse(courseId)
            flashcards.deleteLogs(ids)
            flashcards.deleteStates(ids)
            flashcards.deleteByIds(ids)
            progress.deleteProgressForCourse(courseId)
            progress.deleteAttemptsForCourse(courseId)
            progress.deleteReflectionsForCourse(courseId)
            progress.deleteBookmarksForCourse(courseId)
            progress.deleteUserState(courseId)
            content.deleteCourse(courseId)
        }
        files.deleteCourse(courseId)
    }

    fun assetFile(courseId: String, path: String) = files.asset(courseId, path)
}

// ---------------- Study (lessons, attempts) ----------------

enum class Outcome { CORRECT, PARTIAL, INCORRECT }

data class LessonContent(
    val course: CourseEntity,
    val lesson: LessonEntity,
    val cards: List<Card>,
    val progress: LessonProgressEntity?,
    val attempts: List<QuestionAttemptEntity>,
    val reflections: Map<String, String>,
    val bookmarks: Set<String>,
    val nextLesson: LessonEntity?,
)

class StudyRepository(
    private val db: MnemosyneDatabase,
    private val scheduler: () -> SpacedRepetitionScheduler,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val content = db.contentDao()
    private val progress = db.progressDao()
    private val flashcards = db.flashcardDao()

    suspend fun loadLesson(courseId: String, lessonId: String): LessonContent? {
        val course = content.getCourse(courseId) ?: return null
        val lesson = content.getLesson(courseId, lessonId) ?: return null
        val cards = content.getCards(courseId, lessonId).map { CourseMapping.decodeCard(it.json) }
        val lessons = content.getLessons(courseId)
        val bookmarks = progress.allBookmarks().filter { it.courseId == courseId }.map { it.cardId }.toSet()
        return LessonContent(
            course = course, lesson = lesson, cards = cards,
            progress = progress.getLessonProgress(courseId, lessonId),
            attempts = progress.attemptsForLesson(courseId, lessonId),
            reflections = progress.reflectionsForLesson(courseId, lessonId).associate { it.cardId to it.text },
            bookmarks = bookmarks,
            nextLesson = lessons.firstOrNull { it.position == lesson.position + 1 },
        )
    }

    suspend fun savePosition(courseId: String, lessonId: String, cardId: String?, index: Int) {
        val now = clock()
        val current = progress.getLessonProgress(courseId, lessonId)
        progress.upsertLessonProgress(
            current?.copy(lastCardId = cardId, lastCardIndex = index, updatedAt = now)
                ?: LessonProgressEntity(courseId, lessonId, cardId, index, now, null, 0, null, now),
        )
    }

    /**
     * Marks the lesson complete and introduces its flashcards into spaced review. Flashcards
     * enter review only after the related lesson has been studied: reviewing material never
     * studied is not retrieval practice.
     */
    suspend fun completeLesson(courseId: String, lessonId: String): Int {
        val now = clock()
        return db.withTransaction {
            val current = progress.getLessonProgress(courseId, lessonId)
            progress.upsertLessonProgress(
                (current ?: LessonProgressEntity(courseId, lessonId, null, 0, now, null, 0, null, now)).let {
                    it.copy(completedAt = now, timesCompleted = it.timesCompleted + 1, updatedAt = now, lastCardIndex = 0, lastCardId = null)
                },
            )
            val ids = flashcards.idsForLessonActivation(courseId, lessonId)
            val existing = flashcards.allStates().map { it.flashcardId }.toSet()
            val fresh = ids.filter { it !in existing }
            val initial = scheduler().newState(Instant.ofEpochMilli(now))
            flashcards.insertStatesIfAbsent(fresh.map { it.toStateEntity(initial) })
            fresh.size
        }
    }

    /**
     * After a course update, introduces imported flashcards that are new but belong to
     * lessons the learner had already completed (they would otherwise never enter review).
     */
    suspend fun activateFlashcardsOfCompletedLessons(courseId: String): Int {
        val now = clock()
        return db.withTransaction {
            val completed = progress.allLessonProgress().filter { it.courseId == courseId && it.completedAt != null }
            val ids = completed.flatMap { flashcards.idsForLessonActivation(courseId, it.lessonId) }.toSet()
            val existing = flashcards.allStates().map { it.flashcardId }.toSet()
            val fresh = ids.filter { it !in existing }
            val initial = scheduler().newState(Instant.ofEpochMilli(now))
            flashcards.insertStatesIfAbsent(fresh.map { it.toStateEntity(initial) })
            fresh.size
        }
    }

    suspend fun rateUnderstanding(courseId: String, lessonId: String, value: Int) {
        val current = progress.getLessonProgress(courseId, lessonId) ?: return
        progress.upsertLessonProgress(current.copy(understanding = value.coerceIn(1, 4), updatedAt = clock()))
    }

    suspend fun recordAttempt(
        courseId: String, lessonId: String, card: Card, type: String, purpose: QuestionPurpose,
        outcome: Outcome, selfAssessed: Boolean, confidence: Int?, response: String?,
    ) {
        progress.insertAttempt(
            QuestionAttemptEntity(
                courseId = courseId, lessonId = lessonId, cardId = card.id, questionType = type,
                purpose = purpose.name, outcome = outcome.name, selfAssessed = selfAssessed,
                confidence = confidence, concepts = card.concepts.joinToString("\n"),
                response = response?.take(10_000), attemptedAt = clock(),
            ),
        )
    }

    suspend fun saveReflection(courseId: String, lessonId: String, cardId: String, text: String) =
        progress.upsertReflection(ReflectionEntity(courseId, cardId, lessonId, text.take(20_000), clock()))

    suspend fun setBookmark(courseId: String, lessonId: String, cardId: String, on: Boolean) =
        if (on) progress.upsertBookmark(BookmarkEntity(courseId, cardId, lessonId, clock()))
        else progress.deleteBookmark(courseId, cardId)

    fun latestProgress() = progress.observeLatestProgress()
}

internal fun String.toStateEntity(state: SrsState) = SrsStateEntity(
    flashcardId = this, phase = state.phase.name, step = state.step, stability = state.stability,
    difficulty = state.difficulty, due = state.due.toEpochMilli(), lastReview = state.lastReview?.toEpochMilli(),
    reps = state.reps, lapses = state.lapses,
)

internal fun FlashcardWithState.toSrsState(): SrsState? {
    val p = phase ?: return null
    return SrsState(
        phase = Phase.valueOf(p), step = step, stability = stability, difficulty = difficulty,
        due = Instant.ofEpochMilli(due ?: 0), lastReview = lastReview?.let(Instant::ofEpochMilli),
        reps = reps ?: 0, lapses = lapses ?: 0,
    )
}

// ---------------- Flashcards ----------------

class FlashcardRepository(
    private val db: MnemosyneDatabase,
    private val scheduler: () -> SpacedRepetitionScheduler,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.flashcardDao()

    fun all(): Flow<List<FlashcardWithState>> = dao.observeAll()
    fun dueCount(now: Long = clock()) = dao.observeDueCount(now)
    fun nextDue() = dao.observeNextDue()
    fun dueTimes() = dao.observeDueTimes()

    /** Due cards, shuffled across courses (interleaving), oldest overdue first within a cap. */
    suspend fun dueQueue(limit: Int = 100): List<FlashcardWithState> =
        dao.due(clock()).sortedBy { it.due }.take(limit).shuffled()

    suspend fun get(id: String) = dao.get(id)

    /** Creates or edits a learner flashcard; new ones enter review immediately. */
    suspend fun save(
        id: String?, front: String, back: String, explanation: String?,
        courseId: String?, lessonId: String?, sourceCardId: String?,
    ): String {
        val now = clock()
        val existing = id?.let { dao.get(it) }
        val entity = existing?.copy(front = front.trim(), back = back.trim(), explanation = explanation?.trim()?.ifEmpty { null }, updatedAt = now)
            ?: FlashcardEntity(
                id = "user/${UUID.randomUUID()}", courseId = courseId,
                origin = if (sourceCardId != null) "FROM_CARD" else "USER",
                front = front.trim(), back = back.trim(), explanation = explanation?.trim()?.ifEmpty { null },
                lessonId = lessonId, sourceCardId = sourceCardId, createdAt = now, updatedAt = now,
            )
        db.withTransaction {
            dao.upsert(entity)
            if (existing == null) dao.insertStatesIfAbsent(listOf(entity.id.toStateEntity(scheduler().newState(Instant.ofEpochMilli(now)))))
        }
        return entity.id
    }

    suspend fun delete(id: String) = db.withTransaction {
        dao.deleteLogs(listOf(id))
        dao.deleteStates(listOf(id))
        dao.deleteByIds(listOf(id))
    }

    suspend fun setSuspended(id: String, suspended: Boolean) {
        dao.get(id)?.let { dao.upsert(it.copy(suspended = suspended, updatedAt = clock())) }
    }

    /** Adds a not-yet-introduced flashcard to review now. */
    suspend fun introduce(id: String) {
        dao.insertStatesIfAbsent(listOf(id.toStateEntity(scheduler().newState(Instant.ofEpochMilli(clock())))))
    }

    fun preview(card: FlashcardWithState): Map<Rating, Instant> {
        val state = card.toSrsState() ?: return emptyMap()
        return scheduler().preview(state, Instant.ofEpochMilli(clock()))
    }

    suspend fun review(card: FlashcardWithState, rating: Rating, durationMs: Long?): SrsState? {
        val state = card.toSrsState() ?: return null
        val now = Instant.ofEpochMilli(clock())
        val next = scheduler().review(state, rating, now)
        dao.recordReview(
            card.id.toStateEntity(next),
            ReviewLogEntity(
                flashcardId = card.id, rating = rating.value, phaseBefore = state.phase.name,
                reviewedAt = now.toEpochMilli(), durationMs = durationMs, nextDue = next.due.toEpochMilli(),
            ),
        )
        return next
    }
}
