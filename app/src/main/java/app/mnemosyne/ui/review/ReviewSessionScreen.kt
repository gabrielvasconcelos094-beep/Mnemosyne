package app.mnemosyne.ui.review

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mnemosyne.AppContainer
import app.mnemosyne.coursepackage.model.Tone
import app.mnemosyne.data.db.FlashcardWithState
import app.mnemosyne.srs.Rating
import app.mnemosyne.srs.SrsState
import app.mnemosyne.srs.formatInterval
import app.mnemosyne.ui.LocalContainer
import app.mnemosyne.ui.components.Kicker
import app.mnemosyne.ui.components.MarkupText
import app.mnemosyne.ui.components.ProgressLine
import app.mnemosyne.ui.theme.LocalTones
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant

/** Cards due again within this window stay in the current session (learning steps). */
private const val REQUEUE_WINDOW_MS = 10 * 60 * 1000L

class ReviewSessionViewModel(private val c: AppContainer, private val clock: () -> Long = System::currentTimeMillis) : ViewModel() {
    var loaded by mutableStateOf(false)
        private set
    var queue by mutableStateOf<List<FlashcardWithState>>(emptyList())
        private set
    var current by mutableStateOf<FlashcardWithState?>(null)
        private set
    var revealed by mutableStateOf(false)
        private set
    var reviewed by mutableIntStateOf(0)
        private set
    var again by mutableIntStateOf(0)
        private set
    /** When nothing is due yet but learning cards come back soon. */
    var waitingUntil by mutableStateOf<Long?>(null)
        private set
    var now by mutableLongStateOf(clock())
        private set
    var initialSize by mutableIntStateOf(0)
        private set

    private var shownAt = 0L

    init {
        viewModelScope.launch {
            queue = c.flashcards.dueQueue()
            initialSize = queue.size
            loaded = true
            advance()
        }
    }

    fun preview(): Map<Rating, Instant> = current?.let { c.flashcards.preview(it) } ?: emptyMap()

    fun reveal() { revealed = true }

    fun rate(rating: Rating) {
        val card = current ?: return
        val duration = (clock() - shownAt).coerceIn(0, 10 * 60 * 1000)
        current = null
        viewModelScope.launch {
            val next = c.flashcards.review(card, rating, duration)
            reviewed++
            if (rating == Rating.AGAIN) again++
            queue = queue.filterNot { it.id == card.id }
            if (next != null && next.due.toEpochMilli() - clock() <= REQUEUE_WINDOW_MS) {
                queue = queue + card.withState(next)
            }
            advance()
        }
    }

    /** Next due card; if only short learning steps remain, wait for them. */
    fun advance() {
        now = clock()
        revealed = false
        val ready = queue.firstOrNull { (it.due ?: 0) <= now }
        current = ready
        waitingUntil = if (ready == null) queue.minOfOrNull { it.due ?: 0 } else null
        shownAt = clock()
    }

    fun reviewEarly() {
        val first = queue.minByOrNull { it.due ?: 0 } ?: return
        revealed = false
        current = first
        waitingUntil = null
        shownAt = clock()
    }

    fun tick() {
        now = clock()
        if (current == null && waitingUntil != null && now >= waitingUntil!!) advance()
    }
}

private fun FlashcardWithState.withState(s: SrsState) = copy(
    phase = s.phase.name, step = s.step, stability = s.stability, difficulty = s.difficulty,
    due = s.due.toEpochMilli(), lastReview = s.lastReview?.toEpochMilli(), reps = s.reps, lapses = s.lapses,
)

@Composable
fun ReviewSessionScreen(onClose: () -> Unit) {
    val container = LocalContainer.current
    val vm: ReviewSessionViewModel = viewModel { ReviewSessionViewModel(container) }
    LaunchedEffect(vm.waitingUntil) {
        while (vm.waitingUntil != null) { delay(1_000); vm.tick() }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Encerrar revisão") }
            Text(
                if (vm.loaded) "${vm.reviewed} revisados · ${vm.queue.size} restantes" else "",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val total = (vm.reviewed + vm.queue.size).coerceAtLeast(1)
        ProgressLine(vm.reviewed.toFloat() / total, Modifier.padding(horizontal = 20.dp))

        val card = vm.current
        when {
            !vm.loaded -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            card != null -> ReviewCard(card, vm, Modifier.weight(1f))
            vm.waitingUntil != null -> Waiting(vm, onClose, Modifier.weight(1f))
            else -> Finished(vm, onClose, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ReviewCard(card: FlashcardWithState, vm: ReviewSessionViewModel, modifier: Modifier) {
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp)) {
                card.courseTitle?.let { Kicker(it); Spacer(Modifier.height(12.dp)) }
                MarkupText(card.front, style = MaterialTheme.typography.headlineSmall)
                if (vm.revealed) {
                    Spacer(Modifier.height(24.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(24.dp))
                    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                        MarkupText(card.back, style = MaterialTheme.typography.bodyLarge)
                        card.explanation?.let {
                            Spacer(Modifier.height(16.dp))
                            MarkupText(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            if (!vm.revealed) {
                Text(
                    "Tente lembrar a resposta antes de revelá-la.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = vm::reveal, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Mostrar resposta") }
            } else {
                RatingButtons(vm)
            }
        }
    }
}

@Composable
private fun RatingButtons(vm: ReviewSessionViewModel) {
    val preview = vm.preview()
    val tones = LocalTones.current
    val now = Instant.ofEpochMilli(vm.now)
    val options = listOf(
        Triple(Rating.AGAIN, "Errei", tones[Tone.CLAY]),
        Triple(Rating.HARD, "Difícil", tones[Tone.OCHRE]),
        Triple(Rating.GOOD, "Bom", tones[Tone.SAGE]),
        Triple(Rating.EASY, "Fácil", tones[Tone.SKY]),
    )
    Text(
        "Como foi lembrar?",
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (rating, label, tone) ->
            val interval = preview[rating]?.let { formatInterval(now, it) }
            Button(
                onClick = { vm.rate(rating) },
                colors = ButtonDefaults.buttonColors(containerColor = tone.soft, contentColor = MaterialTheme.colorScheme.onSurface),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {},
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, style = MaterialTheme.typography.labelLarge)
                    if (interval != null) Text(interval, style = MaterialTheme.typography.labelSmall, color = tone.strong)
                }
            }
        }
    }
}

@Composable
private fun Waiting(vm: ReviewSessionViewModel, onClose: () -> Unit, modifier: Modifier) {
    val until = vm.waitingUntil ?: return
    Column(modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Pausa curta", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        val seconds = ((until - vm.now) / 1000).coerceAtLeast(0)
        Text(
            "Os cartões que você errou voltam em ${if (seconds >= 60) "${seconds / 60} min" else "$seconds s"}. Um intervalo, mesmo pequeno, torna a próxima tentativa mais útil.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = vm::reviewEarly) { Text("Revisar agora mesmo assim") }
        Spacer(Modifier.height(8.dp))
        Button(onClick = onClose) { Text("Encerrar por hoje") }
    }
}

@Composable
private fun Finished(vm: ReviewSessionViewModel, onClose: () -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (vm.reviewed == 0) "Nada para revisar agora" else "Revisão concluída", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        if (vm.reviewed > 0) {
            Text(
                "${vm.reviewed} revisões" + if (vm.again > 0) ", ${vm.again} com “Errei”. Errar faz parte da revisão: esses cartões voltam mais cedo." else ".",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = onClose) { Text("Voltar") }
    }
}
