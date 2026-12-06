package app.mnemosyne.ui

import android.content.Context
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.mnemosyne.AppContainer
import app.mnemosyne.data.ImportOutcome
import app.mnemosyne.data.ReadingFont
import app.mnemosyne.data.ThemeMode
import app.mnemosyne.data.db.MnemosyneDatabase
import app.mnemosyne.ui.progress.ProgressScreen
import app.mnemosyne.ui.reader.ReaderScreen
import app.mnemosyne.ui.review.ReviewSessionScreen
import app.mnemosyne.ui.settings.SettingsScreen
import app.mnemosyne.ui.theme.MnemosyneTheme
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * End-to-end UI tests on Robolectric: they drive the real screens with the bundled demo
 * course and, when run with `recordRoborazziDebug`, save screenshots to
 * app/build/outputs/roborazzi for visual inspection.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h860dp-xxhdpi")
class AppScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: MnemosyneDatabase
    private lateinit var container: AppContainer

    private val demoId = "mnemosyne.demo.fundamentos-da-memoria"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MnemosyneDatabase::class.java).build()
        container = AppContainer(context, db)
    }

    // The in-memory database is not closed explicitly: view models and the container may
    // still be finishing background writes (e.g. "last opened") when a test ends, and
    // closing under them fails the test with a spurious "connection is closed".

    private fun shot(name: String) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private fun waitForText(text: String, timeout: Long = 10_000) {
        compose.waitUntil(timeout) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun importDemo() = runBlocking {
        val outcome = container.importer.import { context.assets.open(DEMO_ASSET) }
        assertTrue(outcome.toString(), outcome is ImportOutcome.Imported)
        assertTrue((outcome as ImportOutcome.Imported).warnings.isEmpty())
    }

    private fun themed(dark: Boolean = false, mode: ThemeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT, content: @Composable () -> Unit) {
        compose.setContent {
            MnemosyneTheme(themeMode = mode, readingFont = ReadingFont.SERIF, textScale = 1f, reduceMotion = true) {
                CompositionLocalProvider(LocalContainer provides container, LocalImport provides ImportActions({}, {})) {
                    androidx.compose.material3.Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.background) { content() }
                }
            }
        }
    }

    @Test
    fun firstRun_importDemo_openCourse_andStartLesson() {
        compose.setContent { MnemosyneApp(container) }
        waitForText("Abrir o curso de demonstração")
        shot("01_home_empty")

        compose.onNodeWithText("Abrir o curso de demonstração").performClick()
        waitForText("Abrir curso")
        shot("02_import_dialog")
        compose.onNodeWithText("Abrir curso").performClick()

        waitForText("Como lembramos, por que esquecemos")
        // The package's cover image (assets/capa.png) replaces the generated cover once decoded.
        compose.waitUntil(10_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("cover-image")).fetchSemanticsNodes().isNotEmpty() }
        shot("03_course")

        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Esquecer é normal"))
        shot("03_course_lessons")
        compose.onNodeWithText("Esquecer é normal").performClick()
        waitForText("Quase tudo o que lemos")
        shot("04_reader_first_card")
    }

    @Test
    fun authoring_copyPrompt_thenImportPastedAnswer() {
        compose.setContent { MnemosyneApp(container) }
        waitForText("Criar um curso com IA")
        compose.onNodeWithText("Criar um curso com IA").performClick()
        waitForText("Descreva o curso")
        compose.onNode(hasText("Assunto ou material") and androidx.compose.ui.test.hasSetTextAction()).performTextInput("Fotossíntese")
        shot("20_authoring")
        compose.onNodeWithText("Copiar prompt").performScrollTo().performClick()
        waitForText("Prompt copiado")
        val copied = Clipboard.read(context).orEmpty()
        assertTrue(copied.contains("Assunto ou material: Fotossíntese"))
        assertTrue(copied.contains("\"format\": \"mnemosyne-course\""))
        shot("21_authoring_copied")

        // A typical chat answer: prose around a fenced code block.
        val json = java.io.File("../examples/minimal-course/course.json").readText()
        Clipboard.copy(context, "resposta", "Aqui está o curso:\n```json\n$json\n```\nBons estudos!")
        compose.onNodeWithText("Importar o texto copiado").performScrollTo().performClick()
        waitForText("Curso importado")
        shot("22_pasted_import")
        assertEquals(1, runBlocking { container.library.courses().first().size })

        // Pasting text without a course explains what to copy instead of failing silently.
        compose.onNodeWithText("Fechar").performClick()
        Clipboard.copy(context, "x", "Desculpe, não consigo.")
        compose.onNodeWithText("Importar o texto copiado").performScrollTo().performClick()
        waitForText("Não há um curso no texto copiado")
    }

    @Test
    fun rejectedPackage_offersToCopyErrorsForTheAi() {
        compose.setContent { MnemosyneApp(container) }
        waitForText("Criar um curso com IA")
        compose.onNodeWithText("Criar um curso com IA").performClick()
        waitForText("Descreva o curso")
        val broken = java.io.File("../examples/minimal-course/course.json").readText().replace("\"correct\": true", "\"correct\": false")
        Clipboard.copy(context, "resposta", broken)
        compose.onNodeWithText("Importar o texto copiado").performScrollTo().performClick()
        waitForText("Não foi possível importar")
        shot("23_rejected")
        compose.onNodeWithText("Copiar os erros para a IA").performClick()
        val message = Clipboard.read(context).orEmpty()
        assertTrue(message, message.contains("exatamente uma opção correta"))
        assertTrue(message.contains("course.json completo"))
    }

    @Test
    fun readerSepiaTheme() {
        importDemo()
        themed(mode = ThemeMode.SEPIA) {
            ReaderScreen(demoId, "espacar-e-intercalar", null, onClose = {}, openLesson = {}, makeFlashcard = {})
        }
        waitForText("1 de ")
        shot("30_reader_sepia")
        compose.onNodeWithText("Próximo", substring = true).performClick()
        compose.waitForIdle()
        shot("31_reader_sepia_2")
    }

    /** Every built-in pictogram on one sheet, and each kind of icons visual, for visual review. */
    @Test
    fun iconLibraryAndIconsVisuals() {
        val names = app.mnemosyne.coursepackage.model.IconLibrary.names.sorted()
        val perRow = 8
        val elements = names.flatMapIndexed { i, name ->
            val x = (i % perRow) * 60.0
            val y = (i / perRow) * 64.0
            listOf(
                app.mnemosyne.coursepackage.model.IconElement(name, x + 14, y + 4, size = 32.0, tone = app.mnemosyne.coursepackage.model.Tone.entries[i % 7]),
                app.mnemosyne.coursepackage.model.TextElement(x + 30, y + 52, name, size = app.mnemosyne.coursepackage.model.TextSize.SMALL, align = app.mnemosyne.coursepackage.model.TextAlign.CENTER),
            )
        }
        val sheet = app.mnemosyne.coursepackage.model.CanvasVisual(perRow * 60.0, ((names.size + perRow - 1) / perRow) * 64.0, elements)
        val json = """[
            {"kind": "icons", "items": [{"icon": "idea", "label": "Uma ideia-chave", "detail": "Um emblema grande para o conceito central."}]},
            {"kind": "icons", "connector": "plus", "items": [{"icon": "sun", "label": "Luz"}, {"icon": "water", "label": "Água", "tone": "sky"}, {"icon": "cloud", "label": "CO₂"}]},
            {"kind": "icons", "items": [{"icon": "book", "label": "Ler"}, {"icon": "brain", "label": "Lembrar"}, {"icon": "check", "label": "Conferir"}, {"icon": "calendar", "label": "Espaçar"}, {"icon": "unknown_icon", "label": "Sem ícone"}]},
            {"kind": "hierarchy", "root": {"label": "Memória", "icon": "brain", "children": [{"label": "Curto prazo", "icon": "clock"}, {"label": "Longo prazo", "icon": "books"}]}},
            {"kind": "comparison", "columns": [{"title": "Reler", "icon": "eye"}, {"title": "Testar-se", "icon": "question"}], "rows": [{"label": "Sensação", "values": ["Fluência", "Esforço"]}]},
            {"kind": "timeline", "events": [{"date": "1885", "label": "Ebbinghaus", "icon": "person"}, {"date": "2006", "label": "Efeito de testagem", "icon": "science"}]}
        ]"""
        val visuals = app.mnemosyne.coursepackage.PackageFormat.strictJson.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(app.mnemosyne.coursepackage.model.Visual.serializer()), json,
        )
        val showSheet = androidx.compose.runtime.mutableStateOf(true)
        themed {
            androidx.compose.foundation.layout.Column(
                androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(20.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(28.dp),
            ) {
                if (showSheet.value) app.mnemosyne.ui.visual.VisualView(app.mnemosyne.coursepackage.model.VisualBlock("Todos os ícones", sheet))
                else visuals.forEach { app.mnemosyne.ui.visual.VisualView(app.mnemosyne.coursepackage.model.VisualBlock("Visual", it)) }
            }
        }
        shot("40_icon_library")
        compose.runOnIdle { showSheet.value = false }
        shot("41_icons_visuals")
    }

    /** Walks every card of every lesson of the demo, answering questions along the way. */
    @Test
    fun readerRendersEveryCardOfTheDemo() {
        importDemo()
        val lessons = listOf("esquecer-e-normal", "recuperar-para-lembrar", "espacar-e-intercalar", "explicar-conferir-calibrar")
        var lessonIndex = 0
        themed {
            val id = lessons[currentLesson.intValue]
            androidx.compose.runtime.key(id) {
                ReaderScreen(demoId, id, null, onClose = {}, openLesson = { next -> currentLesson.intValue = lessons.indexOf(next) }, makeFlashcard = {})
            }
        }
        for (lessonId in lessons) {
            compose.runOnIdle { currentLesson.intValue = lessons.indexOf(lessonId) }
            waitForText(" de ")
            val total = runBlocking { db.contentDao().getCards(demoId, lessonId).size }
            for (page in 0 until total) {
                waitForText("${page + 1} de $total")
                answerIfQuestion(lessonId, page)
                shot("10_l${lessonIndex + 1}_card_${(page + 1).toString().padStart(2, '0')}")
                visible(if (page == total - 1) "Concluir" else "Próximo", substring = true).performClick()
            }
            waitForText("AULA CONCLUÍDA", timeout = 5_000)
            visible("Bem").performClick()
            shot("10_l${lessonIndex + 1}_completed")
            lessonIndex++
        }
        // Completing the four lessons introduced all ten demo flashcards into review.
        val active = runBlocking { container.flashcards.all().first().count { it.phase != null } }
        assertEquals(10, active)
    }

    private val currentLesson = androidx.compose.runtime.mutableIntStateOf(0)

    /** First node with this text that is actually on screen (the pager composes neighbours too). */
    private fun visible(text: String, substring: Boolean = false): SemanticsNodeInteraction {
        compose.waitForIdle()
        val all = compose.onAllNodesWithText(text, substring = substring)
        val n = all.fetchSemanticsNodes().size
        for (i in 0 until n) if (all[i].isDisplayed()) return all[i]
        // Below the fold of the current card: scroll it into view (only when unambiguous).
        if (n == 1) return all[0].performScrollTo()
        throw AssertionError("No visible node with text \"$text\"")
    }

    /** Answers the current card, if it is a question, so the feedback state is exercised and captured. */
    private fun answerIfQuestion(lessonId: String, page: Int) {
        val type = runBlocking { db.contentDao().getCards(demoId, lessonId)[page].type }
        when (type) {
            "true_false" -> {
                visible("Falso").performClick()
                visible("Tenho certeza").performClick()
                visible("Verificar").performClick()
                waitForText("CORRETO")
            }
            "multiple_choice" -> {
                visible("Revisar o vocabulário", substring = true).performClick()
                visible("Verificar").performClick()
                waitForText("PARCIALMENTE CORRETO")
            }
            "ordering" -> {
                visible("Verificar").performClick()
                waitForText("Ordem correta")
            }
            "free_recall" -> {
                visible("Comparar com a resposta de referência").performClick()
                waitForText("RESPOSTA DE REFERÊNCIA")
                visible("Em parte").performClick()
            }
            "reflection" -> {
                visible("Mostrar uma pista").performClick()
                visible("Comparar com uma explicação de referência").performClick()
                waitForText("Uma boa explicação")
            }
            "single_choice" -> {
                // Pick the first option: right or wrong, both paths show feedback.
                val options = compose.onAllNodes(isSelectable() and isEnabled())
                val n = options.fetchSemanticsNodes().size
                (0 until n).first { options[it].isDisplayed() }.let { options[it].performClick() }
                visible("Verificar").performClick()
                compose.waitUntil(5_000) {
                    compose.onAllNodesWithText("CORRETO").fetchSemanticsNodes().isNotEmpty() ||
                        compose.onAllNodesWithText("AINDA NÃO").fetchSemanticsNodes().isNotEmpty()
                }
            }
        }
    }

    @Test
    fun reviewSession_progress_and_settings() {
        importDemo()
        runBlocking { container.study.completeLesson(demoId, "esquecer-e-normal") }

        themed { ReviewSessionScreen(onClose = {}) }
        waitForText("Mostrar resposta")
        shot("20_review_front")
        compose.onNodeWithText("Mostrar resposta").performClick()
        waitForText("Como foi lembrar?")
        shot("21_review_back")
        compose.onNodeWithText("Bom").performClick()
        waitForText("Mostrar resposta")
        compose.onNodeWithText("Mostrar resposta").performClick()
        compose.onNodeWithText("Errei").performClick()
        // A lapse comes back within minutes: the session waits instead of showing it early.
        waitForText("Pausa curta")
        shot("22_review_waiting")
    }

    @Test
    fun progressScreen_withSomeHistory() {
        importDemo()
        runBlocking { container.study.completeLesson(demoId, "esquecer-e-normal") }
        themed { ProgressScreen() }
        waitForText("Aulas concluídas".lowercase())
        shot("30_progress")
    }

    @Test
    fun library_search_and_flashcardFromCard() {
        importDemo()
        val editor = androidx.compose.runtime.mutableStateOf(false)
        themed {
            if (editor.value) app.mnemosyne.ui.review.FlashcardEditorScreen(null, demoId, "esquecer-e-normal", "l1-curva", onDone = {})
            else app.mnemosyne.ui.library.LibraryScreen(openAuthoring = {}, openCourse = {}, openCard = { _, _, _ -> })
        }
        waitForText("Fundamentos da memória")
        shot("60_library")

        compose.runOnIdle { editor.value = true }
        waitForText("CARTÃO DE ORIGEM", timeout = 10_000)
        shot("61_flashcard_from_card")
    }

    @Test
    fun settingsScreen_dark() {
        themed(dark = true) { SettingsScreen(onBack = {}) }
        waitForText("Retenção desejada")
        shot("40_settings_dark")
    }

    @Test
    fun readerDarkTheme_visualCards() {
        importDemo()
        themed(dark = true) {
            ReaderScreen(demoId, "explicar-conferir-calibrar", "l4-tecnicas", onClose = {}, openLesson = {}, makeFlashcard = {})
        }
        waitForText("Nem toda técnica")
        shot("50_dark_hierarchy")
        compose.onNodeWithContentDescription("Marcar este cartão").performClick()
        compose.onNodeWithContentDescription("Remover marcador").assertExists()
    }
}
