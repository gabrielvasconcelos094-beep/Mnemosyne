package app.mnemosyne.ui.reader

import android.widget.Toast
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mnemosyne.coursepackage.model.*
import app.mnemosyne.data.Outcome
import app.mnemosyne.ui.Labels
import app.mnemosyne.ui.LocalContainer
import app.mnemosyne.ui.components.Kicker
import app.mnemosyne.ui.components.MarkupText
import app.mnemosyne.ui.components.MnIcons
import app.mnemosyne.ui.components.ProgressLine
import app.mnemosyne.ui.theme.LocalReadingPrefs
import app.mnemosyne.ui.theme.LocalTones
import kotlinx.coroutines.launch

/**
 * Lets a long card scroll internally without its leftover fling momentum turning the page:
 * only a deliberate drag that starts at the edge of the card moves to the next one.
 */
private object KeepFlingInsideCard : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        if (source == NestedScrollSource.SideEffect) available else Offset.Zero

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
}

@Composable
fun ReaderScreen(
    courseId: String,
    lessonId: String,
    startCardId: String?,
    onClose: () -> Unit,
    openLesson: (String) -> Unit,
    makeFlashcard: (String) -> Unit,
) {
    val container = LocalContainer.current
    val vm: ReaderViewModel = viewModel(key = "$courseId/$lessonId") { ReaderViewModel(container, courseId, lessonId, startCardId) }
    val content = vm.content
    if (content == null) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    val cards = content.cards
    val pager = rememberPagerState(initialPage = vm.initialPage) { cards.size + 1 }
    val scope = rememberCoroutineScope()
    val reduceMotion = LocalReadingPrefs.current.reduceMotion
    fun goTo(page: Int) {
        scope.launch { if (reduceMotion) pager.scrollToPage(page) else pager.animateScrollToPage(page) }
    }

    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { vm.onPage(it) } }

    val current = pager.currentPage
    val currentCard = cards.getOrNull(current)

    val context = LocalContext.current
    val speaker = remember { CardSpeaker(context) }
    DisposableEffect(speaker) { onDispose { speaker.shutdown() } }
    LaunchedEffect(current) { speaker.stop() }
    val language = content.course.language

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        ReaderTopBar(
            title = content.lesson.title,
            position = if (currentCard != null) "${current + 1} de ${cards.size}" else "Concluída",
            bookmarked = currentCard != null && vm.bookmarks[currentCard.id] == true,
            canBookmark = currentCard != null,
            onClose = onClose,
            onBookmark = { currentCard?.let(vm::toggleBookmark) },
            onFlashcard = currentCard?.let { c -> { makeFlashcard(c.id) } },
            speaking = speaker.speaking,
            onListen = currentCard?.let { c ->
                {
                    if (speaker.speaking) speaker.stop()
                    else when (speaker.speak(CardSpeaker.textOf(c), language)) {
                        CardSpeaker.Result.STARTED -> Unit
                        CardSpeaker.Result.NOT_READY -> Toast.makeText(context, "A voz do aparelho ainda não está pronta. Tente de novo em instantes.", Toast.LENGTH_SHORT).show()
                        CardSpeaker.Result.NO_VOICE -> Toast.makeText(context, "Não há voz instalada para o idioma deste curso ($language). Instale-a nas configurações de texto para fala do Android.", Toast.LENGTH_LONG).show()
                    }
                }
            },
        )
        ProgressLine(
            fraction = ((current + 1).coerceAtMost(cards.size)).toFloat() / cards.size.coerceAtLeast(1),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp),
        )
        VerticalPager(
            state = pager,
            beyondViewportPageCount = 1,
            key = { if (it < cards.size) cards[it].id else "__end" },
            flingBehavior = PagerDefaults.flingBehavior(state = pager),
            modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds(),
        ) { page ->
            val scroll = rememberScrollState()
            val pageCard = cards.getOrNull(page)
            val centred = pageCard is ContentCard && (pageCard.isShort() || pageCard.isStatement())
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val viewport = maxHeight
                Box(
                    Modifier
                        .fillMaxSize()
                        .nestedScroll(KeepFlingInsideCard)
                        .verticalScroll(scroll),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth()
                            .then(if (centred) Modifier.heightIn(min = viewport) else Modifier)
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        verticalArrangement = if (centred) Arrangement.Center else Arrangement.Top,
                    ) {
                        if (page < cards.size) {
                            CardPage(cards[page], vm, courseId, jumpTo = { id -> cards.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let(::goTo) })
                        } else {
                            CompletionPage(
                                vm = vm,
                                nextLesson = content.nextLesson?.let { it.id to it.title },
                                openLesson = openLesson,
                                onClose = onClose,
                                jumpTo = { id -> cards.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let(::goTo) },
                            )
                        }
                    }
                }
                MoreBelowHint(scroll, Modifier.align(Alignment.BottomCenter))
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { goTo(current - 1) }, enabled = current > 0) {
                Icon(MnIcons.Up, contentDescription = null)
                Text(" Anterior")
            }
            Spacer(Modifier.weight(1f))
            if (current < cards.size) {
                TextButton(onClick = { goTo(current + 1) }) {
                    Text(if (current == cards.lastIndex) "Concluir " else "Próximo ")
                    Icon(MnIcons.Down, contentDescription = null)
                }
            }
        }
    }
}

