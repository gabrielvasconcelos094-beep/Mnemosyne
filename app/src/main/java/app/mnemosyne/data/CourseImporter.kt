package app.mnemosyne.data

import app.mnemosyne.coursepackage.Issue
import app.mnemosyne.coursepackage.PackageLimits
import app.mnemosyne.coursepackage.PackageReader
import app.mnemosyne.coursepackage.Severity
import app.mnemosyne.data.db.FlashcardEntity
import app.mnemosyne.data.db.MnemosyneDatabase
import androidx.room.withTransaction
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

sealed interface ImportOutcome {
    data class Imported(
        val courseId: String,
        val title: String,
        val updatedFrom: String?,
        val version: String,
        val warnings: List<Issue>,
    ) : ImportOutcome

    /** [fromClipboard]: nothing course-like was found in pasted text (not a package problem). */
    data class Rejected(val errors: List<Issue>, val warnings: List<Issue>, val fromClipboard: Boolean = false) : ImportOutcome
}

/**
 * Import pipeline: copy (bounded) → read & validate in a staging area → install assets →
 * replace content rows in one transaction. Learner data is never modified here.
 */
class CourseImporter(
    private val db: MnemosyneDatabase,
    private val files: CourseFiles,
    private val limits: PackageLimits = PackageLimits(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val reader = PackageReader(limits)
    private val contentDao = db.contentDao()
    private val flashcardDao = db.flashcardDao()

    suspend fun import(open: () -> InputStream): ImportOutcome = withContext(io) {
        val staging = files.newStagingDir()
        try {
            val copy = File(staging, "package.bin")
            val copied = open().use { input -> copyBounded(input, copy, limits.maxPackageBytes) }
            if (!copied) {
                return@withContext ImportOutcome.Rejected(
                    listOf(Issue(Severity.ERROR, "limit.package_size", "pacote", "O arquivo excede ${limits.maxPackageBytes / (1024 * 1024)} MB.")),
                    emptyList(),
                )
            }
            importStaged(copy, staging)
        } finally {
            staging.deleteRecursively()
        }
    }

    private suspend fun importStaged(packageFile: File, staging: File): ImportOutcome {
        val courseStage = File(staging, "course").apply { mkdirs() }
        return when (val result = reader.read(packageFile, courseStage)) {
            is PackageReader.Result.Failure -> ImportOutcome.Rejected(
                errors = result.issues.filter { it.severity == Severity.ERROR },
                warnings = result.issues.filter { it.severity == Severity.WARNING },
            )
            is PackageReader.Result.Success -> {
                val pkg = result.course
                val existing = contentDao.getCourse(pkg.id)
                val now = clock()
                val content = CourseMapping.toContent(pkg, now, importedAt = existing?.importedAt ?: now)

                files.installAssets(pkg.id, courseStage)
                files.keepOriginal(pkg.id, packageFile)
                db.withTransaction {
                    contentDao.replaceCourseContent(content.course, content.modules, content.lessons, content.cards)
                    syncImportedFlashcards(pkg.id, content.flashcards)
                }

                val downgrade = existing?.contentVersion?.let { installed ->
                    val cmp = compareVersions(pkg.version, installed)
                    if (cmp != null && cmp < 0) {
                        Issue(
                            Severity.WARNING, "course.version_older", "\$.version",
                            "A versão importada (${pkg.version}) é anterior à que estava instalada ($installed). O conteúdo foi substituído; seu histórico foi preservado.",
                        )
                    } else null
                }
                ImportOutcome.Imported(
                    courseId = pkg.id, title = pkg.title,
                    updatedFrom = existing?.contentVersion, version = pkg.version,
                    warnings = listOfNotNull(downgrade) + result.issues.filter { it.severity == Severity.WARNING },
                )
            }
        }
    }

    /**
     * Upserts imported flashcards (keeping ids stable, so their FSRS state survives) and
     * removes imported flashcards that the new version no longer contains.
     */
    private suspend fun syncImportedFlashcards(courseId: String, incoming: List<FlashcardEntity>) {
        val previous = flashcardDao.importedForCourse(courseId).associateBy { it.id }
        val merged = incoming.map { f -> previous[f.id]?.let { f.copy(createdAt = it.createdAt, suspended = it.suspended) } ?: f }
        flashcardDao.upsertAll(merged)
        val removed = previous.keys - incoming.map { it.id }.toSet()
        if (removed.isNotEmpty()) {
            flashcardDao.deleteStates(removed.toList())
            flashcardDao.deleteByIds(removed.toList())
        }
    }

    private fun copyBounded(input: InputStream, target: File, max: Long): Boolean {
        target.outputStream().use { out ->
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buffer)
                if (n < 0) return true
                total += n
                if (total > max) return false
                out.write(buffer, 0, n)
            }
        }
    }
}

/**
 * Compares dotted numeric versions ("1.2.0" vs "1.10"). Missing parts count as zero; any
 * suffix after '-' or '+' is ignored. Returns null when a version is not numeric, in which
 * case no ordering is claimed.
 */
internal fun compareVersions(a: String, b: String): Int? {
    fun parts(v: String) = v.substringBefore('-').substringBefore('+').split('.').map { it.toIntOrNull() }
    val pa = parts(a)
    val pb = parts(b)
    if (pa.any { it == null } || pb.any { it == null }) return null
    for (i in 0 until maxOf(pa.size, pb.size)) {
        val d = (pa.getOrNull(i) ?: 0).compareTo(pb.getOrNull(i) ?: 0)
        if (d != 0) return d
    }
    return 0
}
