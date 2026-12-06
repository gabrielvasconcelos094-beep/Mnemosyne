package app.mnemosyne.coursepackage

enum class Severity { ERROR, WARNING }

/**
 * A problem found while reading or validating a package.
 *
 * @param code stable identifier (useful for tests and documentation)
 * @param path JSON-path-like location, e.g. `$.modules[0].lessons[2].cards[5]`
 * @param message human-readable explanation, in Portuguese
 */
data class Issue(
    val severity: Severity,
    val code: String,
    val path: String,
    val message: String,
) {
    override fun toString() = "[$severity] $code at $path: $message"
}

class IssueCollector {
    private val items = mutableListOf<Issue>()
    val issues: List<Issue> get() = items

    fun error(code: String, path: String, message: String) {
        items += Issue(Severity.ERROR, code, path, message)
    }

    fun warning(code: String, path: String, message: String) {
        items += Issue(Severity.WARNING, code, path, message)
    }

    fun addAll(other: Collection<Issue>) {
        items += other
    }

    val hasErrors: Boolean get() = items.any { it.severity == Severity.ERROR }
}
