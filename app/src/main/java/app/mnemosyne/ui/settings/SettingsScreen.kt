package app.mnemosyne.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.mnemosyne.BuildConfig
import app.mnemosyne.coursepackage.PackageFormat
import app.mnemosyne.data.ReadingFont
import app.mnemosyne.data.RestoreOutcome
import app.mnemosyne.data.ThemeMode
import app.mnemosyne.data.UserSettings
import app.mnemosyne.ui.LocalContainer
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private sealed interface BackupUi {
    data object Idle : BackupUi
    data class Working(val message: String) : BackupUi
    data class Message(val title: String, val body: String) : BackupUi
    data class ConfirmRestore(val uri: android.net.Uri) : BackupUi
}

@Composable
fun SettingsScreen(onBack: () -> Unit, openAuthoring: () -> Unit = {}) {
    val c = LocalContainer.current
    val context = LocalContext.current
    val settings by c.settings.settings.collectAsStateWithLifecycle(initialValue = UserSettings())
    val scope = rememberCoroutineScope()
    var backupUi by remember { mutableStateOf<BackupUi>(BackupUi.Idle) }
    var showLicenses by remember { mutableStateOf(false) }
    fun update(change: (UserSettings) -> UserSettings) { scope.launch { c.settings.update(change) } }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            backupUi = BackupUi.Working("Gerando backup…")
            backupUi = try {
                context.contentResolver.openOutputStream(uri)?.use { c.backup.export(it) } ?: error("Não foi possível gravar o arquivo.")
                BackupUi.Message("Backup salvo", "O arquivo contém seus cursos e todo o seu histórico. Guarde-o em um lugar seguro: ele não é criptografado.")
            } catch (e: Exception) {
                BackupUi.Message("Falha no backup", e.message ?: "Erro ao gravar o arquivo.")
            }
        }
    }
    val restorer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) backupUi = BackupUi.ConfirmRestore(uri)
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
            Text("Configurações", style = MaterialTheme.typography.titleLarge)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Group("Leitura")
            Label("Tema")
            Choices(
                listOf(
                    ThemeMode.SYSTEM to "Do sistema",
                    ThemeMode.LIGHT to "Claro",
                    ThemeMode.SEPIA to "Sépia",
                    ThemeMode.DARK to "Escuro",
                    ThemeMode.BLACK to "Preto",
                ),
                settings.themeMode,
            ) { v -> update { it.copy(themeMode = v) } }
            Label("Fonte do texto")
            Choices(listOf(ReadingFont.SERIF to "Serifada (Literata)", ReadingFont.SANS to "Sem serifa"), settings.readingFont) { v ->
                update { it.copy(readingFont = v) }
            }
            SettingSlider(
                label = { "Tamanho do texto: ${(it * 100).roundToInt()}%" },
                value = settings.textScale,
                range = 0.85f..1.6f,
                steps = 14,
                quantize = { (it * 20).roundToInt() / 20f },
                onCommit = { v -> update { it.copy(textScale = v) } },
            )
            Text(
                "Soma-se ao tamanho de fonte definido no sistema.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Sépia: papel quente e tinta marrom, com menos brilho, para leituras longas. Preto: fundo totalmente preto, que economiza bateria em telas OLED e reduz o brilho à noite.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Toggle("Linhas mais espaçadas", "Aumenta o espaço entre as linhas do texto das aulas.", settings.wideLineSpacing) { v ->
                update { it.copy(wideLineSpacing = v) }
            }
            Toggle("Reduzir movimento", "Desliga animações de transição. Também segue a configuração de animações do sistema.", settings.reduceMotion) { v ->
                update { it.copy(reduceMotion = v) }
            }

            Group("Prática")
            Toggle(
                "Perguntar minha confiança",
                "Antes de verificar uma resposta, pergunta quão seguro você está. Isso alimenta a comparação entre confiança e acerto na tela de progresso.",
                settings.askConfidence,
            ) { v -> update { it.copy(askConfidence = v) } }
            SettingSlider(
                label = { "Retenção desejada na revisão: ${(it * 100).roundToInt()}%" },
                value = settings.desiredRetention,
                range = 0.8f..0.95f,
                steps = 14,
                quantize = { (it * 100).roundToInt() / 100f },
                onCommit = { v -> update { it.copy(desiredRetention = v) } },
            )
            Text(
                "Probabilidade de lembrar que o agendador (FSRS) procura manter no momento de cada revisão. Valores mais altos significam revisões mais frequentes; 90% é o padrão. Mudanças valem para as próximas revisões.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Group("Seus dados")
            Text(
                "Tudo fica neste aparelho. O Mnemosyne não tem conta, servidor, anúncios nem rastreamento, e não faz backup automático na nuvem. Faça backups manuais de vez em quando.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { exporter.launch(c.backup.suggestedFileName()) }) { Text("Exportar backup") }
                OutlinedButton(onClick = { restorer.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }) { Text("Restaurar") }
            }

            Group("Cursos")
            Text(
                "Para criar um curso, o app prepara um prompt com todas as instruções do formato para você colar numa IA externa.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(onClick = openAuthoring) { Text("Criar curso com IA") }

            Group("Sobre")
            Text("Mnemosyne ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium)
            Text(
                "Formato de curso: ${PackageFormat.FORMAT_ID} ${PackageFormat.CURRENT_VERSION}. Os cursos são produzidos fora do app; o Mnemosyne valida a estrutura, não a veracidade do conteúdo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = { showLicenses = true }) { Text("Licenças de terceiros") }
            Spacer(Modifier.height(24.dp))
        }
    }

    when (val ui = backupUi) {
        BackupUi.Idle -> Unit
        is BackupUi.Working -> AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(16.dp))
                    Text(ui.message)
                }
            },
        )
        is BackupUi.Message -> AlertDialog(
            onDismissRequest = { backupUi = BackupUi.Idle },
            title = { Text(ui.title) },
            text = { Text(ui.body) },
            confirmButton = { TextButton(onClick = { backupUi = BackupUi.Idle }) { Text("OK") } },
        )
        is BackupUi.ConfirmRestore -> AlertDialog(
            onDismissRequest = { backupUi = BackupUi.Idle },
            title = { Text("Restaurar backup?") },
            text = { Text("Seu histórico atual (progresso, respostas, flashcards e revisões) será substituído pelo do backup. Os cursos do backup serão reimportados. Considere exportar um backup do estado atual antes.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        backupUi = BackupUi.Working("Restaurando…")
                        val outcome = try {
                            context.contentResolver.openInputStream(ui.uri)?.use { c.backup.restore(it) }
                                ?: RestoreOutcome.Failed("Não foi possível abrir o arquivo.")
                        } catch (e: Exception) {
                            RestoreOutcome.Failed(e.message ?: "Erro de leitura.")
                        }
                        backupUi = when (outcome) {
                            is RestoreOutcome.Restored -> BackupUi.Message(
                                "Backup restaurado",
                                "${outcome.courses} cursos restaurados." +
                                    if (outcome.failedPackages.isNotEmpty()) " Não foi possível reimportar: ${outcome.failedPackages.joinToString()}." else "",
                            )
                            is RestoreOutcome.Failed -> BackupUi.Message("Não foi possível restaurar", outcome.reason + " Nada foi alterado.")
                        }
                    }
                }) { Text("Restaurar") }
            },
            dismissButton = { TextButton(onClick = { backupUi = BackupUi.Idle }) { Text("Cancelar") } },
        )
    }

    if (showLicenses) {
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            title = { Text("Licenças") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Literata — fonte de Type Together, SIL Open Font License 1.1.")
                    Text("FSRS (java-fsrs) — Open Spaced Repetition, licença MIT.")
                    Text("AndroidX, Jetpack Compose, Room, DataStore, Navigation — Apache License 2.0.")
                    Text("Kotlin e kotlinx.serialization — Apache License 2.0.")
                    Text("Os textos completos acompanham o código-fonte.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { showLicenses = false }) { Text("Fechar") } },
        )
    }
}

@Composable
private fun Group(text: String) {
    Spacer(Modifier.height(12.dp))
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { heading() })
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
}

/** Slider that keeps its own value while dragging and stores it once, when released. */
@Composable
private fun SettingSlider(
    label: (Float) -> String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    quantize: (Float) -> Float,
    onCommit: (Float) -> Unit,
) {
    val state = remember(range, steps) { SliderState(value, steps, range) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(value) { if (!dragging) state.value = value }
    val text = label(state.value)
    Label(text)
    Slider(
        state = state,
        onValueChange = { dragging = true; state.value = quantize(it) },
        onValueChangeFinished = { dragging = false; onCommit(state.value) },
        modifier = Modifier.semantics { stateDescription = text },
    )
}

@Composable
private fun <T> Choices(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label) })
        }
    }
}

@Composable
private fun Toggle(title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
