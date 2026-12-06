package app.mnemosyne.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
import app.mnemosyne.data.db.CardSearchRow
import app.mnemosyne.data.db.CourseSummaryRow
import app.mnemosyne.ui.Labels
import app.mnemosyne.ui.LocalContainer
import app.mnemosyne.ui.LocalImport
import app.mnemosyne.ui.components.CoverArt
import app.mnemosyne.ui.components.EmptyState
import app.mnemosyne.ui.components.MetaRow
import app.mnemosyne.ui.components.MnIcons
import app.mnemosyne.ui.components.ProgressLine
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn

const val FAVORITES = "★"

data class LibraryState(
    val loaded: Boolean = false,
    val query: String = "",
    val filter: String? = null,
    val categories: List<String> = emptyList(),
    val courses: List<CourseSummaryRow> = emptyList(),
    val cardHits: List<CardSearchRow> = emptyList(),
    val total: Int = 0,
)

@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class LibraryViewModel(private val c: AppContainer) : ViewModel() {
    val query = MutableStateFlow("")
    val filter = MutableStateFlow<String?>(null)

    private val hits = query.debounce(250).mapLatest { c.library.searchCards(it) }

    val state = combine(c.library.courses(), query, filter, hits) { all, q, f, cardHits ->
        val categories = all.mapNotNull { effectiveCategory(it) }.distinct().sorted()
        val text = q.trim()
        val filtered = all.filter { course ->
            (f == null || (f == FAVORITES && course.favorite) || effectiveCategory(course) == f) &&
                (text.isEmpty() || course.title.contains(text, true) || course.authors.contains(text, true) || (course.subtitle?.contains(text, true) == true))
        }
        LibraryState(true, q, f, categories, filtered, if (text.length >= 2) cardHits else emptyList(), all.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryState())

    companion object {
        fun effectiveCategory(c: CourseSummaryRow) = c.customCategory ?: Labels.category(c.category)
    }
}

@Composable
fun LibraryScreen(openAuthoring: () -> Unit, openCourse: (String) -> Unit, openCard: (String, String, String) -> Unit) {
    val container = LocalContainer.current
    val vm: LibraryViewModel = viewModel { LibraryViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val import = LocalImport.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            var menu by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
            androidx.compose.foundation.layout.Box {
                ExtendedFloatingActionButton(
                    onClick = { menu = true },
                    icon = { Icon(MnIcons.Import, contentDescription = null) },
                    text = { Text("Adicionar curso") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
                androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    androidx.compose.material3.DropdownMenuItem(text = { Text("Criar curso com IA") }, onClick = { menu = false; openAuthoring() })
                    androidx.compose.material3.DropdownMenuItem(text = { Text("Importar o texto copiado") }, onClick = { menu = false; import.pasteText() })
                    androidx.compose.material3.DropdownMenuItem(text = { Text("Importar arquivo") }, onClick = { menu = false; import.pickFile() })
                }
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).windowInsetsPadding(WindowInsets.statusBars),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            item {
                Text("Biblioteca", style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 12.dp).semantics { heading() })
                OutlinedTextField(
                    value = state.query,
                    onValueChange = { vm.query.value = it },
                    placeholder = { Text("Buscar em títulos e conteúdos") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) IconButton(onClick = { vm.query.value = "" }) { Icon(Icons.Filled.Clear, contentDescription = "Limpar busca") }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(selected = state.filter == null, onClick = { vm.filter.value = null }, label = { Text("Todos") }) }
                    item {
                        FilterChip(
                            selected = state.filter == FAVORITES,
                            onClick = { vm.filter.value = if (state.filter == FAVORITES) null else FAVORITES },
                            label = { Text("Favoritos") },
                            leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        )
                    }
                    items(state.categories) { cat ->
                        FilterChip(selected = state.filter == cat, onClick = { vm.filter.value = if (state.filter == cat) null else cat }, label = { Text(cat) })
                    }
                }
            }
            if (state.loaded && state.total == 0) {
                item {
                    EmptyState("Nenhum curso ainda", "Crie um curso com uma IA externa (o app prepara o prompt para você copiar), importe um arquivo, ou comece pelo curso de demonstração.") {
                        androidx.compose.material3.Button(onClick = openAuthoring) { Text("Criar curso com IA") }
                        Spacer(Modifier.height(8.dp))
                        androidx.compose.material3.OutlinedButton(onClick = import.importDemo) { Text("Abrir o curso de demonstração") }
                    }
                }
            }
            items(state.courses, key = { it.id }) { course ->
                CourseRow(course, onClick = { openCourse(course.id) })
            }
            if (state.loaded && state.total > 0 && state.courses.isEmpty() && state.cardHits.isEmpty()) {
                item { Text("Nada encontrado.", modifier = Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (state.cardHits.isNotEmpty()) {
                item {
                    Text("No conteúdo das aulas", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 24.dp, top = 24.dp, bottom = 8.dp).semantics { heading() })
                }
                items(state.cardHits, key = { "${it.courseId}/${it.cardId}" }) { hit ->
                    Column(
                        Modifier.fillMaxWidth().clickable { openCard(hit.courseId, hit.lessonId, hit.cardId) }.padding(horizontal = 24.dp, vertical = 10.dp),
                    ) {
                        Text(snippet(hit.searchText, state.query), style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        MetaRow(listOf(hit.courseTitle, hit.lessonTitle))
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 24.dp), color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

private fun snippet(text: String, query: String): String {
    val i = text.indexOf(query.trim(), ignoreCase = true)
    if (i < 0) return text.take(180)
    val start = (i - 60).coerceAtLeast(0)
    return (if (start > 0) "…" else "") + text.substring(start, (i + 120).coerceAtMost(text.length))
}

@Composable
private fun CourseRow(c: CourseSummaryRow, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        CoverArt(c.title, c.coverTone?.let { runCatching { Tone.valueOf(it) }.getOrNull() }, Modifier.size(width = 72.dp, height = 92.dp), image = c.coverImage?.let { LocalContainer.current.library.assetFile(c.id, it) })
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(c.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (c.favorite) {
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Filled.Star, contentDescription = "Favorito", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                }
            }
            if (c.authors.isNotBlank()) Text(c.authors.replace("\n", ", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            MetaRow(listOfNotNull(Labels.depth(c.depth), Labels.count(c.moduleCount, "módulo", "módulos"), Labels.minutes(c.estimatedMinutes), LibraryViewModel.effectiveCategory(c)))
            Spacer(Modifier.height(8.dp))
            ProgressLine(c.completedLessons.toFloat() / c.lessonCount.coerceAtLeast(1), thickness = 3.dp, label = "${c.completedLessons} de ${c.lessonCount} aulas concluídas")
        }
    }
}
