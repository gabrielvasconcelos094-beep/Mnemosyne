package app.mnemosyne.ui.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.mnemosyne.coursepackage.model.*
import app.mnemosyne.data.Outcome
import app.mnemosyne.ui.Labels
import app.mnemosyne.ui.components.Kicker
import app.mnemosyne.ui.components.MarkupText
import app.mnemosyne.ui.components.MnIcons
import app.mnemosyne.ui.theme.LocalTones
import app.mnemosyne.ui.theme.ToneColors

@Composable
fun QuestionCardView(card: QuestionCard, vm: ReaderViewModel, courseId: String, sources: Map<String, Source>, jumpTo: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Kicker("Prática · ${Labels.purpose(card.purpose)}", color = MaterialTheme.colorScheme.tertiary)
        Spacer(Modifier.height(12.dp))
        if (card.context.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) { card.context.forEach { BlockView(it, courseId, sources) } }
            Spacer(Modifier.height(20.dp))
        }
        MarkupText(card.prompt, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(20.dp))
        when (card) {
            is SingleChoiceCard -> ChoiceQuestion(card.id, card.options, multiple = false, vm, card)
            is MultipleChoiceCard -> {
                Text("Selecione todas as corretas.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                ChoiceQuestion(card.id, card.options, multiple = true, vm, card)
            }
            is TrueFalseCard -> ChoiceQuestion(
                card.id,
                listOf(ChoiceOption("true", "Verdadeiro", correct = card.answer), ChoiceOption("false", "Falso", correct = !card.answer)),
                multiple = false, vm, card,
            )
            is OrderingCard -> OrderingQuestion(card, vm)
            is FreeRecallCard -> RecallQuestion(card, vm)
        }
        val outcome = outcomeOf(vm.answers[card.id])
        if (outcome != null) {
            Feedback(card, outcome, jumpTo)
        }
        SourceNote(card.sourceIds, sources)
    }
}

private fun outcomeOf(s: AnswerState?): Outcome? = when (s) {
    is AnswerState.Choice -> s.outcome
    is AnswerState.Ordering -> s.outcome
    is AnswerState.Recall -> s.outcome
    else -> null
}

@Composable
private fun ChoiceQuestion(id: String, options: List<ChoiceOption>, multiple: Boolean, vm: ReaderViewModel, card: QuestionCard) {
    val state = vm.answers[id] as? AnswerState.Choice ?: AnswerState.Choice()
    val tones = LocalTones.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEach { option ->
            val selected = option.id in state.selected
            val colors: ToneColors? = when {
                !state.checked -> null
                option.correct -> tones[Tone.SAGE]
                selected -> tones[Tone.CLAY]
                else -> null
            }
            val select = {
                val next = if (multiple) {
                    if (selected) state.selected - option.id else state.selected + option.id
                } else setOf(option.id)
                vm.update(id, state.copy(selected = next))
            }
            val modifier = if (multiple) {
                Modifier.toggleable(value = selected, enabled = !state.checked, role = Role.Checkbox, onValueChange = { select() })
            } else {
                Modifier.selectable(selected = selected, enabled = !state.checked, role = Role.RadioButton, onClick = select)
            }
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = colors?.soft ?: if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, colors?.strong ?: if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().then(modifier),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MarkupText(option.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        if (state.checked && (option.correct || selected)) {
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                if (option.correct) Icons.Filled.Check else Icons.Filled.Close,
                                contentDescription = if (option.correct) "Resposta correta" else "Sua resposta, incorreta",
                                tint = colors?.strong ?: Color.Unspecified,
                            )
                        }
                    }
                    if (state.checked && (selected || option.correct) && !option.feedback.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        MarkupText(option.feedback!!, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        if (!state.checked) {
            if (vm.askConfidence && state.selected.isNotEmpty()) ConfidenceRow(state.confidence) { vm.update(id, state.copy(confidence = it)) }
            Button(onClick = { vm.check(card) }, enabled = state.selected.isNotEmpty(), modifier = Modifier.padding(top = 4.dp)) { Text("Verificar") }
        }
    }
}

@Composable
private fun ConfidenceRow(value: Int?, onChange: (Int?) -> Unit) {
    Column {
        Text("Quão seguro você está? (opcional)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..3).forEach { level ->
                FilterChip(selected = value == level, onClick = { onChange(if (value == level) null else level) }, label = { Text(Labels.confidence(level)) })
            }
        }
    }
}