@Composable
private fun ReaderTopBar(
    title: String,
    position: String,
    bookmarked: Boolean,
    canBookmark: Boolean,
    onClose: () -> Unit,
    onBookmark: () -> Unit,
    onFlashcard: (() -> Unit)?,
    speaking: Boolean = false,
    onListen: (() -> Unit)? = null,
) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Fechar a aula") }
        Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(position, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onListen != null) {
            IconButton(onClick = onListen) {
                Icon(
                    if (speaking) MnIcons.Stop else MnIcons.Listen,
                    contentDescription = if (speaking) "Parar a leitura" else "Ouvir este cartão",
                    tint = if (speaking) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (canBookmark) {
            IconButton(onClick = onBookmark) {
                Icon(
                    if (bookmarked) MnIcons.BookmarkFilled else MnIcons.Bookmark,
                    contentDescription = if (bookmarked) "Remover marcador" else "Marcar este cartão",
                    tint = if (bookmarked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (onFlashcard != null) {
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Mais opções") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Criar flashcard deste cartão") },
                        leadingIcon = { Icon(MnIcons.Flashcard, contentDescription = null) },
                        onClick = { menu = false; onFlashcard() },
                    )
                }
            }
        }
    }
}

@Composable
private fun MoreBelowHint(scroll: ScrollState, modifier: Modifier) {
    if (!scroll.canScrollForward) return
    val bg = MaterialTheme.colorScheme.background
    Box(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(Brush.verticalGradient(listOf(Color.Transparent, bg)))
            .semantics { contentDescription = "Há mais conteúdo neste cartão" },
    )
}

@Composable
private fun CardPage(card: Card, vm: ReaderViewModel, courseId: String, jumpTo: (String) -> Unit) {
    when (card) {
        is ContentCard -> ContentCardView(card, courseId, vm.sources)
        is QuestionCard -> QuestionCardView(card, vm, courseId, vm.sources, jumpTo)
        is ReflectionCard -> ReflectionCardView(card, vm, courseId, vm.sources)
    }
}

@Composable
private fun CompletionPage(
    vm: ReaderViewModel,
    nextLesson: Pair<String, String>?,
    openLesson: (String) -> Unit,
    onClose: () -> Unit,
    jumpTo: (String) -> Unit,
) {
    val results = vm.sessionResults()
    val answered = results.filter { it.second != null }
    val tones = LocalTones.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Kicker("Aula concluída")
        Text(vm.content?.lesson?.title.orEmpty(), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))

        if (results.isNotEmpty()) {
            val correct = answered.count { it.second == Outcome.CORRECT }
            val partial = answered.count { it.second == Outcome.PARTIAL }
            Text(
                if (answered.isEmpty()) "Você não respondeu às perguntas desta vez. Tentar recuperar antes de rever costuma ajudar mais do que reler."
                else "Nesta leitura: $correct de ${answered.size} respostas corretas" + (if (partial > 0) ", $partial parcialmente." else ".") +
                    (if (answered.size < results.size) " ${results.size - answered.size} sem resposta." else ""),
                style = MaterialTheme.typography.bodyLarge,
            )
        }

        vm.completion?.let {
            if (it.flashcardsIntroduced > 0) {
                Text(
                    "${it.flashcardsIntroduced} flashcards desta aula entraram na sua revisão espaçada.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("Quão bem você entendeu esta aula?", style = MaterialTheme.typography.titleMedium)
        Text(
            "Sua resposta é comparada depois com seu desempenho nas perguntas, para você ver se sua sensação de entendimento acompanha os resultados.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..4).forEach { level ->
                FilterChip(selected = vm.understanding == level, onClick = { vm.rateUnderstanding(level) }, label = { Text(Labels.understanding(level)) })
            }
        }

        val missed = answered.filter { it.second != Outcome.CORRECT }
        if (missed.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text("Vale rever", style = MaterialTheme.typography.titleMedium)
            missed.forEach { (q, outcome) ->
                val c = if (outcome == Outcome.PARTIAL) tones[Tone.OCHRE] else tones[Tone.CLAY]
                TextButton(onClick = { jumpTo(q.reviewCardId ?: q.id) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth()) {
                        Text(if (outcome == Outcome.PARTIAL) "Parcial" else "Incorreta", style = MaterialTheme.typography.labelSmall, color = c.strong)
                        MarkupText(q.prompt, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 2)
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        if (nextLesson != null) {
            Text("Próxima aula", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { openLesson(nextLesson.first) }, modifier = Modifier.fillMaxWidth()) { Text(nextLesson.second) }
            OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                Text("  Voltar ao curso")
            }
            Text(
                "Uma pausa antes da próxima aula também é uma boa escolha: espaçar o estudo tende a favorecer a retenção.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text("Esta foi a última aula do curso.", style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Voltar ao curso") }
        }
    }
}
