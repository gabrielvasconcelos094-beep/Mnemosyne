package app.mnemosyne.data

import androidx.room.withTransaction
import app.mnemosyne.coursepackage.security.JsonDepth
import app.mnemosyne.coursepackage.security.SafePaths
import app.mnemosyne.data.db.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Learner data as stored in a backup. Content is restored from the original packages. */
@Serializable
data class LearnerData(
    val backupVersion: Int = 1,
    val createdAt: Long,
    val userStates: List<CourseUserStateEntity>,
    val userCategories: List<UserCategoryEntity>,
    val lessonProgress: List<LessonProgressEntity>,
    val attempts: List<QuestionAttemptEntity>,
    val reflections: List<ReflectionEntity>,
    val bookmarks: List<BookmarkEntity>,
    val flashcards: List<FlashcardEntity>,
    val srsStates: List<SrsStateEntity>,
    val reviewLogs: List<ReviewLogEntity>,
)

sealed interface RestoreOutcome {
    data class Restored(val courses: Int, val failedPackages: List<String>) : RestoreOutcome
    data class Failed(val reason: String) : RestoreOutcome
}

/**
 * Manual, local backups: a ZIP holding `learner-data.json` and the original course packages.
 * No cloud, no account. A backup file is treated as untrusted input when restored.
 */
class BackupManager(
    private val db: MnemosyneDatabase,
    private val files: CourseFiles,
    private val importer: CourseImporter,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val progress = db.progressDao()
    private val flash = db.flashcardDao()

    companion object {
        const val DATA_ENTRY = "learner-data.json"
        const val PACKAGES_DIR = "packages/"
        private const val MAX_DATA_BYTES = 64L * 1024 * 1024
        private const val MAX_PACKAGE_BYTES = 200L * 1024 * 1024
        private const val MAX_ENTRIES = 500
    }

    suspend fun export(out: OutputStream) = withContext(Dispatchers.IO) {
        val data = LearnerData(
            createdAt = clock(),
            userStates = progress.allUserStates(),
            userCategories = progress.allUserCategories(),
            lessonProgress = progress.allLessonProgress(),
            attempts = progress.allAttempts(),
            reflections = progress.allReflections(),
            bookmarks = progress.allBookmarks(),
            flashcards = flash.all(),
            srsStates = flash.allStates(),
            reviewLogs = flash.allLogs(),
        )
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(DATA_ENTRY))
            zip.write(json.encodeToString(LearnerData.serializer(), data).toByteArray())
            zip.closeEntry()
            for (pkg in files.allPackages()) {
                zip.putNextEntry(ZipEntry(PACKAGES_DIR + pkg.name))
                pkg.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    /** Replaces all learner data with the backup's, after re-importing its course packages. */
    suspend fun restore(input: InputStream): RestoreOutcome = withContext(Dispatchers.IO) {
        var data: LearnerData? = null
        val packages = mutableListOf<Pair<String, ByteArray>>()
        try {
            ZipInputStream(input).use { zip ->
                var count = 0
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (++count > MAX_ENTRIES) return@withContext RestoreOutcome.Failed("Backup com arquivos demais.")
                    val name = SafePaths.normalize(entry.name) ?: return@withContext RestoreOutcome.Failed("Backup com caminho inválido.")
                    when {
                        entry.isDirectory -> Unit
                        name == DATA_ENTRY -> {
                            val text = readBounded(zip, MAX_DATA_BYTES)?.toString(Charsets.UTF_8)
                                ?: return@withContext RestoreOutcome.Failed("Dados do backup grandes demais.")
                            if (JsonDepth.maxDepth(text) > 32) return@withContext RestoreOutcome.Failed("Dados do backup malformados.")
                            data = json.decodeFromString(LearnerData.serializer(), text)
                        }
                        name.startsWith(PACKAGES_DIR) -> {
                            val bytes = readBounded(zip, MAX_PACKAGE_BYTES)
                                ?: return@withContext RestoreOutcome.Failed("Pacote grande demais no backup.")
                            packages += name to bytes
                        }
                    }
                }
            }
        } catch (e: Exception) {
            return@withContext RestoreOutcome.Failed("Não foi possível ler o backup: ${e.message}")
        }
        val learner = data ?: return@withContext RestoreOutcome.Failed("Este arquivo não é um backup do Mnemosyne.")
        if (learner.backupVersion > 1) return@withContext RestoreOutcome.Failed("Backup feito por uma versão mais nova do Mnemosyne.")

        val failed = mutableListOf<String>()
        var restored = 0
        for ((name, bytes) in packages) {
            when (importer.import { ByteArrayInputStream(bytes) }) {
                is ImportOutcome.Imported -> restored++
                is ImportOutcome.Rejected -> failed += name.removePrefix(PACKAGES_DIR)
            }
        }

        db.withTransaction {
            progress.clearUserStates(); progress.clearUserCategories(); progress.clearLessonProgress()
            progress.clearAttempts(); progress.clearReflections(); progress.clearBookmarks()
            flash.clearStates(); flash.clearLogs(); flash.clearLearnerFlashcards()

            progress.upsertUserStates(learner.userStates)
            progress.upsertUserCategories(learner.userCategories)
            progress.upsertLessonProgressList(learner.lessonProgress)
            progress.insertAttempts(learner.attempts.map { it.copy(id = 0) })
            progress.upsertReflections(learner.reflections)
            progress.upsertBookmarks(learner.bookmarks)
            // Imported flashcards come from the packages; only learner-made ones are restored.
            val existing = flash.all().map { it.id }.toSet()
            flash.upsertAll(learner.flashcards.filter { it.origin != "IMPORTED" || it.id in existing })
            val known = flash.all().map { it.id }.toSet()
            flash.upsertStates(learner.srsStates.filter { it.flashcardId in known })
            flash.insertLogs(learner.reviewLogs.map { it.copy(id = 0) })
        }
        RestoreOutcome.Restored(restored, failed)
    }

    private fun readBounded(input: InputStream, max: Long): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) return out.toByteArray()
            total += n
            if (total > max) return null
            out.write(buf, 0, n)
        }
    }

    fun suggestedFileName(): String {
        val date = java.time.LocalDate.now().toString()
        return "mnemosyne-backup-$date.zip"
    }
}
