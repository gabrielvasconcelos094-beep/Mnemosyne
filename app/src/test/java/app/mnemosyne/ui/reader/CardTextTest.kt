package app.mnemosyne.ui.reader

import app.mnemosyne.coursepackage.PackageFormat
import app.mnemosyne.coursepackage.model.Card
import app.mnemosyne.coursepackage.model.ContentCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardTextTest {
    private fun card(json: String) = PackageFormat.strictJson.decodeFromString(Card.serializer(), json)

    @Test
    fun `short cards are recognised by word count and block types`() {
        val short = card("""{"id":"a","type":"content","title":"T","blocks":[
            {"type":"paragraph","text":"A planta tira **carbono do ar**."},
            {"type":"visual","alt":"x","visual":{"kind":"icons","items":[{"icon":"leaf"}]}}]}""") as ContentCard
        assertTrue(short.isShort())
        val long = card("""{"id":"b","type":"content","blocks":[{"type":"paragraph","text":"${"palavra ".repeat(SHORT_CARD_WORDS + 1)}"}]}""") as ContentCard
        assertFalse(long.isShort())
        val withList = card("""{"id":"c","type":"content","blocks":[{"type":"paragraph","text":"Curto."},{"type":"list","items":["um"]}]}""") as ContentCard
        assertFalse(withList.isShort())
    }

    @Test
    fun `spoken text drops markup, uses alt text and never reveals ordering answers`() {
        val content = card("""{"id":"a","type":"content","title":"Carbono","blocks":[
            {"type":"paragraph","text":"Vem do **ar**"},
            {"type":"visual","alt":"Luz mais água","visual":{"kind":"icons","items":[{"icon":"sun"}]}}]}""")
        assertEquals("Carbono.\nVem do ar.\nLuz mais água.", CardSpeaker.textOf(content))
        val ordering = card("""{"id":"o","type":"ordering","prompt":"Ordene as etapas:","items":[{"id":"1","text":"Primeiro"},{"id":"2","text":"Segundo"}]}""")
        assertEquals("Ordene as etapas:", CardSpeaker.textOf(ordering))
    }
}