@Composable
private fun OrderingQuestion(card: OrderingCard, vm: ReaderViewModel) {
    val state = vm.answers[card.id] as? AnswerState.Ordering ?: AnswerState.Ordering(Grading.initialOrder(card))
    val tones = LocalTones.current
    val byId = card.items.associateBy { it.id }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Use as setas para ordenar.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        state.order.forEachIndexed { index, id ->
            val item = byId.getValue(id)
            val inPlace = card.items[index].id == id
            val colors = if (state.checked) (if (inPlace) tones[Tone.SAGE] else tones[Tone.CLAY]) else null
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = colors?.soft ?: MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, colors?.strong ?: MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${index + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.width(24.dp))
                    MarkupText(item.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(vertical = 8.dp))
                    if (!state.checked) {
                        IconButton(enabled = index > 0, onClick = { vm.update(card.id, state.copy(order = state.order.swap(index, index - 1))) }) {
                            Icon(MnIcons.Up, contentDescription = "Mover “${item.text}” para cima")
                        }
                        IconButton(enabled = index < state.order.lastIndex, onClick = { vm.update(card.id, state.copy(order = state.order.swap(index, index + 1))) }) {
                            Icon(MnIcons.Down, contentDescription = "Mover “${item.text}” para baixo")
                        }
                    }
                }
            }
        }
        if (state.checked) {
            Spacer(Modifier.height(8.dp))
            Text("Ordem correta", style = MaterialTheme.typography.labelLarge)
            card.items.forEachIndexed { i, item -> Text("${i + 1}. ${item.text}", style = MaterialTheme.typography.bodyMedium) }
        } else {
            if (vm.askConfidence) ConfidenceRow(state.confidence) { vm.update(card.id, state.copy(confidence = it)) }
            Button(onClick = { vm.update(card.id, state); vm.check(card) }) { Text("Verificar") }
        }
    }
}

private fun List<String>.swap(i: Int, j: Int): List<String> = toMutableList().also { val t = it[i]; it[i] = it[j]; it[j] = t }

