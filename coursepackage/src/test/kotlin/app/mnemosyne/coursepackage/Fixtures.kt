package app.mnemosyne.coursepackage

import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.imageio.ImageIO

object Fixtures {
    fun minimalCourse(
        formatVersion: String = "1.0",
        extraCourseFields: String = "",
        cards: String = DEFAULT_CARDS,
        sources: String = """[{"id":"s1","citation":"Autor, A. (2020). Título. Editora."}]""",
    ) = """
        {
          "format": "mnemosyne-course",
          "formatVersion": "$formatVersion",
          "id": "test.course",
          "title": "Curso de teste",
          "description": "Descrição.",
          "depth": "essential",
          "objectives": ["Entender o teste."],
          $extraCourseFields
          "modules": [
            {"id": "m1", "title": "Módulo", "lessons": [
              {"id": "l1", "title": "Aula", "cards": $cards}
            ]}
          ],
          "flashcards": [{"id": "f1", "front": "Pergunta?", "back": "Resposta.", "lessonId": "l1"}],
          "sources": $sources
        }
    """.trimIndent()

    const val DEFAULT_CARDS = """[
        {"id": "c1", "type": "content", "role": "concept", "title": "Ideia", "sourceIds": ["s1"],
         "blocks": [{"type": "paragraph", "text": "Um **conceito** importante."}]},
        {"id": "q1", "type": "single_choice", "prompt": "Qual?", "explanation": "Porque sim.",
         "options": [{"id": "a", "text": "Esta", "correct": true}, {"id": "b", "text": "Aquela"}]}
    ]"""

    fun tempDir(): File = Files.createTempDirectory("mn-test").toFile()

    fun writeJson(text: String): File = File(tempDir(), "course.json").apply { writeText(text) }

    fun zip(entries: Map<String, ByteArray>, method: Int = ZipEntry.DEFLATED): File {
        val file = File(tempDir(), "pkg.mnemosyne")
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.setMethod(method)
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return file
    }

    fun png(width: Int = 4, height: Int = 3): ByteArray {
        val img = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        return ByteArrayOutputStream().also { ImageIO.write(img, "png", it) }.toByteArray()
    }

    fun jpeg(width: Int = 5, height: Int = 7): ByteArray {
        val img = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        return ByteArrayOutputStream().also { ImageIO.write(img, "jpg", it) }.toByteArray()
    }
}
