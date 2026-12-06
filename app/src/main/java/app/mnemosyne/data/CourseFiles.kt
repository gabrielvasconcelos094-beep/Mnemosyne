package app.mnemosyne.data

import app.mnemosyne.coursepackage.PackageFormat
import app.mnemosyne.coursepackage.security.SafePaths
import java.io.File
import java.util.UUID

/**
 * Layout of course files in private app storage:
 *
 *  files/courses/<courseId>/assets/...      validated assets of the current version
 *  files/packages/<courseId>.mnemosyne      original package as imported (for backups)
 *  cache/import-<uuid>/                     staging area, deleted after each import
 */
class CourseFiles(private val filesDir: File, private val cacheDir: File) {
    private val coursesRoot get() = File(filesDir, "courses")
    private val packagesRoot get() = File(filesDir, "packages")

    fun courseDir(courseId: String) = File(coursesRoot, requireSafeId(courseId))

    fun packageFile(courseId: String) = File(packagesRoot, "${requireSafeId(courseId)}.${PackageFormat.FILE_EXTENSION}")

    fun allPackages(): List<File> = packagesRoot.listFiles()?.filter { it.isFile }.orEmpty()

    /** Resolves an asset referenced by a card; returns null for anything unsafe or missing. */
    fun asset(courseId: String, path: String): File? {
        val safe = SafePaths.normalize(path) ?: return null
        if (!safe.startsWith(PackageFormat.ASSETS_DIR)) return null
        val root = courseDir(courseId).canonicalFile
        val file = File(root, safe).canonicalFile
        return file.takeIf { it.path.startsWith(root.path + File.separator) && it.isFile }
    }

    fun newStagingDir(): File = File(cacheDir, "import-${UUID.randomUUID()}").apply { mkdirs() }

    /** Replaces the course's asset directory with [stagedCourseDir] (which contains `assets/`). */
    fun installAssets(courseId: String, stagedCourseDir: File) {
        coursesRoot.mkdirs()
        val target = courseDir(courseId)
        val old = File(coursesRoot, ".old-${UUID.randomUUID()}")
        if (target.exists() && !target.renameTo(old)) target.deleteRecursively()
        if (!stagedCourseDir.renameTo(target)) {
            stagedCourseDir.copyRecursively(target, overwrite = true)
            stagedCourseDir.deleteRecursively()
        }
        old.deleteRecursively()
    }

    fun keepOriginal(courseId: String, packageFile: File) {
        packagesRoot.mkdirs()
        packageFile.copyTo(packageFile(courseId), overwrite = true)
    }

    fun deleteCourse(courseId: String) {
        courseDir(courseId).deleteRecursively()
        packageFile(courseId).delete()
    }

    private fun requireSafeId(id: String): String {
        require(SafePaths.normalize(id) == id && !id.contains('/')) { "unsafe course id" }
        return id
    }
}
