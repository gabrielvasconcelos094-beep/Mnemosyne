package app.mnemosyne.ui.review

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mnemosyne.coursepackage.model.Tone
import app.mnemosyne.data.db.FlashcardWithState
import app.mnemosyne.srs.formatInterval
import app.mnemosyne.ui.LocalContainer
import app.mnemosyne.ui.components.EmptyState
import app.mnemosyne.ui.components.Kicker
import app.mnemosyne.ui.components.MarkupText
import app.mnemosyne.ui.components.SectionTitle
import app.mnemosyne.ui.theme.LocalTones
import kotlinx.coroutines.launch
import java.time.Instant

private enum class Filter(val label: String) { ALL("Todos"), ACTIVE("Na revisão"), WAITING("Aguardando aula"), MINE("Meus"), SUSPENDED("Suspensos") }

private fun FlashcardWithState.status(): Filter = when {
    suspended -> Filter.SUSPENDED
    phase == null -> Filter.WAITING
    else -> Filter.ACTIVE
}

@Composable
fun ReviewScreen(startSession: () -> Unit, editFlashcard: (String) -> Unit, newFlashcard: () -> Unit) {
    val c = LocalContainer.current
    val all by c.flashcards.all().collectAsStateWithLifecycle(initialValue = null)
    val now = remember(all) { System.currentTimeMillis() }
    val due = all.orEmpty().count { !it.suspended && it.due != null && it.due <= now }
    val nextDue = all.orEmpty().filter { !it.suspended && it.due != null && it.due > now }.minOfOrNull { it.due!! }
    var filter by remember { mutableStateOf(Filter.ALL) }
    var details by remember { mutableStateOf<FlashcardWithState?>(null) }
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { SectionTitle("Revisão") }
            item {
                val tone = LocalTones.current[Tone.ACCENT]
                Surface(color = tone.soft, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Column(Modifier.padding(20.dp)) {
                        Kicker("Revisão espaçada", color = tone.strong)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            when {
                                due > 0 -> if (due == 1) "1 flashcard para hoje" else "$due flashcards para hoje"
                                nextDue != null -> "Nada pendente agora"
                                else -> "Nenhum flashcard na revisão"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            when {
                                due > 0 -> "Tente lembrar antes de ver a resposta. O app agenda a próxima revisão conforme sua avaliação."
                                nextDue != null -> "Próxima revisão em ${formatInterval(Instant.ofEpochMilli(now), Instant.ofEpochMilli(nextDue))}."
                                else -> "Os flashcards de um curso entram aqui quando você conclui a aula a que pertencem. Você também pode criar os seus."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (due > 0) {
                            Spacer(Modifier.height(14.dp))
                            Button(onClick = startSession) { Text("Começar revisão") }
                        }
                    }
                }
            }
            if (all != null && all!!.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(16.dp))
                    Text("Seus flashcards (${all!!.size})", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(Filter.entries) { f ->
                                FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label) })
                            }
                        }
                    }
                }
                val shown = all!!.filter {
                    when (filter) {
                        Filter.ALL -> true
                        Filter.MINE -> it.origin != "IMPORTED"
                        else -> it.status() == filter
                    }
                }
                items(shown, key = { it.id }) { card ->
                    FlashcardRow(card, now) { if (card.origin == "IMPORTED") details = card else editFlashcard(card.id) }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
                if (shown.isEmpty()) item {
                    Text("Nenhum flashcard neste filtro.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 16.dp))
                }
            } else if (all != null) {
                item {
                    EmptyState(
                        title = "Ainda não há flashcards",
                        body = "Importe um curso e conclua uma aula, ou crie um flashcard com suas próprias palavras.",
                        modifier = Modifier.padding(top = 24.dp),
                    )
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = newFlashcard,
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("Novo flashcard") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        )
    }

    details?.let { card ->
        AlertDialog(
            onDismissRequest = { details = null },
            title = { Text(card.courseTitle ?: "Flashcard") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MarkupText(card.front, style = MaterialTheme.typography.titleMedium)
                    MarkupText(card.back, style = MaterialTheme.typography.bodyMedium)
                    Text(statusText(card, now), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "Flashcards importados acompanham o curso: são atualizados quando você importa uma nova versão. Para ter uma versão sua, crie um flashcard novo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Row {
                    if (card.phase == null && !card.suspended) {
                        TextButton(onClick = { scope.launch { c.flashcards.introduce(card.id) }; details = null }) { Text("Revisar já") }
                    }
                    TextButton(onClick = { scope.launch { c.flashcards.setSuspended(card.id, !card.suspended) }; details = null }) {
                        Text(if (card.suspended) "Reativar" else "Suspender")
                    }
                }
            },
            dismissButton = { TextButton(onClick = { details = null }) { Text("Fechar") } },
        )
    }
}

private fun statusText(card: FlashcardWithState, now: Long): String = when {
    card.suspended -> "Suspenso: não aparece na revisão."
    card.phase == null -> "Entra na revisão quando você concluir a aula correspondente."
    card.due != null && card.due <= now -> "Pendente agora."
    card.due != null -> "Próxima revisão em ${formatInterval(Instant.ofEpochMilli(now), Instant.ofEpochMilli(card.due))}."
    else -> ""
}

@Composable
private fun FlashcardRow(card: FlashcardWithState, now: Long, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
    ) {
        MarkupText(card.front, style = MaterialTheme.typography.bodyLarge, maxLines = 2)
        Spacer(Modifier.height(4.dp))
        val origin = when (card.origin) {
            "IMPORTED" -> card.courseTitle ?: "Curso"
            "FROM_CARD" -> "Seu, a partir de ${card.courseTitle ?: "um cartão"}"
            else -> "Seu"
        }
        Text(
            "$origin · ${statusText(card, now).removeSuffix(".")}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
