package app.mnemosyne.coursepackage.text

/**
 * The only inline formatting packages may use: `**bold**` and `*italic*`, with `\*` as an
 * escape. Unclosed markers are kept as literal text. No links, no HTML.
 */
object InlineMarkup {
    data class Span(val text: String, val bold: Boolean = false, val italic: Boolean = false)

    fun parse(input: String): List<Span> {
        val spans = mutableListOf<Span>()
        val buffer = StringBuilder()
        var bold = false
        var italic = false

        fun flush() {
            if (buffer.isNotEmpty()) {
                val last = spans.lastOrNull()
                if (last != null && last.bold == bold && last.italic == italic) {
                    spans[spans.lastIndex] = last.copy(text = last.text + buffer)
                } else {
                    spans += Span(buffer.toString(), bold, italic)
                }
                buffer.clear()
            }
        }

        var i = 0
        while (i < input.length) {
            val c = input[i]
            when {
                c == '\\' && i + 1 < input.length && input[i + 1] == '*' -> { buffer.append('*'); i += 2 }
                c == '*' && i + 1 < input.length && input[i + 1] == '*' -> {
                    if (bold || input.indexOf("**", i + 2) >= 0) {
                        flush(); bold = !bold
                    } else {
                        buffer.append("**")
                    }
                    i += 2
                }
                c == '*' -> {
                    if (italic || hasClosingSingle(input, i + 1)) {
                        flush(); italic = !italic
                    } else {
                        buffer.append('*')
                    }
                    i++
                }
                else -> { buffer.append(c); i++ }
            }
        }
        flush()
        return spans
    }

    private fun hasClosingSingle(s: String, from: Int): Boolean {
        var i = from
        while (i < s.length) {
            if (s[i] == '\\') { i += 2; continue }
            if (s[i] == '*') {
                if (i + 1 < s.length && s[i + 1] == '*') { i += 2; continue }
                return true
            }
            i++
        }
        return false
    }

    /** Plain text without markers, used for search and accessibility. */
    fun plain(input: String): String = parse(input).joinToString("") { it.text }
}
