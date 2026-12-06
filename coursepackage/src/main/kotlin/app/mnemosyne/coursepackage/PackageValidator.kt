package app.mnemosyne.coursepackage

import app.mnemosyne.coursepackage.model.*
import app.mnemosyne.coursepackage.security.SafePaths
import app.mnemosyne.coursepackage.text.PathData

/**
 * Semantic validation of a decoded package: identifiers, cross-references, question
 * consistency, visual limits and accessibility. Also emits *pedagogical warnings*
 * (non-blocking) that help AI authors produce better courses.
 *
 * Validation checks that a package is well-formed. It does NOT check that its content is
 * true: that is the author's responsibility, and the app says so to the learner.
 */
class PackageValidator(private val limits: ContentLimits = ContentLimits()) {

    data class ContentLimits(
        val maxModules: Int = 100,
        val maxLessonsPerModule: Int = 100,
        val maxCardsPerLesson: Int = 300,
        val maxFlashcards: Int = 5_000,
        val maxSources: Int = 1_000,
        val maxShortText: Int = 300,
        val maxLongText: Int = 40_000,
        val maxOptions: Int = 8,
        val maxOrderItems: Int = 10,
        val maxHierarchyDepth: Int = 5,
        val maxHierarchyNodes: Int = 60,
        val maxCanvasElements: Int = 300,
        val maxPathDataLength: Int = 8_000,
    )

