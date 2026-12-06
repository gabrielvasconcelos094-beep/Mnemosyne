package app.mnemosyne.ui.reader

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.mnemosyne.coursepackage.model.*
import java.util.Locale

/**
 * Reads a card aloud with the device's own text-to-speech engine, in the course language.
 * Offline when the engine has the voice installed; the app sends nothing anywhere.
 */
class CardSpeaker(context: Context) {
    enum class Result { STARTED, NOT_READY, NO_VOICE }

    var speaking by mutableStateOf(false)
        private set
    private var ready = false
    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        ready = status == TextToSpeech.SUCCESS
    }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) { speaking = true }
            override fun onDone(utteranceId: String?) { speaking = false }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { speaking = false }
            override fun onStop(utteranceId: String?, interrupted: Boolean) { speaking = false }
        })
    }

    fun speak(text: String, languageTag: String): Result {
        if (!ready) return Result.NOT_READY
        val available = tts.setLanguage(Locale.forLanguageTag(languageTag))
        if (available == TextToSpeech.LANG_MISSING_DATA || available == TextToSpeech.LANG_NOT_SUPPORTED) return Result.NO_VOICE
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "card")
        speaking = true
        return Result.STARTED
    }

    fun stop() {
        if (speaking) tts.stop()
        speaking = false
    }

    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }

    companion object {
        private val MARKUP = Regex("""\*{1,2}""")

        private fun clean(text: String) = MARKUP.replace(text, "").trim()

        /** Text of a card in reading order, without markup; visuals contribute their alt text. */
        fun textOf(card: Card): String {
            val parts = mutableListOf<String>()
            fun blocks(list: List<Block>) = list.forEach { b ->
                when (b) {
                    is HeadingBlock -> parts += b.text
                    is ParagraphBlock -> parts += b.text
                    is ListBlock -> parts += b.items
                    is QuoteBlock -> { parts += b.text; b.attribution?.let { parts += it } }
                    is DefinitionBlock -> { parts += b.term; parts += b.text }
                    is CalloutBlock -> { b.title?.let { parts += it }; parts += b.text }
                    is ImageBlock -> parts += b.alt
                    is VisualBlock -> parts += b.alt
                }
            }
            when (card) {
                is ContentCard -> { card.title?.let { parts += it }; blocks(card.blocks) }
                is SingleChoiceCard -> { blocks(card.context); parts += card.prompt; parts += card.options.map { it.text } }
                is MultipleChoiceCard -> { blocks(card.context); parts += card.prompt; parts += card.options.map { it.text } }
                is TrueFalseCard -> { blocks(card.context); parts += card.prompt }
                is OrderingCard -> { blocks(card.context); parts += card.prompt }
                is FreeRecallCard -> { blocks(card.context); parts += card.prompt }
                is ReflectionCard -> { blocks(card.context); parts += card.prompt }
            }
            return parts.map(::clean).filter { it.isNotEmpty() }
                .joinToString("\n") { if (it.last() in ".!?:;…") it else "$it." }
        }
    }
}
