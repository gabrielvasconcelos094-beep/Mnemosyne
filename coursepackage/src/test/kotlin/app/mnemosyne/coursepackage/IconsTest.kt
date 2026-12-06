package app.mnemosyne.coursepackage

import app.mnemosyne.coursepackage.model.ContentCard
import app.mnemosyne.coursepackage.model.FlowVisual
import app.mnemosyne.coursepackage.model.IconConnector
import app.mnemosyne.coursepackage.model.IconLibrary
import app.mnemosyne.coursepackage.model.IconsVisual
import app.mnemosyne.coursepackage.model.VisualBlock
import app.mnemosyne.coursepackage.text.PathData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IconsTest {
    private val reader = PackageReader()

    private fun readCards(cards: String, formatVersion: String = "1.1") =
        reader.read(Fixtures.writeJson(Fixtures.minimalCourse(formatVersion = formatVersion, cards = cards)), Fixtures.tempDir())

    private fun visualCard(visual: String) = """[
        {"id": "c1", "type": "content", "sourceIds": ["s1"], "blocks": [{"type": "visual", "alt": "Desenho", "visual": $visual}]},
        {"id": "q1", "type": "true_false", "prompt": "Sim?", "answer": true, "explanation": "Porque sim."}
    ]"""

    @Test
    fun `every built-in icon is valid path data inside the symbol grid`() {
        assertTrue(IconLibrary.names.size >= 100)
        for (name in IconLibrary.names) {
            assertTrue(name, name.matches(Regex("[a-z][a-z_]*")))
            val segments = PathData.parse(IconLibrary.path(name)!!)
            assertTrue(name, segments.isNotEmpty())
        }
    }

    @Test
    fun `icons visual with connector is read`() {
        val result = readCards(visualCard("""{"kind": "icons", "connector": "plus", "items": [
            {"icon": "sun", "label": "Luz"}, {"icon": "water", "label": "Água", "tone": "sky"}]}"""))
        assertTrue(result.toString(), result is PackageReader.Result.Success)
        val course = (result as PackageReader.Result.Success).course
        val visual = ((course.modules[0].lessons[0].cards[0] as ContentCard).blocks[0] as VisualBlock).visual as IconsVisual
        assertEquals(IconConnector.PLUS, visual.connector)
        assertEquals(listOf("sun", "water"), visual.items.map { it.icon })
        assertTrue(result.issues.none { it.code.startsWith("visual") })
    }

    @Test
    fun `unknown icon names are warnings, not errors`() {
        val result = readCards(visualCard("""{"kind": "flow", "steps": [
            {"label": "A", "icon": "brain"}, {"label": "B", "icon": "brain_with_gears"}]}"""))
        assertTrue(result.toString(), result is PackageReader.Result.Success)
        val warning = result.issues.single { it.code == "visual.icon_unknown" }
        assertTrue(warning.path, warning.path.endsWith("steps[1].icon"))
        val flow = (((result as PackageReader.Result.Success).course.modules[0].lessons[0].cards[0] as ContentCard).blocks[0] as VisualBlock).visual as FlowVisual
        assertEquals("brain", flow.steps[0].icon)
    }

    @Test
    fun `connector needs two to four items`() {
        val five = (1..5).joinToString(",") { """{"icon": "star"}""" }
        val result = readCards(visualCard("""{"kind": "icons", "connector": "arrow", "items": [$five]}"""))
        assertTrue(result is PackageReader.Result.Failure)
        assertTrue(result.issues.any { it.code == "visual.count" })
    }

    @Test
    fun `canvas accepts icon elements and checks their size`() {
        val ok = readCards(visualCard("""{"kind": "canvas", "width": 200, "height": 100, "elements": [
            {"shape": "icon", "name": "person", "x": 10, "y": 10, "size": 60, "tone": "plum"}]}"""))
        assertTrue(ok.toString(), ok is PackageReader.Result.Success)
        val bad = readCards(visualCard("""{"kind": "canvas", "width": 200, "height": 100, "elements": [
            {"shape": "icon", "name": "person", "x": 10, "y": 10, "size": 0}]}"""))
        assertTrue(bad is PackageReader.Result.Failure)
    }

    @Test
    fun `format 1_0 packages are still read`() {
        assertTrue(readCards(visualCard("""{"kind": "icons", "items": [{"icon": "book"}]}"""), formatVersion = "1.0") is PackageReader.Result.Success)
    }
}
