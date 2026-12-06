package app.mnemosyne.coursepackage.security

/**
 * Validation of entry names coming from untrusted archives (ZIP Slip / path traversal).
 *
 * The rule is an allow-list: a name is accepted only if every segment is made of
 * `[A-Za-z0-9._-]`, with no empty, `.` or `..` segments, no absolute paths, no
 * backslashes and no drive letters. Names that fail are rejected, never "repaired".
 */
object SafePaths {
    private val SEGMENT = Regex("^[A-Za-z0-9._-]{1,100}$")

    /** Returns the normalised relative path, or null if the name is unsafe. */
    fun normalize(name: String, maxLength: Int = 200): String? {
        if (name.isEmpty() || name.length > maxLength) return null
        if (name.startsWith("/") || name.contains('\\') || name.contains(':')) return null
        if (name.any { it.code < 0x20 || it.code == 0x7F }) return null
        val trimmed = name.removeSuffix("/")
        val segments = trimmed.split('/')
        for (segment in segments) {
            if (segment == "." || segment == ".." || !SEGMENT.matches(segment)) return null
        }
        return trimmed
    }

    /** Junk that archivers add and that is silently ignored. */
    fun isIgnorableJunk(name: String): Boolean =
        name.startsWith("__MACOSX/") || name.substringAfterLast('/') in setOf(".DS_Store", "Thumbs.db", "desktop.ini")

    val allowedAssetExtensions = setOf("png", "jpg", "jpeg", "webp")

    fun extensionOf(path: String): String = path.substringAfterLast('.', "").lowercase()
}
