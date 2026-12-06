package app.mnemosyne.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mnemosyne.AppContainer
import app.mnemosyne.coursepackage.model.Tone
import app.mnemosyne.data.db.CourseSummaryRow
import app.mnemosyne.srs.formatInterval
import app.mnemosyne.ui.LocalContainer
import app.mnemosyne.ui.LocalImport
import app.mnemosyne.ui.components.CoverArt
import app.mnemosyne.ui.components.EmptyState
import app.mnemosyne.ui.components.Kicker
import app.mnemosyne.ui.components.MetaRow
import app.mnemosyne.ui.components.ProgressLine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import java.time.Instant

data class ContinueItem(
    val courseId: String, val courseTitle: String, val lessonId: String, val lessonTitle: String,
    val fraction: Float, val tone: String?, val completed: Boolean,
)

data class HomeState(
    val loaded: Boolean = false,
    val courses: List<CourseSummaryRow> = emptyList(),
    val resume: ContinueItem? = null,
    val due: Int = 0,
    val nextDue: Long? = null,
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class HomeViewModel(c: AppContainer) : ViewModel() {
    private val resume = c.study.latestProgress().flatMapLatest { p ->
        flow {
            if (p == null) { emit(null); return@flow }
            val course = c.database.contentDao().getCourse(p.courseId)
            val lesson = c.database.contentDao().getLesson(p.courseId, p.lessonId)
            if (course == null || lesson == null) { emit(null); return@flow }
            var target = lesson
            var completed = p.completedAt != null
            if (completed) {
                // Suggest the next lesson instead of the one just finished.
                val next = c.database.contentDao().getLessons(p.courseId).firstOrNull { it.position == lesson.position + 1 }
                if (next != null) { target = next; completed = false }
            }
            val fraction = if (target.id == lesson.id && !completed) (p.lastCardIndex + 1f) / lesson.cardCount.coerceAtLeast(1) else 0f
            emit(ContinueItem(course.id, course.title, target.id, target.title, fraction, course.coverTone, completed))
        }
    }

    val state = combine(c.library.courses(), resume, c.flashcards.dueCount(), c.flashcards.nextDue()) { courses, r, due, next ->
        HomeState(true, courses, r, due, next)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())
}

@Composable
fun HomeScreen(
    openCourse: (String) -> Unit,
    openLesson: (String, String) -> Unit,
    startReview: () -> Unit,
    openLibrary: () -> Unit,
    openSettings: () -> Unit,
    openAuthoring: () -> Unit,
) {
    val container = LocalContainer.current
    val vm: HomeViewModel = viewModel { HomeViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val import = LocalImport.current

    LazyColumn(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Mnemosyne", style = MaterialTheme.typography.displaySmall, modifier = Modifier.weight(1f).semantics { heading() })
                IconButton(onClick = openSettings) { Icon(Icons.Filled.Settings, contentDescription = "Ajustes") }
            }
        }
        if (state.loaded && state.courses.isEmpty()) {
            item {
                EmptyState(
                    title = "Sua biblioteca está vazia",
                    body = "O Mnemosyne não produz cursos: você os cria com uma IA externa (ChatGPT, Claude, Gemini…) usando o prompt que o app prepara, e importa a resposta aqui. Tudo fica no seu aparelho.",
                ) {
                    Button(onClick = openAuthoring) { Text("Criar um curso com IA") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = import.importDemo) { Text("Abrir o curso de demonstração") }
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.material3.TextButton(onClick = import.pickFile) { Text("Importar um arquivo") }
                }
            }
            return@LazyColumn
        }
        item {
            Text(
                "Estudar um pouco, recuperar o que estudou e revisar no momento certo.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
            Spacer(Modifier.height(20.dp))
        }
        state.resume?.let { r ->
            item {
                HomeCard(onClick = { openLesson(r.courseId, r.lessonId) }) {
                    Kicker(if (r.fraction > 0f) "Continuar" else "Próxima aula")
                    Spacer(Modifier.height(6.dp))
                    Text(r.lessonTitle, style = MaterialTheme.typography.headlineSmall)
                    Text(r.courseTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (r.fraction > 0f) {
                        Spacer(Modifier.height(14.dp))
                        ProgressLine(r.fraction, label = "Progresso na aula: ${(r.fraction * 100).toInt()}%")
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = { openLesson(r.courseId, r.lessonId) }) { Text(if (r.fraction > 0f) "Retomar" else "Começar") }
                }
            }
        }
        item {
            HomeCard(onClick = startReview, enabled = state.due > 0) {
                Kicker("Revisão espaçada", color = MaterialTheme.colorScheme.tertiary)
                Spacer(Modifier.height(6.dp))
                if (state.due > 0) {
                    Text(if (state.due == 1) "1 flashcard para revisar" else "${state.due} flashcards para revisar", style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(4.dp))
                    Text("Tente lembrar antes de ver cada resposta: é essa tentativa que conta.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = startReview) { Text("Revisar agora") }
                } else {
                    Text("Nada pendente", style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(4.dp))
                    val next = state.nextDue
                    Text(
                        if (next != null) "Próxima revisão em ${formatInterval(Instant.now(), Instant.ofEpochMilli(next))}."
                        else "Os flashcards de um curso entram na revisão quando você conclui a aula correspondente.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 28.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Seus cursos", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
                androidx.compose.material3.TextButton(onClick = openLibrary) { Text("Ver todos") }
            }
            LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(state.courses.take(10), key = { it.id }) { c -> CourseTile(c, onClick = { openCourse(c.id) }) }
            }
            Spacer(Modifier.height(20.dp))
            HomeCard(onClick = openAuthoring) {
                Kicker("Novo curso")
                Spacer(Modifier.height(6.dp))
                Text("Criar um curso com IA", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(4.dp))
                Text("Copie um prompt pronto, cole numa IA com o seu material e importe a resposta.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(14.dp))
                OutlinedButton(onClick = openAuthoring) { Text("Preparar o prompt") }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun HomeCard(onClick: () -> Unit, enabled: Boolean = true, content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Column(Modifier.padding(20.dp)) { content() }
    }
}

@Composable
private fun CourseTile(c: CourseSummaryRow, onClick: () -> Unit) {
    Column(Modifier.width(148.dp).clickable(onClick = onClick)) {
        CoverArt(c.title, c.coverTone?.let { runCatching { Tone.valueOf(it) }.getOrNull() }, Modifier.fillMaxWidth().aspectRatio(0.78f), image = c.coverImage?.let { LocalContainer.current.library.assetFile(c.id, it) })
        Spacer(Modifier.height(8.dp))
        Text(c.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Box { ProgressLine(c.completedLessons.toFloat() / c.lessonCount.coerceAtLeast(1), thickness = 3.dp, label = "${c.completedLessons} de ${c.lessonCount} aulas concluídas") }
        Spacer(Modifier.height(4.dp))
        MetaRow(listOf("${c.completedLessons}/${c.lessonCount} aulas"))
    }
}
