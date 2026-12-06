package app.mnemosyne.coursepackage.text

/**
 * Strict tokenizer for SVG path data (`d` attribute). Only path commands and numbers are
 * accepted; this is the whole "SVG" surface Mnemosyne exposes to packages.
 */
object PathData {
    private const val COMMANDS = "MmLlHhVvCcSsQqTtAaZz"
    private val ARG_COUNT = mapOf(
        'M' to 2, 'L' to 2, 'H' to 1, 'V' to 1, 'C' to 6, 'S' to 4, 'Q' to 4, 'T' to 2, 'A' to 7, 'Z' to 0,
    )

    sealed interface Token {
        data class Command(val c: Char) : Token
        data class Number(val value: Double) : Token
    }

    data class Segment(val command: Char, val args: List<Double>)

    class PathDataException(message: String) : IllegalArgumentException(message)

    fun tokenize(d: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var i = 0
        while (i < d.length) {
            val c = d[i]
            when {
                c.isWhitespace() || c == ',' -> i++
                c in COMMANDS -> { tokens += Token.Command(c); i++ }
                c == '-' || c == '+' || c == '.' || c.isDigit() -> {
                    val start = i
                    i++
                    var seenDot = c == '.'
                    var seenExp = false
                    while (i < d.length) {
                        val ch = d[i]
                        when {
                            ch.isDigit() -> i++
                            ch == '.' && !seenDot && !seenExp -> { seenDot = true; i++ }
                            (ch == 'e' || ch == 'E') && !seenExp -> {
                                seenExp = true; i++
                                if (i < d.length && (d[i] == '-' || d[i] == '+')) i++
                            }
                            else -> break
                        }
                    }
                    val value = d.substring(start, i).toDoubleOrNull()
                        ?: throw PathDataException("número inválido \"${d.substring(start, i)}\" na posição $start")
                    if (!value.isFinite()) throw PathDataException("número não finito na posição $start")
                    tokens += Token.Number(value)
                }
                else -> throw PathDataException("caractere não permitido '${c}' na posição $i")
            }
        }
        return tokens
    }

    /** Parses into segments, checking that each command has a whole number of argument groups. */
    fun parse(d: String): List<Segment> {
        val tokens = tokenize(d)
        if (tokens.isEmpty()) throw PathDataException("caminho vazio")
        if (tokens.first() !is Token.Command || (tokens.first() as Token.Command).c.uppercaseChar() != 'M') {
            throw PathDataException("o caminho deve começar com M ou m")
        }
        val segments = mutableListOf<Segment>()
        var i = 0
        while (i < tokens.size) {
            val cmd = (tokens[i] as? Token.Command)?.c ?: throw PathDataException("número sem comando")
            i++
            val args = mutableListOf<Double>()
            while (i < tokens.size && tokens[i] is Token.Number) {
                args += (tokens[i] as Token.Number).value
                i++
            }
            val n = ARG_COUNT.getValue(cmd.uppercaseChar())
            if (n == 0) {
                if (args.isNotEmpty()) throw PathDataException("Z não aceita argumentos")
                segments += Segment(cmd, emptyList())
            } else {
                if (args.isEmpty() || args.size % n != 0) {
                    throw PathDataException("o comando $cmd espera grupos de $n números; recebeu ${args.size}")
                }
                args.chunked(n).forEachIndexed { k, group ->
                    // Extra pairs after M are implicit L commands, per the SVG spec.
                    val c = if (k > 0 && cmd == 'M') 'L' else if (k > 0 && cmd == 'm') 'l' else cmd
                    segments += Segment(c, group)
                }
            }
        }
        return segments
    }
}
