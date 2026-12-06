package app.mnemosyne.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Course with the learner's state and aggregated progress, for lists. */
data class CourseSummaryRow(
    val id: String,
    val title: String,
    val subtitle: String?,
    val authors: String,
    val category: String?,
    val customCategory: String?,
    val depth: String,
    val estimatedMinutes: Int?,
    val coverTone: String?,
    val coverImage: String?,
    val moduleCount: Int,
    val lessonCount: Int,
    val favorite: Boolean,
    val lastOpenedAt: Long?,
    val completedLessons: Int,
    val startedLessons: Int,
    val importedAt: Long,
)

data class CardSearchRow(
    val courseId: String,
    val courseTitle: String,
    val lessonId: String,
    val lessonTitle: String,
    val cardId: String,
    val position: Int,
    val searchText: String,
)

@Dao
interface ContentDao {
    @Query(
        """
        SELECT c.id, c.title, c.subtitle, c.authors, c.category, u.customCategory, c.depth,
               c.estimatedMinutes, c.coverTone, c.coverImage, c.moduleCount, c.lessonCount,
               COALESCE(u.favorite, 0) AS favorite, u.lastOpenedAt, c.importedAt,
               (SELECT COUNT(*) FROM lesson_progress p JOIN lessons l ON l.courseId = p.courseId AND l.id = p.lessonId
                 WHERE p.courseId = c.id AND p.completedAt IS NOT NULL) AS completedLessons,
               (SELECT COUNT(*) FROM lesson_progress p JOIN lessons l ON l.courseId = p.courseId AND l.id = p.lessonId
                 WHERE p.courseId = c.id) AS startedLessons
        FROM courses c LEFT JOIN course_user_state u ON u.courseId = c.id
        ORDER BY COALESCE(u.lastOpenedAt, c.importedAt) DESC
        """,
    )
    fun observeCourseSummaries(): Flow<List<CourseSummaryRow>>

    @Query("SELECT * FROM courses WHERE id = :id")
    fun observeCourse(id: String): Flow<CourseEntity?>

    @Query("SELECT * FROM courses WHERE id = :id")
    suspend fun getCourse(id: String): CourseEntity?

    @Query("SELECT * FROM modules WHERE courseId = :courseId ORDER BY position")
    fun observeModules(courseId: String): Flow<List<ModuleEntity>>

    @Query("SELECT * FROM lessons WHERE courseId = :courseId ORDER BY position")
    fun observeLessons(courseId: String): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lessons WHERE courseId = :courseId ORDER BY position")
    suspend fun getLessons(courseId: String): List<LessonEntity>

    @Query("SELECT * FROM lessons WHERE courseId = :courseId AND id = :lessonId")
    suspend fun getLesson(courseId: String, lessonId: String): LessonEntity?

    @Query("SELECT * FROM cards WHERE courseId = :courseId AND lessonId = :lessonId ORDER BY position")
    suspend fun getCards(courseId: String, lessonId: String): List<CardEntity>

    @Query("SELECT * FROM cards WHERE courseId = :courseId AND id = :cardId")
    suspend fun getCard(courseId: String, cardId: String): CardEntity?

    @Query(
        """
        SELECT k.courseId, c.title AS courseTitle, k.lessonId, l.title AS lessonTitle, k.id AS cardId,
               k.position, k.searchText
        FROM cards k JOIN courses c ON c.id = k.courseId
        JOIN lessons l ON l.courseId = k.courseId AND l.id = k.lessonId
        WHERE k.searchText LIKE '%' || :query || '%' ESCAPE '\'
        ORDER BY c.title, l.position, k.position
        LIMIT :limit
        """,
    )
    suspend fun searchCards(query: String, limit: Int = 50): List<CardSearchRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourse(course: CourseEntity)

    @Insert
    suspend fun insertModules(modules: List<ModuleEntity>)

    @Insert
    suspend fun insertLessons(lessons: List<LessonEntity>)

    @Insert
    suspend fun insertCards(cards: List<CardEntity>)

    @Query("DELETE FROM modules WHERE courseId = :courseId")
    suspend fun deleteModules(courseId: String)

    @Query("DELETE FROM lessons WHERE courseId = :courseId")
    suspend fun deleteLessons(courseId: String)

    @Query("DELETE FROM cards WHERE courseId = :courseId")
    suspend fun deleteCards(courseId: String)

    @Query("DELETE FROM courses WHERE id = :courseId")
    suspend fun deleteCourse(courseId: String)

    /** Replaces the content of a course without touching any learner table. */
    @Transaction
    suspend fun replaceCourseContent(
        course: CourseEntity,
        modules: List<ModuleEntity>,
        lessons: List<LessonEntity>,
        cards: List<CardEntity>,
    ) {
        deleteCards(course.id)
        deleteLessons(course.id)
        deleteModules(course.id)
        // REPLACE on the course row would cascade-delete children; they are already gone.
        insertCourse(course)
        insertModules(modules)
        insertLessons(lessons)
        insertCards(cards)
    }
}

