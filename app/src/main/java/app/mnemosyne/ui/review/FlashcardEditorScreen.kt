package app.mnemosyne.ui.review

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mnemosyne.AppContainer
import app.mnemosyne.coursepackage.text.InlineMarkup
import app.mnemosyne.data.CourseMapping
import app.mnemosyne.ui.LocalContainer
import app.mnemosyne.ui.components.Kicker
import kotlinx.coroutines.launch

const val FLASHCARD_FRONT_MAX = 500
const val FLASHCARD_BACK_MAX = 2_000

class FlashcardEditorViewModel(
    private val c: AppContainer,
    private val flashcardId: String?,
    private val courseId: String?,
    private val lessonId: String?,
    private val cardId: String?,
) : ViewModel() {
    var front by mutableStateOf("")
    var back by mutableStateOf("")
    var explanation by mutableStateOf("")
    var sourceText by mutableStateOf<String?>(null)
        private set
    var sourceCourse by mutableStateOf<String?>(null)
        private set
    var loaded by mutableStateOf(false)
        private set
    val isNew get() = flashcardId == null
    private var resolvedCourseId = courseId
    private var resolvedLessonId = lessonId
    private var resolvedCardId = cardId

    init {
        viewModelScope.launch {
            val existing = flashcardId?.let { c.flashcards.get(it) }
            if (existing != null) {
                front = existing.front; back = existing.back; explanation = existing.explanation.orEmpty()
                resolvedCourseId = existing.courseId; resolvedLessonId = existing.lessonId; resolvedCardId = existing.sourceCardId
            }
            val cid = resolvedCourseId
            val card = if (cid != null && resolvedCardId != null) c.database.contentDao().getCard(cid, resolvedCardId!!) else null
            if (card != null) {
                val decoded = CourseMapping.decodeCard(card.json)
                sourceText = InlineMarkup.plain(card.searchText).take(1_500)
                sourceCourse = c.database.contentDao().getCourse(card.courseId)?.title
                if (existing == null) front = InlineMarkup.plain(CourseMapping.headline(decoded)).take(FLASHCARD_FRONT_MAX)
            }
            loaded = true
        }
    }

    val valid get() = front.isNotBlank() && back.isNotBlank()

    fun save(done: () -> Unit) {
        if (!valid) return
        viewModelScope.launch {
            c.flashcards.save(flashcardId, front, back, explanation, resolvedCourseId, resolvedLessonId, resolvedCardId)
            done()
        }
    }

    fun delete(done: () -> Unit) {
        val id = flashcardId ?: return
        viewModelScope.launch { c.flashcards.delete(id); done() }
    }
}

@Composable
fun FlashcardEditorScreen(flashcardId: String?, courseId: String?, lessonId: String?, cardId: String?, onDone: () -> Unit) {
    val container = LocalContainer.current
    val vm: FlashcardEditorViewModel = viewModel(key = "editor/$flashcardId/$cardId") {
        FlashcardEditorViewModel(container, flashcardId, courseId, lessonId, cardId)
    }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar sem salvar") }
            Text(if (vm.isNew) "Novo flashcard" else "Editar flashcard", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (!vm.isNew) TextButton(onClick = { confirmDelete = true }) { Text("Excluir") }
            TextButton(onClick = { vm.save(onDone) }, enabled = vm.valid) { Text("Salvar") }
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .widthIn(max = 640.dp),
        ) {
            vm.sourceText?.let { text ->
                Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Kicker("Cartão de origem" + (vm.sourceCourse?.let { " · $it" } ?: ""))
                        Spacer(Modifier.height(6.dp))
                        Text(text, style = MaterialTheme.typography.bodySmall, maxLines = 10, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            Text(
                "Formule a pergunta e a resposta com suas palavras. Uma pergunta específica, com uma resposta curta, é mais fácil de revisar do que um parágrafo inteiro.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = vm.front,
                onValueChange = { vm.front = it.take(FLASHCARD_FRONT_MAX) },
                label = { Text("Frente (pergunta)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = vm.back,
                onValueChange = { vm.back = it.take(FLASHCARD_BACK_MAX) },
                label = { Text("Verso (resposta)") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = vm.explanation,
                onValueChange = { vm.explanation = it.take(FLASHCARD_BACK_MAX) },
                label = { Text("Explicação ou exemplo (opcional)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(20.dp))
            Button(onClick = { vm.save(onDone) }, enabled = vm.valid, modifier = Modifier.fillMaxWidth()) { Text("Salvar") }
            if (vm.isNew) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Flashcards criados por você entram na revisão imediatamente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Excluir flashcard?") },
            text = { Text("O histórico de revisões deste flashcard também será apagado.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete(onDone) }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}
