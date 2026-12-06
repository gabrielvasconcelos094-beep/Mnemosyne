package app.mnemosyne.coursepackage

import app.mnemosyne.coursepackage.security.ImageHeaders
import app.mnemosyne.coursepackage.security.JsonDepth
import app.mnemosyne.coursepackage.security.SafePaths
import app.mnemosyne.coursepackage.text.InlineMarkup
import app.mnemosyne.coursepackage.text.PathData
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UtilitiesTest {

    @Test
    fun `safe paths accept normal names and reject traversal`() {
        assertEquals("assets/img/a-1.png", SafePaths.normalize("assets/img/a-1.png"))
        assertEquals("assets", SafePaths.normalize("assets/"))
        for (bad in listOf("../a", "a/../b", "/a", "a\\b", "C:a", "a//b", "./a", "a b.png", "", "a/\u0000.png", "ação.png")) {
            assertNull(bad, SafePaths.normalize(bad))
        }
    }

    @Test
    fun `image headers detect type and size`() {
        assertEquals(ImageHeaders.Info(ImageHeaders.Type.PNG, 4, 3), ImageHeaders.inspect(Fixtures.png(4, 3)))
        assertEquals(ImageHeaders.Info(ImageHeaders.Type.JPEG, 5, 7), ImageHeaders.inspect(Fixtures.jpeg(5, 7)))
        assertNull(ImageHeaders.inspect("GIF89a.........................".toByteArray()))
    }

    @Test
    fun `webp vp8x header`() {
        val b = ByteArray(32)
        "RIFF".toByteArray().copyInto(b, 0)
        "WEBP".toByteArray().copyInto(b, 8)
        "VP8X".toByteArray().copyInto(b, 12)
        // width-1 = 799 (0x31F), height-1 = 599 (0x257), little endian 24-bit
        b[24] = 0x1F; b[25] = 0x03; b[26] = 0
        b[27] = 0x57; b[28] = 0x02; b[29] = 0
        assertEquals(ImageHeaders.Info(ImageHeaders.Type.WEBP, 800, 600), ImageHeaders.inspect(b))
    }

    @Test
    fun `json depth ignores brackets inside strings`() {
        assertEquals(2, JsonDepth.maxDepth("""{"a":[1,"[[[{"]}"""))
        assertEquals(0, JsonDepth.maxDepth("\"x\""))
    }

    @Test
    fun `inline markup parses bold and italic`() {
        val spans = InlineMarkup.parse("Um **conceito** e *ênfase*, \\*literal\\*, * solto")
        assertEquals("Um conceito e ênfase, *literal*, * solto", spans.joinToString("") { it.text })
        assertTrue(spans.any { it.text == "conceito" && it.bold && !it.italic })
        assertTrue(spans.any { it.text == "ênfase" && it.italic })
        assertEquals("a **b", InlineMarkup.plain("a **b"))
        assertTrue(InlineMarkup.parse("***x***").any { it.bold && it.italic && it.text == "x" })
    }

    @Test
    fun `path data parser`() {
        val segs = PathData.parse("M10 20 L30,40 50 60 C1 2 3 4 5 6 Z")
        assertEquals(listOf('M', 'L', 'L', 'C', 'Z'), segs.map { it.command })
        assertEquals(listOf(-1.5, 2e3), PathData.parse("M-1.5 2e3").first().args)
        val bad = listOf("L1 2", "M1", "M1 2 <script>", "M 1 2 X 3", "", "M1 2 Z 3")
        for (d in bad) {
            try { PathData.parse(d); throw AssertionError("accepted $d") } catch (_: PathData.PathDataException) {}
        }
    }

    @Test
    fun `migrator applies registered steps`() {
        val step = object : PackageMigration {
            override val from = FormatVersion(0, 9)
            override val to = FormatVersion(1, 0)
            override fun migrate(document: JsonObject) = JsonObject(
                document.toMutableMap().apply {
                    put("formatVersion", JsonPrimitive("1.0"))
                    put("depth", remove("level") ?: JsonPrimitive("essential"))
                },
            )
        }
        val doc = PackageFormat.strictJson.parseToJsonElement("""{"formatVersion":"0.9","level":"advanced"}""").jsonObject
        val outcome = PackageMigrator(listOf(step)).migrate(doc) as MigrationOutcome.Ready
        assertEquals(FormatVersion(1, 0), outcome.version)
        assertEquals("advanced", (outcome.document["depth"] as JsonPrimitive).content)
        assertEquals(listOf("0.9 → 1.0"), outcome.appliedSteps)
    }

    @Test
    fun `migrator rejects old major without migration and invalid versions`() {
        fun outcome(v: String) = PackageMigrator().migrate(PackageFormat.strictJson.parseToJsonElement("""{"formatVersion":"$v"}""").jsonObject)
        assertTrue(outcome("0.9") is MigrationOutcome.Unsupported)
        assertTrue(outcome("one") is MigrationOutcome.Unsupported)
        assertTrue(outcome("1.0") is MigrationOutcome.Ready)
    }
}
