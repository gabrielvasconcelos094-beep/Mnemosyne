package app.mnemosyne.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/*
 * Two families of tables, deliberately separated (ADR-0004):
 *
 *  CONTENT  — courses, modules, lessons, cards, imported flashcards. Replaced wholesale when a
 *             course is re-imported. Keyed by the stable identifiers authored in the package.
 *  LEARNER  — progress, attempts, reflections, bookmarks, SRS state, review logs, user
 *             flashcards. Never touched by an import; they reference content by identifier,
 *             not by foreign key, so a content update cannot cascade-delete learning history.
 */

// ---------- Content ----------

@Entity(tableName = "courses")
data class CourseEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subtitle: String?,
    val description: String,
    val authors: String,
    val producedWith: String?,
    val discipline: String?,
    val category: String?,
    val depth: String,
    val language: String,
    val estimatedMinutes: Int?,
    val contentVersion: String,
    val formatVersion: String,
    val objectivesJson: String,
    val prerequisitesJson: String,
    val tagsJson: String,
    val sourcesJson: String,
    val coverTone: String?,
    val coverImage: String?,
    val moduleCount: Int,
    val lessonCount: Int,
    val cardCount: Int,
    val questionCount: Int,
    val importedAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "modules",
    primaryKeys = ["courseId", "id"],
    foreignKeys = [ForeignKey(entity = CourseEntity::class, parentColumns = ["id"], childColumns = ["courseId"], onDelete = ForeignKey.CASCADE)],
)
data class ModuleEntity(
    val courseId: String,
    val id: String,
    val position: Int,
    val title: String,
    val summary: String?,
)

@Entity(
    tableName = "lessons",
    primaryKeys = ["courseId", "id"],
    indices = [Index("courseId", "position")],
    foreignKeys = [ForeignKey(entity = CourseEntity::class, parentColumns = ["id"], childColumns = ["courseId"], onDelete = ForeignKey.CASCADE)],
)
data class LessonEntity(
    val courseId: String,
    val id: String,
    val moduleId: String,
    /** Position in the whole course, used for "next lesson". */
    val position: Int,
    val title: String,
    val summary: String?,
    val estimatedMinutes: Int?,
    val objectivesJson: String,
    val cardCount: Int,
    val questionCount: Int,
)

@Entity(
    tableName = "cards",
    primaryKeys = ["courseId", "id"],
    indices = [Index("courseId", "lessonId", "position")],
    foreignKeys = [ForeignKey(entity = CourseEntity::class, parentColumns = ["id"], childColumns = ["courseId"], onDelete = ForeignKey.CASCADE)],
)
data class CardEntity(
    val courseId: String,
    val id: String,
    val lessonId: String,
    val position: Int,
    val type: String,
    /** The card as authored, re-encoded from the validated model. */
    val json: String,
    /** Plain text used by the global search. */
    val searchText: String,
)

// ---------- Learner data ----------

@Entity(tableName = "course_user_state")
@Serializable
data class CourseUserStateEntity(
    @PrimaryKey val courseId: String,
    val favorite: Boolean = false,
    /** User-chosen category, overriding the package category. */
    val customCategory: String? = null,
    val lastOpenedAt: Long? = null,
    val lastLessonId: String? = null,
)

@Entity(tableName = "user_categories")
@Serializable
data class UserCategoryEntity(
    @PrimaryKey val name: String,
    val createdAt: Long,
)

@Entity(tableName = "lesson_progress", primaryKeys = ["courseId", "lessonId"])
@Serializable
data class LessonProgressEntity(
    val courseId: String,
    val lessonId: String,
    val lastCardId: String?,
    val lastCardIndex: Int,
    val startedAt: Long,
    val completedAt: Long?,
    val timesCompleted: Int,
    /** Self-rated understanding at the end of the lesson, 1..4 (metacognition). */
    val understanding: Int?,
    val updatedAt: Long,
)

@Entity(tableName = "question_attempts", indices = [Index("courseId", "lessonId"), Index("cardId")])
@Serializable
data class QuestionAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: String,
    val lessonId: String,
    val cardId: String,
    val questionType: String,
    val purpose: String,
    /** CORRECT, PARTIAL or INCORRECT. */
    val outcome: String,
    /** True when the learner judged their own answer (free recall). */
    val selfAssessed: Boolean,
    /** Confidence declared before feedback: 1 guess, 2 unsure, 3 confident. */
    val confidence: Int?,
    /** Concept tags, separated by '\n'. */
    val concepts: String,
    val response: String?,
    val attemptedAt: Long,
)

@Entity(tableName = "reflections", primaryKeys = ["courseId", "cardId"])
@Serializable
data class ReflectionEntity(
    val courseId: String,
    val cardId: String,
    val lessonId: String,
    val text: String,
    val updatedAt: Long,
)

@Entity(tableName = "bookmarks", primaryKeys = ["courseId", "cardId"])
@Serializable
data class BookmarkEntity(
    val courseId: String,
    val cardId: String,
    val lessonId: String,
    val createdAt: Long,
)

@Entity(tableName = "flashcards", indices = [Index("courseId"), Index("courseId", "lessonId")])
@Serializable
data class FlashcardEntity(
    /** Imported: "<courseId>/<flashcardId>". User-made: "user/<uuid>". */
    @PrimaryKey val id: String,
    val courseId: String?,
    /** IMPORTED, USER or FROM_CARD. */
    val origin: String,
    val front: String,
    val back: String,
    val explanation: String?,
    val lessonId: String?,
    /** For FROM_CARD: the lesson card it was derived from. */
    val sourceCardId: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val suspended: Boolean = false,
)

/** Scheduling state of a flashcard that has entered review. Absent = not introduced yet. */
@Entity(tableName = "srs_state", indices = [Index("due")])
@Serializable
data class SrsStateEntity(
    @PrimaryKey val flashcardId: String,
    /** LEARNING, REVIEW or RELEARNING (FSRS states). */
    val phase: String,
    val step: Int?,
    val stability: Double?,
    val difficulty: Double?,
    val due: Long,
    val lastReview: Long?,
    val reps: Int,
    val lapses: Int,
)

@Entity(tableName = "review_logs", indices = [Index("flashcardId"), Index("reviewedAt")])
@Serializable
data class ReviewLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val flashcardId: String,
    /** 1 again, 2 hard, 3 good, 4 easy. */
    val rating: Int,
    val phaseBefore: String,
    val reviewedAt: Long,
    val durationMs: Long?,
    val nextDue: Long,
)
