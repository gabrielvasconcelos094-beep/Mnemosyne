package app.mnemosyne.coursepackage

import app.mnemosyne.coursepackage.model.ContentCard
import app.mnemosyne.coursepackage.model.ImageBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PackageReaderTest {
    private val reader = PackageReader()

    private fun read(file: File) = reader.read(file, Fixtures.tempDir())

    private fun PackageReader.Result.codes() = issues.map { it.code }

    private fun assertFailsWith(result: PackageReader.Result, code: String) {
        assertTrue("expected failure, got $result", result is PackageReader.Result.Failure)
        assertTrue("expected $code in ${result.codes()}", code in result.codes())
    }

    @Test
    fun `reads a bare course json`() {
        val result = read(Fixtures.writeJson(Fixtures.minimalCourse()))
        assertTrue(result.toString(), result is PackageReader.Result.Success)
        val course = (result as PackageReader.Result.Success).course
        assertEquals("test.course", course.id)
        assertEquals(2, course.modules[0].lessons[0].cards.size)
    }

    @Test
    fun `accepts utf8 bom`() {
        val file = Fixtures.writeJson("\uFEFF" + Fixtures.minimalCourse())
        assertTrue(read(file) is PackageReader.Result.Success)
    }

    @Test
    fun `reads zip with assets and writes them inside the target dir`() {
        val cards = """[{"id":"c1","type":"content","blocks":[{"type":"image","src":"assets/img/a.png","alt":"Figura"}]},
            {"id":"q1","type":"true_false","prompt":"Sim?","answer":true,"explanation":"Sim."}]"""
        val zip = Fixtures.zip(
            mapOf(
                "course.json" to Fixtures.minimalCourse(cards = cards, sources = "[]").toByteArray(),
                "assets/img/a.png" to Fixtures.png(),
            ),
        )
        val target = Fixtures.tempDir()
        val result = reader.read(zip, target)
        assertTrue(result.toString(), result is PackageReader.Result.Success)
        result as PackageReader.Result.Success
        assertEquals(setOf("assets/img/a.png"), result.assets)
        assertTrue(File(target, "assets/img/a.png").isFile)
        val block = (result.course.modules[0].lessons[0].cards[0] as ContentCard).blocks[0] as ImageBlock
        assertEquals("assets/img/a.png", block.src)
    }

    @Test
    fun `accepts a zipped folder`() {
        val zip = Fixtures.zip(
            mapOf(
                "my-course/course.json" to Fixtures.minimalCourse().toByteArray(),
                "__MACOSX/my-course/._course.json" to byteArrayOf(1, 2, 3),
            ),
        )
        assertTrue(read(zip) is PackageReader.Result.Success)
    }

    @Test
    fun `rejects zip slip paths`() {
        val zip = Fixtures.zip(
            mapOf(
                "course.json" to Fixtures.minimalCourse().toByteArray(),
                "assets/../../evil.png" to Fixtures.png(),
            ),
        )
        assertFailsWith(read(zip), "zip.unsafe_path")
    }

    @Test
    fun `rejects absolute and backslash paths`() {
        for (name in listOf("/etc/passwd", "assets\\..\\x.png", "C:/x.png")) {
            val zip = Fixtures.zip(mapOf("course.json" to Fixtures.minimalCourse().toByteArray(), name to Fixtures.png()))
            assertFailsWith(read(zip), "zip.unsafe_path")
        }
    }

    @Test
    fun `rejects decompression bombs`() {
        val bomb = ByteArray(30 * 1024 * 1024) // 30 MB of zeros compresses to ~30 KB
        val zip = Fixtures.zip(mapOf("course.json" to Fixtures.minimalCourse().toByteArray(), "assets/big.png" to bomb))
        assertFailsWith(read(zip), "limit.entry_size")

        val smallLimits = PackageReader(PackageLimits(maxAssetBytes = 100L * 1024 * 1024))
        val ratioZip = Fixtures.zip(mapOf("course.json" to Fixtures.minimalCourse().toByteArray(), "assets/big.png" to ByteArray(5 * 1024 * 1024)))
        val result = smallLimits.read(ratioZip, Fixtures.tempDir())
        assertFailsWith(result, "zip.bomb")
    }

    @Test
    fun `rejects files that are not what their extension says`() {
        val cards = """[{"id":"c1","type":"content","blocks":[{"type":"image","src":"assets/a.png","alt":"x"}]}]"""
        val zip = Fixtures.zip(
            mapOf(
                "course.json" to Fixtures.minimalCourse(cards = cards, sources = "[]").toByteArray(),
                "assets/a.png" to "<svg onload=alert(1)>".toByteArray(),
            ),
        )
        val result = read(zip)
        assertFailsWith(result, "asset.content")
        assertTrue("asset.missing" in result.codes())
    }

    @Test
    fun `ignores disallowed file types with a warning`() {
        val zip = Fixtures.zip(
            mapOf(
                "course.json" to Fixtures.minimalCourse().toByteArray(),
                "assets/script.js" to "alert(1)".toByteArray(),
                "assets/drawing.svg" to "<svg/>".toByteArray(),
            ),
        )
        val result = read(zip)
        assertTrue(result is PackageReader.Result.Success)
        assertEquals(2, result.issues.count { it.code == "asset.ignored_type" })
    }

    @Test
    fun `rejects oversized image dimensions`() {
        val cards = """[{"id":"c1","type":"content","blocks":[{"type":"image","src":"assets/a.png","alt":"x"}]}]"""
        val zip = Fixtures.zip(mapOf("course.json" to Fixtures.minimalCourse(cards = cards, sources = "[]").toByteArray(), "assets/a.png" to Fixtures.png(9000, 2)))
        assertFailsWith(read(zip), "asset.dimensions")
    }

    @Test
    fun `rejects duplicate entries`() {
        // ZipOutputStream refuses exact duplicates, so use names differing only in case.
        val zip = Fixtures.zip(mapOf("course.json" to Fixtures.minimalCourse().toByteArray(), "assets/A.png" to Fixtures.png(), "assets/a.png" to Fixtures.png()))
        assertFailsWith(read(zip), "zip.duplicate")
    }

    @Test
    fun `rejects garbage and corrupt archives`() {
        val garbage = File(Fixtures.tempDir(), "x.mnemosyne").apply { writeBytes(byteArrayOf(0, 1, 2, 3, 4, 5)) }
        assertFailsWith(read(garbage), "format.unknown")
        val corrupt = File(Fixtures.tempDir(), "y.mnemosyne").apply { writeBytes(byteArrayOf('P'.code.toByte(), 'K'.code.toByte(), 3, 4, 9, 9, 9, 9, 9)) }
        assertTrue(read(corrupt) is PackageReader.Result.Failure)
    }

    @Test
    fun `rejects deeply nested json before parsing`() {
        val nested = "{\"a\":" + "[".repeat(500) + "]".repeat(500) + "}"
        assertFailsWith(read(Fixtures.writeJson(nested)), "json.depth")
    }

    @Test
    fun `reports syntax errors`() {
        assertFailsWith(read(Fixtures.writeJson("{\"format\": ")), "json.syntax")
    }

    @Test
    fun `unknown keys are errors with a readable message`() {
        val json = Fixtures.minimalCourse(extraCourseFields = "\"descripton\": \"typo\",")
        val result = read(Fixtures.writeJson(json))
        assertFailsWith(result, "json.structure")
        assertTrue(result.issues.first().message, result.issues.first().message.contains("descripton"))
    }

    @Test
    fun `unknown card types are rejected`() {
        val cards = """[{"id":"c1","type":"html","html":"<script></script>"}]"""
        val result = read(Fixtures.writeJson(Fixtures.minimalCourse(cards = cards)))
        assertFailsWith(result, "json.structure")
        assertTrue(result.issues.first().message, result.issues.first().message.contains("html"))
    }

    @Test
    fun `missing required fields are reported`() {
        val json = Fixtures.minimalCourse().replace("\"title\": \"Curso de teste\",", "")
        val result = read(Fixtures.writeJson(json))
        assertFailsWith(result, "json.structure")
        assertTrue(result.issues.first().message, result.issues.first().message.contains("title"))
    }

    @Test
    fun `newer major version is refused, newer minor is read leniently`() {
        assertFailsWith(read(Fixtures.writeJson(Fixtures.minimalCourse(formatVersion = "2.0"))), "format.version.newer")

        val newer = Fixtures.minimalCourse(formatVersion = "1.7", extraCourseFields = "\"futureField\": 1,")
        val result = read(Fixtures.writeJson(newer))
        assertTrue(result.toString(), result is PackageReader.Result.Success)
        assertTrue("format.newer_minor" in result.codes())
    }

    @Test
    fun `semantic errors block the import`() {
        val cards = """[{"id":"q1","type":"single_choice","prompt":"?","options":[{"id":"a","text":"A","correct":true},{"id":"b","text":"B","correct":true}]},
            {"id":"q1","type":"content","title":"dup","sourceIds":["nope"]}]"""
        val result = read(Fixtures.writeJson(Fixtures.minimalCourse(cards = cards)))
        assertTrue(result is PackageReader.Result.Failure)
        val codes = result.codes()
        assertTrue(codes.toString(), "question.single_correct" in codes)
        assertTrue(codes.toString(), "id.duplicate" in codes)
        assertTrue(codes.toString(), "ref.source" in codes)
    }

    @Test
    fun `image referenced by a bare json is reported as missing`() {
        val cards = """[{"id":"c1","type":"content","blocks":[{"type":"image","src":"assets/a.png","alt":"x"}]}]"""
        assertFailsWith(read(Fixtures.writeJson(Fixtures.minimalCourse(cards = cards, sources = "[]"))), "asset.missing")
    }

    @Test
    fun `the demo course in examples is valid`() {
        val demo = File("../examples/demo-course/course.json")
        assertTrue("examples/demo-course/course.json não encontrado", demo.exists())
        val dir = demo.parentFile
        val entries = dir.walkTopDown().filter { it.isFile }.associate { it.relativeTo(dir).invariantSeparatorsPath to it.readBytes() }
        val result = read(Fixtures.zip(entries))
        assertTrue(result.issues.joinToString("\n"), result is PackageReader.Result.Success)
        // The demo is the reference example for authors: it must not produce any warning.
        assertTrue(result.issues.joinToString("\n"), result.issues.isEmpty())
    }

    @Test
    fun `the minimal example in the specification is valid as a bare json`() {
        val file = File("../examples/minimal-course/course.json")
        assertTrue("examples/minimal-course/course.json não encontrado", file.exists())
        val result = read(file)
        assertTrue(result.issues.joinToString("\n"), result is PackageReader.Result.Success)
        assertTrue(result.issues.joinToString("\n"), result.issues.isEmpty())
    }
}
