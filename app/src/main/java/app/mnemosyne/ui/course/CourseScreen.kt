package app.mnemosyne.ui.course

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mnemosyne.AppContainer
import app.mnemosyne.coursepackage.model.Tone
import app.mnemosyne.data.CourseDetail
import app.mnemosyne.data.LessonWithProgress
import app.mnemosyne.ui.Labels
import app.mnemosyne.ui.LocalContainer
import app.mnemosyne.ui.components.Bullet
import app.mnemosyne.ui.components.CoverArt
import app.mnemosyne.ui.components.Kicker
import app.mnemosyne.ui.components.MarkupText
import app.mnemosyne.ui.components.MetaRow
import app.mnemosyne.ui.components.MnIcons
import app.mnemosyne.ui.components.ProgressLine
import app.mnemosyne.ui.components.SectionTitle
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CourseViewModel(private val c: AppContainer, val courseId: String) : ViewModel() {
    val state = combine(c.library.courseDetail(courseId), c.library.userCategories()) { d, cats -> d to cats }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun toggleFavorite(on: Boolean) = viewModelScope.launch { c.library.setFavorite(courseId, on) }
    fun setCategory(name: String?) = viewModelScope.launch { c.library.setCustomCategory(courseId, name) }
    suspend fun delete() = c.library.deleteCourse(courseId)
    fun opened() = viewModelScope.launch { c.library.markOpened(courseId, null) }
}

