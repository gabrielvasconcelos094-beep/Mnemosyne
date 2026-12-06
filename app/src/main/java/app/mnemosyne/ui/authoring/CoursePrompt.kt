package app.mnemosyne.ui.authoring

import app.mnemosyne.coursepackage.Issue

/**
 * Builds the text the learner pastes into an external AI (ChatGPT, Claude…) to obtain a
 * course. The template lives in `assets/authoring/prompt.txt` so it can be read and
 * reviewed as plain text; a unit test checks it against the package model.
 */
object CoursePrompt {
    const val TEMPLATE_ASSET = "authoring/prompt.txt"

    enum class Depth(val key: String, val label: String, val description: String) {
        ESSENTIAL("essential", "Essencial", "essential — introdução às ideias centrais, com exemplos claros"),
        INTERMEDIATE("intermediate", "Intermediário", "intermediate — relações entre conceitos, mecanismos, aplicações e erros comuns"),
        ADVANCED("advanced", "Aprofundado", "advanced — desenvolvimento teórico, contexto, debates e limites das evidências"),
    }

    enum class Size(val label: String, val description: String) {
        SHORT("Curto", "curto — 1 módulo com 3 a 4 aulas (cerca de 30 a 45 minutos de estudo)"),
        MEDIUM("Médio", "médio — 2 a 3 módulos, 6 a 10 aulas (cerca de 1 a 2 horas)"),
        LONG("Longo", "longo — 4 ou mais módulos; entregue em partes, cada parte um curso completo"),
    }

    data class Request(
        val topic: String,
        val audience: String = "",
        val depth: Depth = Depth.INTERMEDIATE,
        val size: Size = Size.MEDIUM,
        val language: String = "pt-BR",
        val notes: String = "",
    )

    fun build(template: String, r: Request): String = template
        .replace("{{TEMA}}", r.topic.trim().ifEmpty { "o material que anexei a esta conversa" })
        .replace("{{PUBLICO}}", r.audience.trim().ifEmpty { "um adulto estudando por conta própria, sem formação específica no assunto" })
        .replace("{{PROFUNDIDADE}}", r.depth.description)
        .replace("{{TAMANHO}}", r.size.description)
        .replace("{{IDIOMA}}", r.language.trim().ifEmpty { "pt-BR" })
        .replace("{{OBSERVACOES}}", r.notes.trim().ifEmpty { "nenhuma" })

    /** Message asking the AI to fix a rejected package, listing every problem found. */
    fun fixRequest(errors: List<Issue>, warnings: List<Issue>): String = buildString {
        appendLine("O aplicativo Mnemosyne recusou o course.json que você produziu. Problemas encontrados (local no JSON → problema):")
        errors.forEach { appendLine("- ${it.path} → ${it.message}") }
        if (warnings.isNotEmpty()) {
            appendLine()
            appendLine("Observações (não impedem a importação, mas corrija se fizer sentido):")
            warnings.forEach { appendLine("- ${it.path} → ${it.message}") }
        }
        appendLine()
        append("Corrija todos os problemas mantendo o mesmo formato e os mesmos ids, e entregue o course.json completo novamente, em um único bloco de código JSON (ou como arquivo), sem cortar nenhum trecho.")
    }

    /**
     * Extracts the JSON object from text copied out of a chat: tolerates surrounding prose
     * and ``` fences by taking everything from the first '{' to the last '}'.
     */
    fun extractJson(text: String): String? {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        return if (start < 0 || end <= start) null else text.substring(start, end + 1)
    }
}
