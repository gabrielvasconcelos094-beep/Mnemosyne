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

    /** How the text is written, independent of how much of the subject is covered ([Depth]). */
    enum class Explanation(val label: String, val hint: String, val description: String) {
        ACCESSIBLE(
            "Acessível", "Linguagem do dia a dia, analogias e exemplos para cada ideia.",
            "acessível — linguagem do dia a dia, como numa boa divulgação científica; frases curtas; nenhum termo técnico sem explicação simples na primeira vez; uma analogia ou um exemplo concreto do cotidiano para cada ideia abstrata. Sem infantilizar e sem perder a precisão.",
        ),
        BALANCED(
            "Equilibrada", "Clara, com os termos da área quando eles ajudam.",
            "equilibrada — linguagem clara para um leitor interessado; termos técnicos usados quando são úteis, sempre definidos na primeira vez; exemplos concretos nas ideias mais abstratas.",
        ),
        TECHNICAL(
            "Técnica", "Vocabulário da área, para quem já conhece o básico.",
            "técnica — vocabulário da área sem simplificações, para quem já domina os termos básicos; densidade maior de conceitos, mas ainda uma ideia por cartão e frases objetivas.",
        ),
    }

    enum class CardLength(val label: String, val hint: String, val description: String) {
        SHORT(
            "Curtos", "Uma ideia por tela, 1 a 3 frases. Mais cartões por aula.",
            "curtos (microlearning) — cada cartão de conteúdo tem de 15 a 50 palavras (nunca mais de 60), em 1 a 3 frases de até cerca de 15 palavras; cada aula tem de 12 a 20 cartões.",
        ),
        MEDIUM(
            "Médios", "Até dois parágrafos curtos por cartão.",
            "médios — cada cartão de conteúdo tem de 40 a 90 palavras, em até 2 parágrafos curtos; cada aula tem de 8 a 14 cartões.",
        ),
        LONG(
            "Longos", "Cartões mais completos quando o assunto pede.",
            "longos — cartões de conteúdo de até cerca de 180 palavras quando o assunto exige (o cartão rola); cada aula tem de 6 a 10 cartões. Ainda assim, uma ideia por cartão.",
        ),
    }

    enum class Language(val code: String, val label: String, val promptName: String) {
        PT_BR("pt-BR", "Português (Brasil)", "português do Brasil"),
        EN_GB("en-GB", "English (UK)", "inglês britânico (British English: ortografia e vocabulário britânicos, ex.: colour, flat, autumn)"),
        EN_US("en-US", "English (US)", "inglês americano"),
        FR_FR("fr-FR", "Français", "francês"),
        ES_ES("es-ES", "Español", "espanhol"),
        DE_DE("de-DE", "Deutsch", "alemão"),
        IT_IT("it-IT", "Italiano", "italiano"),
    }

    /** Proficiency of a learner reading a course in a language they are still learning. */
    enum class LanguageLevel(val label: String, val description: String?) {
        NATIVE("Leio bem", null),
        BEGINNER("Iniciante (A2)", "nível A2 (QECR): vocabulário frequente, frases simples no presente e no passado, nenhuma expressão idiomática sem explicação"),
        INTERMEDIATE("Intermediário (B1–B2)", "nível B1–B2 (QECR): vocabulário comum do assunto, frases simples ou com uma oração subordinada, expressões idiomáticas explicadas"),
        ADVANCED("Avançado (C1)", "nível C1 (QECR): linguagem natural, mas clara"),
    }

    enum class Images(val label: String, val hint: String, val description: String) {
        BUILT_IN(
            "Só os visuais do app", "Funciona com qualquer IA.",
            "Imagens em arquivo: NÃO use o bloco \"image\". Ilustre somente com os visuais acima.",
        ),
        FILES(
            "Também imagens em arquivo", "Para IAs que executam código e criam arquivos.",
            """Imagens em arquivo (opcional, além dos visuais acima): se você consegue executar código e entregar arquivos para download, pode incluir imagens PNG ou WebP quando um visual do app não basta (por exemplo, um mapa esquemático, uma figura geométrica, um esquema anatômico simplificado, um gráfico com dados reais). Desenhe-as com código (por exemplo Python com matplotlib ou Pillow): fundo claro e liso, texto grande e legível, até 1600 px de largura, nada decorativo, nenhum dado inventado. Imagens de um gerador de imagens só como ilustração sem texto e sem detalhes factuais que possam estar errados, com "credit": "Imagem gerada por IA". Use o bloco { "type": "image", "src": "assets/nome.png", "alt", "caption"?, "credit"? } e entregue UM arquivo ZIP chamado curso.mnemosyne com o course.json na raiz e as imagens na pasta assets/. Se você não consegue criar arquivos, ignore este parágrafo e não use o bloco "image".""",
        ),
    }

    data class Request(
        val topic: String,
        val audience: String = "",
        val depth: Depth = Depth.INTERMEDIATE,
        val size: Size = Size.MEDIUM,
        val explanation: Explanation = Explanation.ACCESSIBLE,
        val cardLength: CardLength = CardLength.SHORT,
        val language: Language = Language.PT_BR,
        val languageLevel: LanguageLevel = LanguageLevel.INTERMEDIATE,
        val images: Images = Images.BUILT_IN,
        val notes: String = "",
    )

    fun languageInstruction(language: Language, level: LanguageLevel): String = buildString {
        append("${language.code} — escreva TODO o conteúdo (títulos, cartões, perguntas, opções, explicações e flashcards) em ${language.promptName}, e use \"language\": \"${language.code}\".")
        if (language != Language.PT_BR) {
            level.description?.let {
                append(" Estou aprendendo esse idioma: escreva para um leitor de $it. Explique termos difíceis no próprio idioma, com palavras mais simples, e não traduza o curso para o português.")
            }
        }
    }

    fun build(template: String, r: Request): String = template
        .replace("{{TEMA}}", r.topic.trim().ifEmpty { "o material que anexei a esta conversa" })
        .replace("{{PUBLICO}}", r.audience.trim().ifEmpty { "um adulto estudando por conta própria, sem formação específica no assunto" })
        .replace("{{PROFUNDIDADE}}", r.depth.description)
        .replace("{{EXPLICACAO}}", r.explanation.description)
        .replace("{{CARTOES}}", r.cardLength.description)
        .replace("{{TAMANHO}}", r.size.description)
        .replace("{{IDIOMA}}", languageInstruction(r.language, r.languageLevel))
        .replace("{{IMAGENS}}", "- " + r.images.description)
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