@Dao
interface ProgressDao {
    @Query("SELECT * FROM course_user_state WHERE courseId = :courseId")
    fun observeUserState(courseId: String): Flow<CourseUserStateEntity?>

    @Query("SELECT * FROM course_user_state WHERE courseId = :courseId")
    suspend fun getUserState(courseId: String): CourseUserStateEntity?

    @Upsert
    suspend fun upsertUserState(state: CourseUserStateEntity)

    @Query("SELECT * FROM course_user_state")
    suspend fun allUserStates(): List<CourseUserStateEntity>

    @Query("SELECT * FROM user_categories ORDER BY name")
    fun observeUserCategories(): Flow<List<UserCategoryEntity>>

    @Upsert
    suspend fun upsertUserCategory(category: UserCategoryEntity)

    @Query("SELECT * FROM user_categories")
    suspend fun allUserCategories(): List<UserCategoryEntity>

    @Query("SELECT * FROM lesson_progress WHERE courseId = :courseId")
    fun observeLessonProgress(courseId: String): Flow<List<LessonProgressEntity>>

    @Query("SELECT * FROM lesson_progress WHERE courseId = :courseId AND lessonId = :lessonId")
    suspend fun getLessonProgress(courseId: String, lessonId: String): LessonProgressEntity?

    @Query("SELECT * FROM lesson_progress")
    suspend fun allLessonProgress(): List<LessonProgressEntity>

    /** Most recently touched lesson that is not complete, among lessons that still exist. */
    @Query(
        """
        SELECT p.* FROM lesson_progress p JOIN lessons l ON l.courseId = p.courseId AND l.id = p.lessonId
        ORDER BY p.updatedAt DESC LIMIT 1
        """,
    )
    fun observeLatestProgress(): Flow<LessonProgressEntity?>

    @Upsert
    suspend fun upsertLessonProgress(progress: LessonProgressEntity)

    @Insert
    suspend fun insertAttempt(attempt: QuestionAttemptEntity): Long

    @Query("SELECT * FROM question_attempts WHERE courseId = :courseId AND lessonId = :lessonId ORDER BY attemptedAt")
    suspend fun attemptsForLesson(courseId: String, lessonId: String): List<QuestionAttemptEntity>

    @Query("SELECT * FROM question_attempts ORDER BY attemptedAt")
    fun observeAllAttempts(): Flow<List<QuestionAttemptEntity>>

    @Query("SELECT * FROM question_attempts")
    suspend fun allAttempts(): List<QuestionAttemptEntity>

    @Insert
    suspend fun insertAttempts(attempts: List<QuestionAttemptEntity>)

    @Upsert
    suspend fun upsertReflection(reflection: ReflectionEntity)

    @Query("SELECT * FROM reflections WHERE courseId = :courseId AND lessonId = :lessonId")
    suspend fun reflectionsForLesson(courseId: String, lessonId: String): List<ReflectionEntity>

    @Query("SELECT * FROM reflections")
    suspend fun allReflections(): List<ReflectionEntity>

    @Upsert
    suspend fun upsertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE courseId = :courseId AND cardId = :cardId")
    suspend fun deleteBookmark(courseId: String, cardId: String)

    @Query("SELECT * FROM bookmarks WHERE courseId = :courseId ORDER BY createdAt DESC")
    fun observeBookmarks(courseId: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks")
    suspend fun allBookmarks(): List<BookmarkEntity>

    @Query("DELETE FROM lesson_progress WHERE courseId = :courseId")
    suspend fun deleteProgressForCourse(courseId: String)

    @Query("DELETE FROM question_attempts WHERE courseId = :courseId")
    suspend fun deleteAttemptsForCourse(courseId: String)

    @Query("DELETE FROM reflections WHERE courseId = :courseId")
    suspend fun deleteReflectionsForCourse(courseId: String)

    @Query("DELETE FROM bookmarks WHERE courseId = :courseId")
    suspend fun deleteBookmarksForCourse(courseId: String)

    @Query("DELETE FROM course_user_state WHERE courseId = :courseId")
    suspend fun deleteUserState(courseId: String)

    @Upsert suspend fun upsertUserStates(list: List<CourseUserStateEntity>)
    @Upsert suspend fun upsertUserCategories(list: List<UserCategoryEntity>)
    @Upsert suspend fun upsertLessonProgressList(list: List<LessonProgressEntity>)
    @Upsert suspend fun upsertReflections(list: List<ReflectionEntity>)
    @Upsert suspend fun upsertBookmarks(list: List<BookmarkEntity>)

    @Query("DELETE FROM course_user_state") suspend fun clearUserStates()
    @Query("DELETE FROM user_categories") suspend fun clearUserCategories()
    @Query("DELETE FROM lesson_progress") suspend fun clearLessonProgress()
    @Query("DELETE FROM question_attempts") suspend fun clearAttempts()
    @Query("DELETE FROM reflections") suspend fun clearReflections()
    @Query("DELETE FROM bookmarks") suspend fun clearBookmarks()
}

/** Flashcard with its scheduling state (null when not yet introduced). */
data class FlashcardWithState(
    val id: String,
    val courseId: String?,
    val origin: String,
    val front: String,
    val back: String,
    val explanation: String?,
    val lessonId: String?,
    val sourceCardId: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val suspended: Boolean,
    val phase: String?,
    val step: Int?,
    val stability: Double?,
    val difficulty: Double?,
    val due: Long?,
    val lastReview: Long?,
    val reps: Int?,
    val lapses: Int?,
    val courseTitle: String?,
)

@Dao
interface FlashcardDao {
    @Query(
        """
        SELECT f.*, s.phase, s.step, s.stability, s.difficulty, s.due, s.lastReview, s.reps, s.lapses,
               c.title AS courseTitle
        FROM flashcards f LEFT JOIN srs_state s ON s.flashcardId = f.id
        LEFT JOIN courses c ON c.id = f.courseId
        ORDER BY c.title, f.createdAt
        """,
    )
    fun observeAll(): Flow<List<FlashcardWithState>>