@Composable
fun CourseScreen(courseId: String, onBack: () -> Unit, openLesson: (String, String?) -> Unit) {
    val container = LocalContainer.current
    val vm: CourseViewModel = viewModel(key = courseId) { CourseViewModel(container, courseId).also { it.opened() } }
    val pair by vm.state.collectAsStateWithLifecycle()
    val detail = pair?.first
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var categoryDialog by remember { mutableStateOf(false) }

    if (detail == null) {
        Box(Modifier.fillMaxSize())
        return
    }
    val course = detail.course
    val tone = course.coverTone?.let { runCatching { Tone.valueOf(it) }.getOrNull() }

    LazyColumn(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
                Spacer(Modifier.weight(1f))
                val fav = detail.userState?.favorite == true
                IconButton(onClick = { vm.toggleFavorite(!fav) }) {
                    Icon(if (fav) Icons.Filled.Star else MnIcons.StarLine, contentDescription = if (fav) "Remover dos favoritos" else "Adicionar aos favoritos", tint = if (fav) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface)
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Mais opções") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Escolher categoria") }, onClick = { menu = false; categoryDialog = true })
                        DropdownMenuItem(text = { Text("Remover curso") }, onClick = { menu = false; confirmDelete = true })
                    }
                }
            }
        }
        item { Header(detail, tone, openLesson) }
        item { About(detail) }
        detail.modules.forEachIndexed { mi, module ->
            item(key = "m-${module.module.id}") {
                Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 6.dp)) {
                    Kicker("Módulo ${mi + 1}")
                    Spacer(Modifier.height(4.dp))
                    Text(module.module.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                    module.module.summary?.let { Spacer(Modifier.height(4.dp)); MarkupText(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            items(module.lessons, key = { "l-${it.lesson.id}" }) { l -> LessonRow(l, onClick = { openLesson(l.lesson.id, null) }) }
        }
        if (detail.bookmarks.isNotEmpty()) {
            item { SectionTitle("Marcadores", Modifier.padding(start = 24.dp, top = 32.dp, bottom = 8.dp)) }
            items(detail.bookmarks, key = { "b-${it.cardId}" }) { b ->
                val lesson = detail.lessons.firstOrNull { it.lesson.id == b.lessonId }?.lesson
                Row(Modifier.fillMaxWidth().clickable { openLesson(b.lessonId, b.cardId) }.padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(MnIcons.BookmarkFilled, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(lesson?.title ?: b.lessonId, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (detail.sources.isNotEmpty()) {
            item { SectionTitle("Referências", Modifier.padding(start = 24.dp, top = 32.dp, bottom = 8.dp)) }
            items(detail.sources, key = { "s-${it.id}" }) { s ->
                Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                    Text(s.citation, style = MaterialTheme.typography.bodyMedium)
                    val extra = listOfNotNull(s.doi?.let { "doi:$it" }, s.url)
                    if (extra.isNotEmpty()) Text(extra.joinToString("  "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    s.note?.let { Text(it, style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
        item { Spacer(Modifier.height(48.dp)) }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Remover curso?") },
            text = { Text("O curso e todo o seu histórico nele (progresso, respostas, flashcards e revisões) serão apagados deste aparelho. Para atualizar o conteúdo sem perder o histórico, basta importar a nova versão do pacote.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; scope.launch { vm.delete(); onBack() } }) { Text("Remover", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
    if (categoryDialog) {
        CategoryDialog(
            current = detail.userState?.customCategory ?: Labels.category(course.category),
            options = (Labels.defaultCategories + (pair?.second ?: emptyList())).distinct(),
            onDismiss = { categoryDialog = false },
            onChoose = { vm.setCategory(it); categoryDialog = false },
        )
    }
}

@Composable
private fun Header(detail: CourseDetail, tone: Tone?, openLesson: (String, String?) -> Unit) {
    val course = detail.course
    Column(Modifier.padding(horizontal = 24.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            CoverArt(course.title, tone, Modifier.size(width = 104.dp, height = 132.dp), large = true, image = course.coverImage?.let { LocalContainer.current.library.assetFile(course.id, it) })
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Labels.category(course.category)?.let { Kicker(it) }
                Spacer(Modifier.height(4.dp))
                MetaRow(listOfNotNull(Labels.depth(course.depth), Labels.minutes(course.estimatedMinutes)))
                MetaRow(listOf(Labels.count(course.moduleCount, "módulo", "módulos"), Labels.count(course.lessonCount, "aula", "aulas")))
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(course.title, style = MaterialTheme.typography.displaySmall, modifier = Modifier.semantics { heading() })
        course.subtitle?.let { Spacer(Modifier.height(6.dp)); Text(it, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (course.authors.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(course.authors.replace("\n", ", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(20.dp))
        val done = detail.completedLessons
        ProgressLine(done.toFloat() / course.lessonCount.coerceAtLeast(1), label = "$done de ${course.lessonCount} aulas concluídas")
        Spacer(Modifier.height(6.dp))
        MetaRow(listOf("$done de ${course.lessonCount} aulas concluídas"))
        Spacer(Modifier.height(16.dp))
        val resume = detail.resumeLesson
        if (resume != null) {
            val label = when {
                done == course.lessonCount -> "Rever o curso"
                resume.progress != null -> "Continuar: ${resume.lesson.title}"
                done > 0 -> "Próxima: ${resume.lesson.title}"
                else -> "Começar o curso"
            }
            Button(onClick = { openLesson(resume.lesson.id, null) }, modifier = Modifier.fillMaxWidth()) { Text(label, maxLines = 1) }
        }
    }
}

@Composable
private fun About(detail: CourseDetail) {
    val course = detail.course
    Column(Modifier.padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(24.dp))
        MarkupText(course.description, style = MaterialTheme.typography.bodyLarge)
        if (detail.objectives.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Text("Ao final, você deve conseguir", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            detail.objectives.forEach { Bullet(it, Modifier.padding(vertical = 3.dp)) }
        }
        if (detail.prerequisites.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text("Conhecimentos prévios", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            detail.prerequisites.forEach { Bullet(it, Modifier.padding(vertical = 3.dp)) }
        }
        Spacer(Modifier.height(20.dp))
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
            Column(Modifier.padding(16.dp)) {
                Text("Sobre este conteúdo", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                val produced = course.producedWith?.let { "Produção: ${it.trimEnd().trimEnd('.')}. " } ?: ""
                Text(
                    "${produced}Versão ${course.contentVersion}. O Mnemosyne verificou a estrutura do pacote, não a veracidade do conteúdo. Confira as referências quando algo for importante para você.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LessonRow(l: LessonWithProgress, onClick: () -> Unit) {
    val done = l.progress?.completedAt != null
    val started = l.progress != null && !done
    val status = when { done -> "concluída"; started -> "em andamento"; else -> "não iniciada" }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) { contentDescription = "${l.lesson.title}, aula $status" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).background(
                when { done -> MaterialTheme.colorScheme.tertiary; started -> MaterialTheme.colorScheme.primaryContainer; else -> MaterialTheme.colorScheme.surfaceVariant },
            ),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiary, modifier = Modifier.size(16.dp))
            else Text("${l.lesson.position + 1}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(l.lesson.title, style = MaterialTheme.typography.titleMedium)
            val meta = listOfNotNull(
                Labels.minutes(l.lesson.estimatedMinutes),
                Labels.count(l.lesson.cardCount, "cartão", "cartões"),
                if (l.lesson.questionCount > 0) Labels.count(l.lesson.questionCount, "pergunta", "perguntas") else null,
            )
            MetaRow(meta)
            if (started) {
                Spacer(Modifier.height(6.dp))
                ProgressLine((l.progress.lastCardIndex + 1f) / l.lesson.cardCount.coerceAtLeast(1), thickness = 3.dp)
            }
        }
    }
    HorizontalDivider(Modifier.padding(start = 66.dp, end = 24.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun CategoryDialog(current: String?, options: List<String>, onDismiss: () -> Unit, onChoose: (String?) -> Unit) {
    var custom by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Categoria") },
        text = {
            Column {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { opt -> FilterChip(selected = opt == current, onClick = { onChoose(opt) }, label = { Text(opt) }) }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(value = custom, onValueChange = { custom = it.take(40) }, label = { Text("Nova categoria") }, singleLine = true)
            }
        },
        confirmButton = { TextButton(enabled = custom.isNotBlank(), onClick = { onChoose(custom) }) { Text("Criar") } },
        dismissButton = { TextButton(onClick = { onChoose(null) }) { Text("Usar a do pacote") } },
    )
}