    companion object {
        val ID_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,79}$")
        val COURSE_ID_PATTERN = Regex("^[a-z0-9][a-z0-9._-]{2,79}$")
    }

    /**
     * @param assetPaths paths of the assets present in the package (e.g. `assets/a.png`);
     *   `null` when the package is a bare JSON file without assets.
     */
    fun validate(pkg: CoursePackage, assetPaths: Set<String>?): List<Issue> {
        val c = IssueCollector()
        Run(pkg, assetPaths ?: emptySet(), c).validate()
        return c.issues
    }

    private inner class Run(
        val pkg: CoursePackage,
        val assets: Set<String>,
        val c: IssueCollector,
    ) {
        val sourceIds = pkg.sources.map { it.id }.toSet()
        val allCardIds = pkg.modules.flatMap { m -> m.lessons.flatMap { l -> l.cards.map { it.id } } }.toSet()
        val lessonIds = pkg.modules.flatMap { m -> m.lessons.map { it.id } }.toSet()
        val referencedSources = mutableSetOf<String>()

        fun validate() {
            header()
            uniqueness()
            pkg.modules.forEachIndexed { mi, module -> module(module, "\$.modules[$mi]") }
            pkg.flashcards.forEachIndexed { i, f -> flashcard(f, "\$.flashcards[$i]") }
            pkg.sources.forEachIndexed { i, s -> source(s, "\$.sources[$i]") }
            (sourceIds - referencedSources).forEach {
                c.warning("source.unused", "\$.sources", "A referência \"$it\" não é citada por nenhum cartão.")
            }
            if (pkg.flashcards.isEmpty()) {
                c.warning("pedagogy.no_flashcards", "\$.flashcards", "O curso não traz flashcards; a revisão espaçada dependerá de cartões criados pelo estudante.")
            }
        }

        fun header() {
            if (pkg.format != PackageFormat.FORMAT_ID) {
                c.error("format.id", "\$.format", "\"format\" deve ser \"${PackageFormat.FORMAT_ID}\"; recebido \"${pkg.format}\".")
            }
            if (!COURSE_ID_PATTERN.matches(pkg.id)) {
                c.error("course.id", "\$.id", "O identificador do curso deve ter de 3 a 80 caracteres minúsculos, dígitos, '.', '_' ou '-' (ex.: \"psicologia.memoria\").")
            }
            shortText(pkg.title, "\$.title", required = true)
            longText(pkg.description, "\$.description", required = true)
            pkg.subtitle?.let { shortText(it, "\$.subtitle") }
            pkg.estimatedMinutes?.let { if (it !in 1..100_000) c.error("course.minutes", "\$.estimatedMinutes", "Duração estimada fora do intervalo 1–100000 minutos.") }
            if (pkg.modules.isEmpty()) c.error("course.empty", "\$.modules", "O curso precisa de pelo menos um módulo.")
            if (pkg.modules.size > limits.maxModules) c.error("course.too_many_modules", "\$.modules", "Máximo de ${limits.maxModules} módulos.")
            if (pkg.flashcards.size > limits.maxFlashcards) c.error("course.too_many_flashcards", "\$.flashcards", "Máximo de ${limits.maxFlashcards} flashcards.")
            if (pkg.sources.size > limits.maxSources) c.error("course.too_many_sources", "\$.sources", "Máximo de ${limits.maxSources} referências.")
            if (pkg.objectives.isEmpty()) c.warning("pedagogy.no_objectives", "\$.objectives", "Declare objetivos de aprendizagem: eles orientam o estudante e a escolha das atividades.")
            pkg.cover?.image?.let { image(it, "\$.cover.image") }
        }

        fun uniqueness() {
            fun dupes(ids: List<String>, path: String, what: String) {
                ids.groupingBy { it }.eachCount().filter { it.value > 1 }.keys.forEach {
                    c.error("id.duplicate", path, "Identificador de $what repetido: \"$it\". Identificadores precisam ser únicos no curso.")
                }
            }
            dupes(pkg.modules.map { it.id }, "\$.modules", "módulo")
            dupes(pkg.modules.flatMap { m -> m.lessons.map { it.id } }, "\$.modules[*].lessons", "aula")
            dupes(pkg.modules.flatMap { m -> m.lessons.flatMap { l -> l.cards.map { it.id } } }, "\$.modules[*].lessons[*].cards", "cartão")
            dupes(pkg.flashcards.map { it.id }, "\$.flashcards", "flashcard")
            dupes(pkg.sources.map { it.id }, "\$.sources", "referência")
        }

        fun id(value: String, path: String) {
            if (!ID_PATTERN.matches(value)) {
                c.error("id.invalid", path, "Identificador inválido \"$value\": use até 80 letras, dígitos, '.', '_' ou '-', começando por letra ou dígito.")
            }
        }

        fun module(m: Module, path: String) {
            id(m.id, "$path.id")
            shortText(m.title, "$path.title", required = true)
            m.summary?.let { longText(it, "$path.summary") }
            if (m.lessons.isEmpty()) c.error("module.empty", "$path.lessons", "O módulo \"${m.title}\" não tem aulas.")
            if (m.lessons.size > limits.maxLessonsPerModule) c.error("module.too_many_lessons", "$path.lessons", "Máximo de ${limits.maxLessonsPerModule} aulas por módulo.")
            m.lessons.forEachIndexed { li, lesson -> lesson(lesson, "$path.lessons[$li]") }
        }

        fun lesson(l: Lesson, path: String) {
            id(l.id, "$path.id")
            shortText(l.title, "$path.title", required = true)
            l.summary?.let { longText(it, "$path.summary") }
            l.estimatedMinutes?.let { if (it !in 1..1_000) c.error("lesson.minutes", "$path.estimatedMinutes", "Duração da aula fora do intervalo 1–1000 minutos.") }
            if (l.cards.isEmpty()) c.error("lesson.empty", "$path.cards", "A aula \"${l.title}\" não tem cartões.")
            if (l.cards.size > limits.maxCardsPerLesson) c.error("lesson.too_many_cards", "$path.cards", "Máximo de ${limits.maxCardsPerLesson} cartões por aula.")
            l.cards.forEachIndexed { ci, card -> card(card, "$path.cards[$ci]") }

            val practice = l.cards.count { it is QuestionCard || it is ReflectionCard }
            if (l.cards.size >= 4 && practice == 0) {
                c.warning("pedagogy.no_retrieval", path, "A aula \"${l.title}\" não tem perguntas nem autoexplicação. Intercale prática de recuperação com a exposição.")
            }
            if (l.cards.size > 3 && practice == l.cards.size) {
                c.warning("pedagogy.only_questions", path, "A aula \"${l.title}\" só tem perguntas; considere cartões de exposição ou síntese.")
            }
        }

        fun card(card: Card, path: String) {
            id(card.id, "$path.id")
            card.sourceIds.forEach { ref(it, "$path.sourceIds") }
            when (card) {
                is ContentCard -> {
                    card.title?.let { shortText(it, "$path.title") }
                    if (card.blocks.isEmpty() && card.title.isNullOrBlank()) {
                        c.error("card.empty", path, "Cartão de conteúdo sem título e sem blocos.")
                    }
                    card.blocks.forEachIndexed { i, b -> block(b, "$path.blocks[$i]") }
                }
                is QuestionCard -> question(card, path)
                is ReflectionCard -> {
                    longText(card.prompt, "$path.prompt", required = true)
                    card.hint?.let { longText(it, "$path.hint") }
                    card.modelAnswer?.let { longText(it, "$path.modelAnswer") }
                    card.context.forEachIndexed { i, b -> block(b, "$path.context[$i]") }
                    if (card.modelAnswer.isNullOrBlank() && card.criteria.isEmpty()) {
                        c.warning("pedagogy.reflection_no_reference", path, "Autoexplicação sem resposta de referência nem critérios: o estudante não terá com o que comparar.")
                    }
                }
            }
        }

        fun question(q: QuestionCard, path: String) {
            longText(q.prompt, "$path.prompt", required = true)
            q.explanation?.let { longText(it, "$path.explanation") }
            q.context.forEachIndexed { i, b -> block(b, "$path.context[$i]") }
            q.reviewCardId?.let {
                if (it !in allCardIds) c.warning("ref.review_card", "$path.reviewCardId", "reviewCardId aponta para um cartão inexistente: \"$it\".")
            }
            if (q.explanation.isNullOrBlank() && q !is FreeRecallCard) {
                val hasOptionFeedback = (q as? SingleChoiceCard)?.options?.any { !it.feedback.isNullOrBlank() } == true ||
                    (q as? MultipleChoiceCard)?.options?.any { !it.feedback.isNullOrBlank() } == true
                if (!hasOptionFeedback) {
                    c.warning("pedagogy.no_feedback", path, "Pergunta sem explicação: o feedback deve explicar a resposta, não apenas indicar acerto ou erro.")
                }
            }
            when (q) {
                is SingleChoiceCard -> {
                    options(q.options, path)
                    val correct = q.options.count { it.correct }
                    if (correct != 1) c.error("question.single_correct", "$path.options", "Escolha única precisa de exatamente uma opção correta; há $correct.")
                }
                is MultipleChoiceCard -> {
                    options(q.options, path)
                    if (q.options.none { it.correct }) c.error("question.multi_correct", "$path.options", "Múltipla escolha precisa de pelo menos uma opção correta.")
                }
                is TrueFalseCard -> Unit
                is FreeRecallCard -> {
                    longText(q.modelAnswer, "$path.modelAnswer", required = true)
                    q.criteria.forEachIndexed { i, s -> shortText(s, "$path.criteria[$i]", required = true, max = limits.maxLongText) }
                }
                is OrderingCard -> {
                    if (q.items.size !in 2..limits.maxOrderItems) c.error("question.order_count", "$path.items", "Ordenação precisa de 2 a ${limits.maxOrderItems} itens.")
                    if (q.items.map { it.id }.toSet().size != q.items.size) c.error("question.order_ids", "$path.items", "Identificadores de itens repetidos.")
                    q.items.forEachIndexed { i, item -> id(item.id, "$path.items[$i].id"); shortText(item.text, "$path.items[$i].text", required = true, max = 1_000) }
                }
            }
        }

        fun options(options: List<ChoiceOption>, path: String) {
            if (options.size !in 2..limits.maxOptions) c.error("question.option_count", "$path.options", "Use de 2 a ${limits.maxOptions} opções.")
            if (options.map { it.id }.toSet().size != options.size) c.error("question.option_ids", "$path.options", "Identificadores de opções repetidos.")
            options.forEachIndexed { i, o ->
                id(o.id, "$path.options[$i].id")
                shortText(o.text, "$path.options[$i].text", required = true, max = 2_000)
                o.feedback?.let { longText(it, "$path.options[$i].feedback") }
            }
        }

        fun block(b: Block, path: String) {
            when (b) {
                is HeadingBlock -> shortText(b.text, "$path.text", required = true)
                is ParagraphBlock -> longText(b.text, "$path.text", required = true)
                is ListBlock -> {
                    if (b.items.isEmpty()) c.error("block.list_empty", "$path.items", "Lista sem itens.")
                    if (b.items.size > 50) c.error("block.list_long", "$path.items", "Máximo de 50 itens por lista.")
                    b.items.forEachIndexed { i, s -> longText(s, "$path.items[$i]", required = true) }
                }
                is QuoteBlock -> {
                    longText(b.text, "$path.text", required = true)
                    b.sourceId?.let { ref(it, "$path.sourceId") }
                    if (b.sourceId == null && b.attribution.isNullOrBlank()) {
                        c.warning("pedagogy.quote_unattributed", path, "Citação sem atribuição nem referência.")
                    }
                }
                is DefinitionBlock -> { shortText(b.term, "$path.term", required = true); longText(b.text, "$path.text", required = true) }
                is CalloutBlock -> { b.title?.let { shortText(it, "$path.title") }; longText(b.text, "$path.text", required = true) }
                is ImageBlock -> {
                    image(b.src, "$path.src")
                    alt(b.alt, "$path.alt")
                }
                is VisualBlock -> {
                    alt(b.alt, "$path.alt")
                    visual(b.visual, "$path.visual")
                }
            }
        }

        fun alt(text: String, path: String) {
            if (text.isBlank()) c.error("a11y.alt", path, "Texto alternativo obrigatório: descreva o que a imagem ou o diagrama comunica.")
            else shortText(text, path, max = 2_000)
        }

        fun image(src: String, path: String) {
            val normalized = SafePaths.normalize(src)
            when {
                normalized == null || !normalized.startsWith(PackageFormat.ASSETS_DIR) ->
                    c.error("asset.path", path, "Caminho de imagem inválido \"$src\": use \"assets/nome.png\" (png, jpg ou webp).")
                SafePaths.extensionOf(normalized) !in SafePaths.allowedAssetExtensions ->
                    c.error("asset.type", path, "Tipo de imagem não permitido em \"$src\": use png, jpg ou webp.")
                normalized !in assets ->
                    c.error("asset.missing", path, "A imagem \"$src\" não está no pacote.")
            }
        }

        fun visual(v: Visual, path: String) {
            fun count(n: Int, range: IntRange, what: String) {
                if (n !in range) c.error("visual.count", path, "$what: use de ${range.first} a ${range.last}; há $n.")
            }
            when (v) {
                is FlowVisual -> {
                    v.steps.forEachIndexed { i, s -> icon(s.icon, "$path.steps[$i].icon") }
                    count(v.steps.size, 2..12, "Etapas do fluxo")
                    v.steps.forEachIndexed { i, s -> shortText(s.label, "$path.steps[$i].label", required = true); s.detail?.let { shortText(it, "$path.steps[$i].detail", max = 600) } }
                }
                is TimelineVisual -> {
                    count(v.events.size, 2..24, "Eventos da linha do tempo")
                    v.events.forEachIndexed { i, e -> icon(e.icon, "$path.events[$i].icon") }
                    v.events.forEachIndexed { i, e ->
                        shortText(e.date, "$path.events[$i].date", required = true, max = 40)
                        shortText(e.label, "$path.events[$i].label", required = true)
                        e.detail?.let { shortText(it, "$path.events[$i].detail", max = 600) }
                    }
                }
                is ComparisonVisual -> {
                    count(v.columns.size, 2..3, "Colunas da comparação")
                    count(v.rows.size, 1..12, "Linhas da comparação")
                    v.columns.forEachIndexed { i, col -> shortText(col.title, "$path.columns[$i].title", required = true, max = 80); icon(col.icon, "$path.columns[$i].icon") }
                    v.rows.forEachIndexed { i, r ->
                        shortText(r.label, "$path.rows[$i].label", required = true, max = 120)
                        if (r.values.size != v.columns.size) c.error("visual.comparison_row", "$path.rows[$i].values", "Cada linha precisa de um valor por coluna (${v.columns.size}); há ${r.values.size}.")
                        r.values.forEachIndexed { k, s -> shortText(s, "$path.rows[$i].values[$k]", max = 400) }
                    }
                }
                is HierarchyVisual -> {
                    var nodes = 0
                    fun walk(n: HierarchyNode, p: String, depth: Int) {
                        nodes++
                        icon(n.icon, "$p.icon")
                        shortText(n.label, "$p.label", required = true, max = 120)
                        n.detail?.let { shortText(it, "$p.detail", max = 400) }
                        if (depth > limits.maxHierarchyDepth) {
                            c.error("visual.hierarchy_depth", p, "Hierarquia com mais de ${limits.maxHierarchyDepth} níveis.")
                            return
                        }
                        n.children.forEachIndexed { i, ch -> walk(ch, "$p.children[$i]", depth + 1) }
                    }
                    walk(v.root, "$path.root", 1)
                    if (nodes > limits.maxHierarchyNodes) c.error("visual.hierarchy_nodes", path, "Hierarquia com mais de ${limits.maxHierarchyNodes} nós.")
                }
                is CycleVisual -> {
                    count(v.steps.size, 3..8, "Etapas do ciclo")
                    v.steps.forEachIndexed { i, s -> icon(s.icon, "$path.steps[$i].icon") }
                    v.center?.let { shortText(it, "$path.center", max = 60) }
                    v.steps.forEachIndexed { i, s -> shortText(s.label, "$path.steps[$i].label", required = true, max = 60); s.detail?.let { shortText(it, "$path.steps[$i].detail", max = 400) } }
                }
                is BarChartVisual -> {
                    count(v.bars.size, 1..12, "Barras")
                    v.bars.forEachIndexed { i, b ->
                        shortText(b.label, "$path.bars[$i].label", required = true, max = 80)
                        if (!b.value.isFinite() || b.value < 0) c.error("visual.bar_value", "$path.bars[$i].value", "Valores de barras devem ser números finitos e não negativos.")
                    }
                    v.max?.let { max -> if (!max.isFinite() || max <= 0 || v.bars.any { it.value > max }) c.error("visual.bar_max", "$path.max", "\"max\" deve ser positivo e maior ou igual a todos os valores.") }
                }
                is LineChartVisual -> {
                    count(v.series.size, 1..4, "Séries")
                    v.series.forEachIndexed { i, s ->
                        shortText(s.label, "$path.series[$i].label", required = true, max = 80)
                        if (s.points.size !in 2..200) c.error("visual.line_points", "$path.series[$i].points", "Cada série precisa de 2 a 200 pontos.")
                        if (s.points.any { !it.x.isFinite() || !it.y.isFinite() }) c.error("visual.line_value", "$path.series[$i].points", "Pontos devem ter coordenadas finitas.")
                        if (s.points.zipWithNext().any { (a, b) -> b.x < a.x }) c.error("visual.line_order", "$path.series[$i].points", "Os pontos devem estar em ordem crescente de x.")
                    }
                    val ys = v.series.flatMap { s -> s.points.map { it.y } }
                    val lo = v.yMin
                    val hi = v.yMax
                    if (lo != null && hi != null && lo >= hi) c.error("visual.line_range", path, "yMin deve ser menor que yMax.")
                    if (lo != null && ys.any { it < lo } || hi != null && ys.any { it > hi }) c.warning("visual.line_clip", path, "Há pontos fora de yMin/yMax; eles serão cortados.")
                }
                is SpectrumVisual -> {
                    shortText(v.from, "$path.from", required = true, max = 60)
                    shortText(v.to, "$path.to", required = true, max = 60)
                    count(v.markers.size, 1..10, "Marcadores")
                    v.markers.forEachIndexed { i, m ->
                        shortText(m.label, "$path.markers[$i].label", required = true, max = 80)
                        if (!m.position.isFinite() || m.position !in 0.0..1.0) c.error("visual.spectrum_position", "$path.markers[$i].position", "position deve estar entre 0 e 1.")
                    }
                }
                is IconsVisual -> {
                    if (v.connector == IconConnector.NONE) count(v.items.size, 1..8, "Ícones")
                    else count(v.items.size, 2..4, "Ícones ligados por \"connector\"")
                    v.items.forEachIndexed { i, item ->
                        icon(item.icon, "$path.items[$i].icon")
                        item.label?.let { shortText(it, "$path.items[$i].label", max = 80) }
                        item.detail?.let { shortText(it, "$path.items[$i].detail", max = 300) }
                    }
                }
                is CanvasVisual -> canvas(v, path)
            }
        }

        /** Unknown icon names are not fatal: the app draws the visual without that icon. */
        fun icon(name: String?, path: String) {
            if (name != null && name !in IconLibrary.names) {
                c.warning("visual.icon_unknown", path, "Ícone \"${name.take(40)}\" não existe na biblioteca do aplicativo e será omitido.")
            }
        }

        fun canvas(v: CanvasVisual, path: String) {
            if (!v.width.isFinite() || !v.height.isFinite() || v.width !in 10.0..4000.0 || v.height !in 10.0..4000.0) {
                c.error("visual.canvas_size", path, "width e height devem estar entre 10 e 4000.")
            }
            if (v.elements.isEmpty() || v.elements.size > limits.maxCanvasElements) {
                c.error("visual.canvas_elements", "$path.elements", "Use de 1 a ${limits.maxCanvasElements} elementos.")
            }
            v.elements.forEachIndexed { i, e ->
                val p = "$path.elements[$i]"
                val numbers = when (e) {
                    is RectElement -> listOf(e.x, e.y, e.width, e.height, e.radius)
                    is CircleElement -> listOf(e.cx, e.cy, e.r)
                    is LineElement -> listOf(e.x1, e.y1, e.x2, e.y2)
                    is TextElement -> listOf(e.x, e.y)
                    is PathElement -> emptyList()
                    is IconElement -> listOf(e.x, e.y, e.size)
                }
                if (numbers.any { !it.isFinite() || kotlin.math.abs(it) > 100_000 }) c.error("visual.canvas_number", p, "Coordenadas devem ser números finitos.")
                when (e) {
                    is RectElement -> if (e.width < 0 || e.height < 0 || e.radius < 0) c.error("visual.canvas_negative", p, "Dimensões não podem ser negativas.")
                    is CircleElement -> if (e.r <= 0) c.error("visual.canvas_negative", p, "O raio deve ser positivo.")
                    is TextElement -> shortText(e.text, "$p.text", required = true, max = 200)
                    is PathElement -> {
                        if (e.d.length > limits.maxPathDataLength) c.error("visual.path_long", "$p.d", "Caminho com mais de ${limits.maxPathDataLength} caracteres.")
                        else try { PathData.parse(e.d) } catch (ex: PathData.PathDataException) {
                            c.error("visual.path_invalid", "$p.d", "Dados de caminho inválidos: ${ex.message}.")
                        }
                    }
                    is IconElement -> {
                        if (e.size !in 4.0..2_000.0) c.error("visual.canvas_negative", "$p.size", "O tamanho do ícone deve estar entre 4 e 2000.")
                        icon(e.name, "$p.name")
                    }
                    is LineElement -> Unit
                }
            }
        }

        fun flashcard(f: Flashcard, path: String) {
            id(f.id, "$path.id")
            longText(f.front, "$path.front", required = true)
            longText(f.back, "$path.back", required = true)
            f.explanation?.let { longText(it, "$path.explanation") }
            f.lessonId?.let { if (it !in lessonIds) c.error("ref.lesson", "$path.lessonId", "lessonId aponta para uma aula inexistente: \"$it\".") }
            f.sourceIds.forEach { ref(it, "$path.sourceIds") }
            if (f.back.length > 600) c.warning("pedagogy.flashcard_long", path, "Verso do flashcard longo (${f.back.length} caracteres): flashcards funcionam melhor com respostas concisas.")
        }

        fun source(s: Source, path: String) {
            id(s.id, "$path.id")
            longText(s.citation, "$path.citation", required = true)
            s.year?.let { if (it !in -3000..2100) c.error("source.year", "$path.year", "Ano fora do intervalo plausível.") }
            s.url?.let { if (!it.startsWith("https://") && !it.startsWith("http://")) c.error("source.url", "$path.url", "URL deve começar com http:// ou https:// (o app apenas exibe o endereço).") }
        }

        fun ref(id: String, path: String) {
            referencedSources += id
            if (id !in sourceIds) c.error("ref.source", path, "Referência bibliográfica inexistente: \"$id\". Declare-a em \"sources\".")
        }

        fun shortText(text: String, path: String, required: Boolean = false, max: Int = limits.maxShortText) {
            if (required && text.isBlank()) c.error("text.required", path, "Texto obrigatório vazio.")
            if (text.length > max) c.error("text.too_long", path, "Texto com ${text.length} caracteres; o máximo aqui é $max.")
        }

        fun longText(text: String, path: String, required: Boolean = false) =
            shortText(text, path, required, limits.maxLongText)
    }
}