    @Query(
        """
        SELECT f.*, s.phase, s.step, s.stability, s.difficulty, s.due, s.lastReview, s.reps, s.lapses,
               c.title AS courseTitle
        FROM flashcards f JOIN srs_state s ON s.flashcardId = f.id
        LEFT JOIN courses c ON c.id = f.courseId
        WHERE f.suspended = 0 AND s.due <= :now
        """,
    )
    suspend fun due(now: Long): List<FlashcardWithState>

    @Query("SELECT COUNT(*) FROM flashcards f JOIN srs_state s ON s.flashcardId = f.id WHERE f.suspended = 0 AND s.due <= :now")
    fun observeDueCount(now: Long): Flow<Int>

    @Query("SELECT MIN(s.due) FROM flashcards f JOIN srs_state s ON s.flashcardId = f.id WHERE f.suspended = 0")
    fun observeNextDue(): Flow<Long?>

    @Query("SELECT s.due FROM flashcards f JOIN srs_state s ON s.flashcardId = f.id WHERE f.suspended = 0")
    fun observeDueTimes(): Flow<List<Long>>

    @Query("SELECT * FROM flashcards WHERE id = :id")
    suspend fun get(id: String): FlashcardEntity?

    @Query("SELECT * FROM flashcards")
    suspend fun all(): List<FlashcardEntity>

    @Query("SELECT * FROM flashcards WHERE courseId = :courseId AND origin = 'IMPORTED'")
    suspend fun importedForCourse(courseId: String): List<FlashcardEntity>

    @Upsert
    suspend fun upsert(flashcard: FlashcardEntity)

    @Upsert
    suspend fun upsertAll(flashcards: List<FlashcardEntity>)

    @Query("DELETE FROM flashcards WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM srs_state WHERE flashcardId IN (:ids)")
    suspend fun deleteStates(ids: List<String>)

    @Query("DELETE FROM review_logs WHERE flashcardId IN (:ids)")
    suspend fun deleteLogs(ids: List<String>)

    @Query("SELECT * FROM srs_state WHERE flashcardId = :id")
    suspend fun getState(id: String): SrsStateEntity?

    @Query("SELECT * FROM srs_state")
    suspend fun allStates(): List<SrsStateEntity>

    @Upsert
    suspend fun upsertState(state: SrsStateEntity)

    @Upsert
    suspend fun upsertStates(states: List<SrsStateEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStatesIfAbsent(states: List<SrsStateEntity>)

    @Insert
    suspend fun insertLog(log: ReviewLogEntity)

    @Insert
    suspend fun insertLogs(logs: List<ReviewLogEntity>)

    @Query("SELECT * FROM review_logs ORDER BY reviewedAt")
    fun observeLogs(): Flow<List<ReviewLogEntity>>

    @Query("SELECT * FROM review_logs")
    suspend fun allLogs(): List<ReviewLogEntity>

    @Query("SELECT id FROM flashcards WHERE courseId = :courseId AND (lessonId = :lessonId OR lessonId IS NULL)")
    suspend fun idsForLessonActivation(courseId: String, lessonId: String): List<String>

    @Query("SELECT id FROM flashcards WHERE courseId = :courseId")
    suspend fun idsForCourse(courseId: String): List<String>

    @Query("DELETE FROM srs_state") suspend fun clearStates()
    @Query("DELETE FROM review_logs") suspend fun clearLogs()
    @Query("DELETE FROM flashcards WHERE origin != 'IMPORTED'") suspend fun clearLearnerFlashcards()

    @Transaction
    suspend fun recordReview(state: SrsStateEntity, log: ReviewLogEntity) {
        upsertState(state)
        insertLog(log)
    }
}
