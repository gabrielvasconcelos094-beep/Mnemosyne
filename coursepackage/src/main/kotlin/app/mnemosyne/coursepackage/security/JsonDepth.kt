package app.mnemosyne.coursepackage.security

/**
 * Computes the maximum nesting depth of a JSON text without building a tree, so that
 * pathologically nested documents are rejected before any recursive parser sees them.
 */
object JsonDepth {
    fun maxDepth(text: String): Int {
        var depth = 0
        var max = 0
        var inString = false
        var escaped = false
        for (c in text) {
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
                continue
            }
            when (c) {
                '"' -> inString = true
                '{', '[' -> { depth++; if (depth > max) max = depth }
                '}', ']' -> depth--
            }
        }
        return max
    }
}
