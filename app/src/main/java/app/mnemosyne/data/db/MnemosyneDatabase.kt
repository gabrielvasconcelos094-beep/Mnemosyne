package app.mnemosyne.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CourseEntity::class, ModuleEntity::class, LessonEntity::class, CardEntity::class,
        CourseUserStateEntity::class, UserCategoryEntity::class, LessonProgressEntity::class,
        QuestionAttemptEntity::class, ReflectionEntity::class, BookmarkEntity::class,
        FlashcardEntity::class, SrsStateEntity::class, ReviewLogEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class MnemosyneDatabase : RoomDatabase() {
    abstract fun contentDao(): ContentDao
    abstract fun progressDao(): ProgressDao
    abstract fun flashcardDao(): FlashcardDao

    companion object {
        fun create(context: Context): MnemosyneDatabase =
            Room.databaseBuilder(context, MnemosyneDatabase::class.java, "mnemosyne.db")
                // No destructive migration: learner data must never be dropped silently.
                .build()
    }
}
