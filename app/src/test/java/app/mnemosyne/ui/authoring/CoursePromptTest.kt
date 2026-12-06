package app.mnemosyne.ui.authoring

import app.mnemosyne.coursepackage.Issue
import app.mnemosyne.coursepackage.PackageReader
import app.mnemosyne.coursepackage.Severity
import app.mnemosyne.coursepackage.model.Block
import app.mnemosyne.coursepackage.model.CalloutKind
import app.mnemosyne.coursepackage.model.Card
import app.mnemosyne.coursepackage.model.CardRole
import app.mnemosyne.coursepackage.model.CanvasElement
import app.mnemosyne.coursepackage.model.Depth
import app.mnemosyne.coursepackage.model.IconConnector
import app.mnemosyne.coursepackage.model.IconLibrary
import app.mnemosyne.coursepackage.model.KnownCategories
import app.mnemosyne.coursepackage.model.QuestionPurpose
import app.mnemosyne.coursepackage.model.SourceType
import app.mnemosyne.coursepackage.model.Tone
import app.mnemosyne.coursepackage.model.Visual
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.elementNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * The in-app prompt is the format documentation an external AI actually sees. These tests
 * keep it in step with the package model: every type is described, and the embedded
 * example is a valid package.
 */
class CoursePromptTest {
    private val template = File("src/main/assets/authoring/prompt.txt").readText()

    /** Serial names of the subclasses of a sealed, polymorphic type. */
    private fun subtypes(serializer: KSerializer<*>) = serializer.descriptor.getElementDescriptor(1).elementNames.toList()

    @Test
    fun `every type and enum value of the format is mentioned`() {
        val names = buildList {
            addAll(subtypes(Card.serializer()))
            addAll(subtypes(Block.serializer()))
            addAll(subtypes(Visual.serializer()))
            addAll(subtypes(CanvasElement.serializer()))
            addAll(Tone.serializer().descriptor.elementNames)
            addAll(CardRole.serializer().descriptor.elementNames)
            addAll(QuestionPurpose.serializer().descriptor.elementNames)
            addAll(Depth.serializer().descriptor.elementNames)
            addAll(CalloutKind.serializer().descriptor.elementNames)
            addAll(SourceType.serializer().descriptor.elementNames)
            addAll(KnownCategories.keys)
            addAll(IconConnector.serializer().descriptor.elementNames)
        }
        assertTrue(names.size > 50)
        val missing = names.filter { "\"$it\"" !in template }
        assertTrue("Ausentes do prompt: $missing", missing.isEmpty())
    }

    @Test
    fun `every built-in icon is listed and the list has nothing else`() {
        val listed = template.substringAfter("Ícones disponíveis (use exatamente estes nomes): ").substringBefore(".\n")
            .split(", ").toSet()
        assertEquals(IconLibrary.names, listed)
    }

    @Test
    fun `language and image options reach the prompt`() {
        val text = CoursePrompt.build(
            template,
            CoursePrompt.Request(
                topic = "Cell biology",
                language = CoursePrompt.Language.EN_GB,
                languageLevel = CoursePrompt.LanguageLevel.BEGINNER,
                explanation = CoursePrompt.Explanation.TECHNICAL,
                cardLength = CoursePrompt.CardLength.LONG,
                images = CoursePrompt.Images.FILES,
            ),
        )
        assertTrue(text.contains("Idioma: en-GB"))
        assertTrue(text.contains("\"language\": \"en-GB\""))
        assertTrue(text.contains("nível A2"))
        assertTrue(text.contains("Explicação (como escrever): técnica"))
        assertTrue(text.contains("Tamanho dos cartões: longos"))
        assertTrue(text.contains("curso.mnemosyne"))
        val portuguese = CoursePrompt.build(template, CoursePrompt.Request(topic = "x", languageLevel = CoursePrompt.LanguageLevel.BEGINNER))
        assertFalse("o nível só vale para outro idioma", portuguese.contains("Estou aprendendo"))
        assertTrue(portuguese.contains("NÃO use o bloco \"image\""))
    }

    @Test
    fun `the example embedded in the prompt is a valid package without warnings`() {
        val json = template.substringAfter("== EXEMPLO").substringAfter("```json").substringBefore("```")
        val file = Files.createTempFile("prompt-example", ".json").toFile().apply { writeText(json); deleteOnExit() }
        val result = PackageReader().read(file, Files.createTempDirectory("assets").toFile())
        assertTrue(result.issues.joinToString("\n"), result is PackageReader.Result.Success)
        assertTrue(result.issues.joinToString("\n"), result.issues.isEmpty())
    }

    @Test
    fun `build fills every placeholder`() {
        val text = CoursePrompt.build(template, CoursePrompt.Request(topic = "Roma antiga", depth = CoursePrompt.Depth.ADVANCED))
        assertFalse(text.contains("{{"))
        assertTrue(text.contains("Assunto ou material: Roma antiga"))
        assertTrue(text.contains("Profundidade (quanto do assunto): advanced"))
        assertTrue(text.contains("Explicação (como escrever): acessível"))
        assertTrue(text.contains("Tamanho dos cartões: curtos"))
        val defaults = CoursePrompt.build(template, CoursePrompt.Request(topic = " "))
        assertTrue(defaults.contains("o material que anexei"))
    }

    @Test
    fun `json is extracted from a pasted chat answer`() {
        val answer = "Claro! Aqui está:\n```json\n{\"a\": {\"b\": 1}}\n```\nBons estudos."
        assertEquals("{\"a\": {\"b\": 1}}", CoursePrompt.extractJson(answer))
        assertNull(CoursePrompt.extractJson("sem json aqui"))
        assertNull(CoursePrompt.extractJson("} {"))
    }

    @Test
    fun `fix request lists every problem with its location`() {
        val text = CoursePrompt.fixRequest(
            listOf(Issue(Severity.ERROR, "question.single_correct", "\$.modules[0].lessons[0].cards[1].options", "Escolha única precisa de exatamente uma opção correta; há 2.")),
            listOf(Issue(Severity.WARNING, "pedagogy.no_feedback", "\$.modules[0].lessons[0].cards[2]", "Pergunta sem explicação.")),
        )
        assertTrue(text.contains("cards[1].options → Escolha única"))
        assertTrue(text.contains("Observações"))
        assertTrue(text.contains("course.json completo"))
    }
}
