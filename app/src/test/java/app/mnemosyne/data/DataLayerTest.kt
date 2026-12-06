package app.mnemosyne.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.mnemosyne.coursepackage.model.QuestionPurpose
import app.mnemosyne.data.db.MnemosyneDatabase
import app.mnemosyne.srs.FsrsSpacedRepetition
import app.mnemosyne.srs.Rating
import android.content.Context
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(AndroidJUnit4::class)
class DataLayerTest {
    private lateinit var db: MnemosyneDatabase
    private lateinit var files: CourseFiles
    private lateinit var importer: CourseImporter
    private lateinit var study: StudyRepository
    private lateinit var flashcards: FlashcardRepository
    private lateinit var library: LibraryRepository
    private var now = 1_800_000_000_000L
    private val scheduler = FsrsSpacedRepetition(enableFuzzing = false)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MnemosyneDatabase::class.java).allowMainThreadQueries().build()
        val root = File(context.cacheDir, "test-${System.nanoTime()}")
        files = CourseFiles(File(root, "files"), File(root, "cache"))
        importer = CourseImporter(db, files, clock = { now })
        study = StudyRepository(db, { scheduler }, clock = { now })
        flashcards = FlashcardRepository(db, { scheduler }, clock = { now })
        library = LibraryRepository(db, files, clock = { now })
    }

    @After
    fun tearDown() = db.close()

    private fun course(version: String, extraCard: String = "", flashcards: String = FLASHCARDS) = """
        {"format":"mnemosyne-course","formatVersion":"1.0","id":"test.course","version":"$version",
         "title":"Curso","description":"D","depth":"intermediate","objectives":["o"],
         "modules":[{"id":"m1","title":"M","lessons":[
            {"id":"l1","title":"Aula 1","cards":[
               {"id":"c1","type":"content","title":"Conceito","concepts":["memória"],"blocks":[{"type":"paragraph","text":"Texto sobre recuperação."}]},
               {"id":"q1","type":"single_choice","prompt":"P?","purpose":"transfer","concepts":["memória"],"explanation":"E",
                "options":[{"id":"a","text":"A","correct":true},{"id":"b","text":"B"}]}$extraCard
            ]},
            {"id":"l2","title":"Aula 2","cards":[{"id":"c9","type":"content","title":"Outra"}]}
         ]}],
         "flashcards": $flashcards
        }
    """.trimIndent()

    private suspend fun import(json: String) = importer.import { ByteArrayInputStream(json.toByteArray()) }

    @Test
    fun importsCourseAndRejectsInvalidPackages() = runTest {
        val ok = import(course("1.0.0"))
        assertTrue(ok.toString(), ok is ImportOutcome.Imported)
        val summary = library.courses().first().single()
        assertEquals(2, summary.lessonCount)
        assertEquals(1, db.contentDao().searchCards("recupera").size)

        val bad = import("""{"format":"mnemosyne-course","formatVersion":"1.0"}""")
        assertTrue(bad is ImportOutcome.Rejected)
        assertEquals(1, library.courses().first().size)
    }

    @Test
    fun importingAnOlderVersionWarns() = runTest {
        import(course("1.10.0"))
        val older = import(course("1.9.2")) as ImportOutcome.Imported
        assertEquals("1.10.0", older.updatedFrom)
        assertTrue(older.warnings.any { it.code == "course.version_older" })
        val same = import(course("1.9.2")) as ImportOutcome.Imported
        assertTrue(same.warnings.none { it.code == "course.version_older" })
        assertEquals(null, compareVersions("1.0-beta", "x.y"))
        assertEquals(0, compareVersions("1.0", "1.0.0"))
    }

    @Test
    fun updatingContentPreservesLearningHistory() = runTest {
        import(course("1.0.0"))
        val lesson = study.loadLesson("test.course", "l1")!!
        study.savePosition("test.course", "l1", "q1", 1)
        study.recordAttempt("test.course", "l1", lesson.cards[1], "single_choice", QuestionPurpose.TRANSFER, Outcome.CORRECT, false, 3, "a")
        study.setBookmark("test.course", "l1", "c1", true)
        library.setFavorite("test.course", true)
        assertEquals(2, study.completeLesson("test.course", "l1")) // f1 (lesson l1) + f3 (no lesson)

        val card = flashcards.dueQueue().first { it.id == "test.course/f1" }
        now += 1000
        flashcards.review(card, Rating.GOOD, 1200)

        // New version: one more card, flashcard f3 removed.
        val updated = import(course("1.1.0", extraCard = """,{"id":"c2","type":"content","title":"Nova"}""", flashcards = FLASHCARDS_V2))
        assertTrue(updated is ImportOutcome.Imported)
        assertEquals("1.0.0", (updated as ImportOutcome.Imported).updatedFrom)

        val reloaded = study.loadLesson("test.course", "l1")!!
        assertEquals(3, reloaded.cards.size)
        assertEquals(1, reloaded.attempts.size)
        assertNotNull(reloaded.progress!!.completedAt)
        assertTrue("c1" in reloaded.bookmarks)
        assertTrue(library.courses().first().single().favorite)
        val f1 = db.flashcardDao().getState("test.course/f1")!!
        assertEquals(1, f1.reps)
        assertEquals("Frente nova", db.flashcardDao().get("test.course/f1")!!.front)
        assertNull(db.flashcardDao().get("test.course/f3"))
        assertNull(db.flashcardDao().getState("test.course/f3"))
        // f2 belongs to lesson l2, not completed yet: not introduced.
        assertNull(db.flashcardDao().getState("test.course/f2"))

        // A later version adds f4 to the completed lesson l1: it enters review on import.
        import(course("1.2.0", flashcards = FLASHCARDS_V2.replace("]", F4_ON_L1)))
        assertEquals(1, study.activateFlashcardsOfCompletedLessons("test.course"))
        assertNotNull(db.flashcardDao().getState("test.course/f4"))
        assertNull(db.flashcardDao().getState("test.course/f2"))
        assertEquals(1, db.flashcardDao().getState("test.course/f1")!!.reps)
    }

    @Test
    fun userFlashcardsEnterReviewImmediatelyAndBackupRoundTrips() = runTest {
        import(course("1.0.0"))
        val id = flashcards.save(null, "Frente", "Verso", null, "test.course", "l1", "c1")
        assertEquals(1, flashcards.dueQueue().size)
        study.completeLesson("test.course", "l1")

        val backup = BackupManager(db, files, importer, clock = { now })
        val out = ByteArrayOutputStream()
        backup.export(out)

        library.deleteCourse("test.course")
        flashcards.delete(id)
        assertTrue(library.courses().first().isEmpty())

        val restored = backup.restore(ByteArrayInputStream(out.toByteArray()))
        assertEquals(RestoreOutcome.Restored(1, emptyList()), restored)
        assertEquals(1, library.courses().first().size)
        assertNotNull(db.flashcardDao().get(id))
        assertNotNull(study.loadLesson("test.course", "l1")!!.progress?.completedAt)
        assertEquals(3, flashcards.dueQueue().size)
    }

    @Test
    fun statsComputeAccuracyPerPurposeAndCalibration() = runTest {
        import(course("1.0.0"))
        val lesson = study.loadLesson("test.course", "l1")!!
        val q = lesson.cards[1]
        study.recordAttempt("test.course", "l1", q, "single_choice", QuestionPurpose.TRANSFER, Outcome.INCORRECT, false, 3, null)
        study.recordAttempt("test.course", "l1", q, "single_choice", QuestionPurpose.TRANSFER, Outcome.CORRECT, false, 1, null)
        study.recordAttempt("test.course", "l1", q, "free_recall", QuestionPurpose.RECALL, Outcome.PARTIAL, true, null, null)
        study.completeLesson("test.course", "l1")
        study.rateUnderstanding("test.course", "l1", 4)

        val stats = StatsRepository(db, clock = { now }).compute()
        assertEquals(1, stats.lessonsCompleted)
        assertEquals(1, stats.coursesStarted)
        assertEquals(0, stats.coursesCompleted)
        assertEquals(0.5, stats.byPurpose.first { it.purpose == "TRANSFER" }.score.rate!!, 1e-9)
        assertEquals(0.5, stats.byPurpose.first { it.purpose == "RECALL" }.score.rate!!, 1e-9)
        assertEquals(1, stats.confidentErrors)
        assertEquals(0.0, stats.calibration.first { it.confidence == 3 }.score.rate!!, 1e-9)
        assertEquals(4, stats.lessonCalibration.single().understanding)
        assertEquals("memória", stats.difficultConcepts.single().concept)
        assertEquals(2, stats.dueNow)
    }

    companion object {
        const val FLASHCARDS = """[{"id":"f1","front":"F1","back":"B1","lessonId":"l1"},
            {"id":"f2","front":"F2","back":"B2","lessonId":"l2"},{"id":"f3","front":"F3","back":"B3"}]"""
        const val F4_ON_L1 = """,{"id":"f4","front":"F4","back":"B4","lessonId":"l1"}]"""
        const val FLASHCARDS_V2 = """[{"id":"f1","front":"Frente nova","back":"B1","lessonId":"l1"},
            {"id":"f2","front":"F2","back":"B2","lessonId":"l2"}]"""
    }
}
