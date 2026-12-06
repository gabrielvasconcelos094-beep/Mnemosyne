package app.mnemosyne.ui.progress

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.mnemosyne.coursepackage.model.Tone
import app.mnemosyne.data.LearningStats
import app.mnemosyne.data.Score
import app.mnemosyne.ui.Labels
import app.mnemosyne.ui.LocalContainer
import app.mnemosyne.ui.components.EmptyState
import app.mnemosyne.ui.components.Kicker
import app.mnemosyne.ui.components.ProgressLine
import app.mnemosyne.ui.components.SectionTitle
import app.mnemosyne.ui.theme.LocalTones

/** Below this many attempts a proportion is shown, but flagged as unreliable. */
private const val SMALL_SAMPLE = 5

@Composable
fun ProgressScreen() {
    val c = LocalContainer.current
    var stats by remember { mutableStateOf<LearningStats?>(null) }
    LaunchedEffect(Unit) { stats = c.stats.compute() }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionTitle("Progresso")
        val s = stats
        when {
            s == null -> Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            s.overall.attempts == 0 && s.reviewsLast30Days == 0 && s.lessonsCompleted == 0 -> EmptyState(
                title = "Ainda não há dados",
                body = "Conclua uma aula, responda às perguntas e faça revisões. Aqui você verá como está indo — e se sua confiança acompanha seus acertos.",
            )
            else -> StatsContent(s)
        }
    }
}