@Composable
private fun RecallQuestion(card: FreeRecallCard, vm: ReaderViewModel) {
    val state = vm.answers[card.id] as? AnswerState.Recall ?: AnswerState.Recall()
    Column {
        OutlinedTextField(
            value = state.text,
            onValueChange = { vm.update(card.id, state.copy(text = it.take(5_000))) },
            enabled = !state.revealed,
            label = { Text("Sua resposta") },
            supportingText = { if (!state.revealed) Text("Escrever (mesmo pouco) ajuda a recuperar. Também vale responder mentalmente.") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        if (!state.revealed) {
            Button(onClick = { vm.update(card.id, state.copy(revealed = true)) }) { Text("Comparar com a resposta de referência") }
            return
        }
        ReferencePanel("Resposta de referência", card.modelAnswer)
        if (card.criteria.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text("Sua resposta contemplou…", style = MaterialTheme.typography.labelLarge)
            card.criteria.forEachIndexed { i, criterion ->
                val met = i in state.criteriaMet
                Row(
                    Modifier
                        .fillMaxWidth()
                        .toggleable(value = met, enabled = state.outcome == null, role = Role.Checkbox) {
                            vm.update(card.id, state.copy(criteriaMet = if (it) state.criteriaMet + i else state.criteriaMet - i))
                        }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = met, onCheckedChange = null)
                    Spacer(Modifier.width(8.dp))
                    MarkupText(criterion, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        if (state.outcome == null) {
            Text("Como foi sua recuperação?", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            val suggestion = if (card.criteria.isEmpty()) null else when {
                state.criteriaMet.size == card.criteria.size -> Outcome.CORRECT
                state.criteriaMet.isNotEmpty() -> Outcome.PARTIAL
                else -> Outcome.INCORRECT
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Outcome.INCORRECT to "Não lembrei", Outcome.PARTIAL to "Em parte", Outcome.CORRECT to "Lembrei bem").forEach { (o, label) ->
                    if (o == suggestion) Button(onClick = { vm.selfAssess(card, o) }) { Text(label) }
                    else OutlinedButton(onClick = { vm.selfAssess(card, o) }) { Text(label) }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("Sem correção automática: você compara e avalia. Seja honesto — é o que torna a revisão útil.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ReferencePanel(title: String, text: String) {
    val c = LocalTones.current[Tone.ACCENT]
    Surface(color = c.soft, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Kicker(title, color = c.strong)
            Spacer(Modifier.height(6.dp))
            MarkupText(text, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun Feedback(card: QuestionCard, outcome: Outcome, jumpTo: (String) -> Unit) {
    val tones = LocalTones.current
    val self = card is FreeRecallCard
    val (c, title) = when (outcome) {
        Outcome.CORRECT -> tones[Tone.SAGE] to if (self) "Você avaliou: lembrou bem" else "Correto"
        Outcome.PARTIAL -> tones[Tone.OCHRE] to if (self) "Você avaliou: em parte" else "Parcialmente correto"
        Outcome.INCORRECT -> tones[Tone.CLAY] to if (self) "Você avaliou: não lembrou" else "Ainda não"
    }
    Spacer(Modifier.height(20.dp))
    Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        Kicker(title, color = c.strong)
        card.explanation?.let {
            Spacer(Modifier.height(6.dp))
            MarkupText(it, style = MaterialTheme.typography.bodyLarge)
        }
        if (outcome != Outcome.CORRECT && card.reviewCardId != null) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { jumpTo(card.reviewCardId!!) }) { Text("Rever o cartão relacionado") }
        }
    }
}

@Composable
fun ReflectionCardView(card: ReflectionCard, vm: ReaderViewModel, courseId: String, sources: Map<String, Source>) {
    val state = vm.answers[card.id] as? AnswerState.Reflection ?: AnswerState.Reflection()
    Column(Modifier.fillMaxWidth()) {
        Kicker("Autoexplicação", color = MaterialTheme.colorScheme.tertiary)
        Spacer(Modifier.height(12.dp))
        if (card.context.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) { card.context.forEach { BlockView(it, courseId, sources) } }
            Spacer(Modifier.height(20.dp))
        }
        MarkupText(card.prompt, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = state.text,
            onValueChange = { vm.update(card.id, state.copy(text = it.take(20_000))) },
            label = { Text("Explique com suas palavras") },
            minLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
        card.hint?.let { hint ->
            Spacer(Modifier.height(8.dp))
            if (state.hintShown) {
                Row {
                    Icon(MnIcons.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    MarkupText(hint, style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                TextButton(onClick = { vm.update(card.id, state.copy(hintShown = true)) }) { Text("Mostrar uma pista") }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (!state.revealed) {
            if (card.modelAnswer != null || card.criteria.isNotEmpty()) {
                Button(onClick = { vm.update(card.id, state.copy(revealed = true)); vm.saveReflection(card) }) { Text("Comparar com uma explicação de referência") }
            } else {
                Button(onClick = { vm.update(card.id, state.copy(revealed = true)); vm.saveReflection(card) }, enabled = state.text.isNotBlank()) { Text("Guardar minha explicação") }
            }
        } else {
            card.modelAnswer?.let { ReferencePanel("Uma explicação possível", it) }
            if (card.criteria.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text("Uma boa explicação…", style = MaterialTheme.typography.labelLarge)
                card.criteria.forEach { app.mnemosyne.ui.components.Bullet(it, Modifier.padding(vertical = 2.dp)) }
            }
            if (state.text.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text("Sua explicação foi guardada neste aparelho.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        SourceNote(card.sourceIds, sources)
    }
}
