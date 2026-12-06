package app.mnemosyne.coursepackage

import kotlinx.serialization.json.Json

/** Constants and JSON configuration of the Mnemosyne Course Package format. */
object PackageFormat {
    const val FORMAT_ID = "mnemosyne-course"
    const val COURSE_FILE = "course.json"
    const val ASSETS_DIR = "assets/"
    const val FILE_EXTENSION = "mnemosyne"

    /** Highest format version this build understands fully. */
    val CURRENT_VERSION = FormatVersion(1, 1)

    /** Strict decoding: unknown keys are errors, so typos in AI-produced packages are caught. */
    val strictJson: Json = Json {
        ignoreUnknownKeys = false
        isLenient = false
        explicitNulls = false
        encodeDefaults = false
        classDiscriminator = "type"
    }

    /**
     * Used only for packages declaring a newer *minor* version: minor versions may add
     * optional fields, which this build then ignores (with a warning to the user).
     */
    val forwardCompatibleJson: Json = Json(strictJson) { ignoreUnknownKeys = true }

    /** Compact encoding used to store cards in the local database. */
    val storageJson: Json = Json(strictJson) { ignoreUnknownKeys = true }
}

data class FormatVersion(val major: Int, val minor: Int) : Comparable<FormatVersion> {
    override fun compareTo(other: FormatVersion): Int =
        compareValuesBy(this, other, FormatVersion::major, FormatVersion::minor)

    override fun toString() = "$major.$minor"

    companion object {
        private val PATTERN = Regex("""^(\d{1,3})\.(\d{1,3})$""")
        fun parse(text: String): FormatVersion? =
            PATTERN.matchEntire(text.trim())?.let { FormatVersion(it.groupValues[1].toInt(), it.groupValues[2].toInt()) }
    }
}

/** Resource limits applied while reading untrusted packages. */
data class PackageLimits(
    val maxPackageBytes: Long = 200L * 1024 * 1024,
    val maxEntries: Int = 2_000,
    val maxCourseJsonBytes: Long = 12L * 1024 * 1024,
    val maxAssetBytes: Long = 20L * 1024 * 1024,
    val maxTotalUncompressedBytes: Long = 300L * 1024 * 1024,
    /** Compression ratio above which a large entry is treated as a zip bomb. */
    val maxCompressionRatio: Long = 100,
    val maxJsonDepth: Int = 64,
    val maxImageDimension: Int = 8_192,
    val maxImagePixels: Long = 40_000_000,
    val maxPathLength: Int = 200,
)