@Composable
private fun StatsContent(s: LearningStats) {
    Text(
        "Estes números descrevem seu uso do Mnemosyne: contagens e proporções simples sobre suas próprias respostas. Não medem inteligência nem capacidade, e são pouco confiáveis com poucas respostas.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Figure("${s.lessonsCompleted}", "aulas concluídas", Modifier.weight(1f))
        Figure("${s.reviewsLast7Days}", "revisões em 7 dias", Modifier.weight(1f))
        Figure("${s.dueNext7Days}", "revisões nos próximos 7 dias", Modifier.weight(1f))
    }

    Section("Atividade nas últimas 2 semanas")
    ActivityBars(s.activity14Days)
    Note("Cada barra é um dia: respostas a perguntas mais revisões de flashcards. Estudar um pouco em vários dias tende a funcionar melhor do que muito em um dia só.")

    Section("Desempenho por tipo de pergunta")
    if (s.overall.attempts == 0) {
        Note("Responda às perguntas das aulas para ver aqui seu desempenho.")
    } else {
        ScoreLine("Geral", s.overall)
        s.byPurpose.filter { it.score.attempts > 0 }.forEach { p ->
            ScoreLine(Labels.purpose(p.purpose), p.score, Labels.purposeExplanation(p.purpose))
        }
        Note(
            "Acerto = 1 ponto, parcial = ½, erro = 0; a porcentagem é a média." +
                (s.selfAssessedShare?.let { if (it > 0) " ${Labels.percent(it)} das respostas foram avaliadas por você mesmo (perguntas abertas)." else "" } ?: ""),
        )
    }

    val calibrated = s.calibration.filter { it.score.attempts > 0 }
    if (calibrated.isNotEmpty()) {
        Section("Confiança e acerto")
        calibrated.forEach { ScoreLine("Quando respondeu “${Labels.confidence(it.confidence)}”", it.score) }
        val sure = s.calibration.firstOrNull { it.confidence == 3 }?.score
        val unsure = s.calibration.firstOrNull { it.confidence == 1 }?.score
        val reading = when {
            sure == null || unsure == null || sure.attempts < SMALL_SAMPLE || unsure.attempts < SMALL_SAMPLE ->
                "Ainda há poucas respostas em cada nível para comparar."
            (sure.rate ?: 0.0) - (unsure.rate ?: 0.0) >= 0.15 -> "Sua confiança tem acompanhado seus acertos: quando você se sente seguro, costuma acertar mais."
            else -> "Sua confiança tem acompanhado pouco seus acertos. Vale desconfiar da sensação de “já sei” e testar-se antes de seguir adiante."
        }
        Note(reading)
        if (s.confidentErrors > 0) Note("${s.confidentErrors} respostas marcadas como “Tenho certeza” estavam erradas. Esses são bons pontos para revisar: erros confiantes, quando corrigidos com explicação, costumam ser bem lembrados depois.")
    }

    if (s.lessonCalibration.isNotEmpty()) {
        Section("Sensação de entendimento × perguntas")
        s.lessonCalibration.forEach { l ->
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(l.lessonTitle, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Você disse: ${Labels.understanding(l.understanding)} · Perguntas: ${Labels.percent(l.score.rate)} (${l.score.attempts})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Note("Compara o que você declarou ao fim de cada aula com seu desempenho nas perguntas corrigidas automaticamente daquela aula. Ler com fluência pode dar a impressão de entendimento; as perguntas ajudam a conferir.")
    }

    if (s.difficultConcepts.isNotEmpty()) {
        Section("Conceitos para rever")
        s.difficultConcepts.forEach { ScoreLine(it.concept, it.score) }
        Note("Conceitos com pelo menos 2 respostas e menos de 70% de acerto, conforme as marcações do autor do curso.")
    }

    Section("Revisão espaçada")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Figure("${s.activeFlashcards}", "flashcards na revisão", Modifier.weight(1f))
        Figure("${s.dueNow}", "pendentes agora", Modifier.weight(1f))
        Figure("${s.reviewsLast30Days}", "revisões em 30 dias", Modifier.weight(1f))
    }
    if (s.reviewRetention30Days.attempts > 0) {
        ScoreLine("Lembrados em revisões de cartões maduros (30 dias)", s.reviewRetention30Days)
        Note("Proporção de revisões, de cartões que já saíram da fase de aprendizado, em que você não escolheu “Errei”. O agendamento mira a retenção definida nas configurações; valores muito abaixo dela sugerem que os cartões estão difíceis demais ou longos demais.")
    }
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun Section(text: String) {
    Spacer(Modifier.height(12.dp))
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Figure(value: String, label: String, modifier: Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium, modifier = modifier) {
        Column(Modifier.padding(14.dp).semantics(mergeDescendants = true) {}) {
            Text(value, style = MaterialTheme.typography.headlineSmall)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ScoreLine(label: String, score: Score, explanation: String? = null) {
    val small = score.attempts < SMALL_SAMPLE
    val tone = LocalTones.current[Tone.ACCENT]
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(
                "${Labels.percent(score.rate)} · ${score.attempts} ${if (score.attempts == 1) "resposta" else "respostas"}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        explanation?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Spacer(Modifier.height(4.dp))
        ProgressLine(
            (score.rate ?: 0.0).toFloat(),
            color = if (small) tone.strong.copy(alpha = 0.45f) else tone.strong,
        )
        if (small) Text("Poucos dados", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ActivityBars(days: List<Int>) {
    val color = LocalTones.current[Tone.ACCENT].strong
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val max = (days.maxOrNull() ?: 0).coerceAtLeast(1)
    val activeDays = days.count { it > 0 }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clearAndSetSemantics { contentDescription = "Atividade em ${activeDays} dos últimos 14 dias; hoje: ${days.lastOrNull() ?: 0} práticas." },
    ) {
        val gap = 4.dp.toPx()
        val w = (size.width - gap * (days.size - 1)) / days.size
        days.forEachIndexed { i, v ->
            val x = i * (w + gap)
            drawRoundRect(track, Offset(x, size.height - 2.dp.toPx()), Size(w, 2.dp.toPx()), CornerRadius(1.dp.toPx()))
            if (v > 0) {
                val h = (size.height - 4.dp.toPx()) * v / max + 2.dp.toPx()
                drawRoundRect(color, Offset(x, size.height - h), Size(w, h), CornerRadius(2.dp.toPx()))
            }
        }
    }
    Row(Modifier.fillMaxWidth()) {
        Text("há 2 semanas", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text("hoje", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
