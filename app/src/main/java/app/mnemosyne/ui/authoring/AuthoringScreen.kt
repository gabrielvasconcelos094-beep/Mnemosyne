package app.mnemosyne.ui.authoring

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mnemosyne.ui.Clipboard
import app.mnemosyne.ui.LocalImport
import app.mnemosyne.ui.components.Kicker

/**
 * "Create a course with an AI": the app never calls an AI. It assembles a self-contained
 * prompt (format, pedagogy and honesty rules, a valid example) for the learner to paste
 * into any chat AI, then imports the answer from the clipboard or from a file.
 */
@Composable
fun AuthoringScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val import = LocalImport.current
    val template = remember { context.assets.open(CoursePrompt.TEMPLATE_ASSET).bufferedReader().use { it.readText() } }

    var topic by rememberSaveable { mutableStateOf("") }
    var audience by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var depth by rememberSaveable { mutableStateOf(CoursePrompt.Depth.INTERMEDIATE) }
    var size by rememberSaveable { mutableStateOf(CoursePrompt.Size.MEDIUM) }
    var explanation by rememberSaveable { mutableStateOf(CoursePrompt.Explanation.ACCESSIBLE) }
    var cardLength by rememberSaveable { mutableStateOf(CoursePrompt.CardLength.SHORT) }
    var language by rememberSaveable { mutableStateOf(CoursePrompt.Language.PT_BR) }
    var languageLevel by rememberSaveable { mutableStateOf(CoursePrompt.LanguageLevel.INTERMEDIATE) }
    var images by rememberSaveable { mutableStateOf(CoursePrompt.Images.BUILT_IN) }
    var copied by remember { mutableStateOf(false) }
    var showPrompt by rememberSaveable { mutableStateOf(false) }

    val prompt = CoursePrompt.build(
        template,
        CoursePrompt.Request(topic, audience, depth, size, explanation, cardLength, language, languageLevel, images, notes),
    )

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
            Text("Criar curso com IA", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "O Mnemosyne não gera cursos. Você pede o curso a uma IA de sua escolha (ChatGPT, Claude, Gemini…) com o prompt abaixo e importa a resposta aqui. O prompt já contém o formato completo: não é preciso anexar mais nada além do seu material.",
                style = MaterialTheme.typography.bodyMedium,
            )

            Step("1", "Descreva o curso")
            OutlinedTextField(
                value = topic, onValueChange = { topic = it.take(1_000) },
                label = { Text("Assunto ou material") },
                placeholder = { Text("Ex.: o livro que vou anexar (capítulos 1–5), ou “a Revolução Francesa”") },
                minLines = 2, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = audience, onValueChange = { audience = it.take(500) },
                label = { Text("Para quem (opcional)") },
                placeholder = { Text("Ex.: estudante de Direito no 2º ano") },
                modifier = Modifier.fillMaxWidth(),
            )
            Choice("Idioma do curso", CoursePrompt.Language.entries, language, { language = it }, { it.label })
            if (language != CoursePrompt.Language.PT_BR) {
                Choice(
                    "Seu nível nesse idioma", CoursePrompt.LanguageLevel.entries, languageLevel, { languageLevel = it }, { it.label },
                    hint = "A IA ajusta o vocabulário e as frases ao seu nível. A interface do app continua em português.",
                )
            }
            Choice(
                "Explicação", CoursePrompt.Explanation.entries, explanation, { explanation = it }, { it.label },
                hint = explanation.hint + " Muda o jeito de escrever, não o conteúdo.",
            )
            Choice("Tamanho dos cartões", CoursePrompt.CardLength.entries, cardLength, { cardLength = it }, { it.label }, hint = cardLength.hint)
            Choice(
                "Profundidade", CoursePrompt.Depth.entries, depth, { depth = it }, { it.label },
                hint = "Quanto do assunto o curso cobre. Mais profundidade traz mais cartões, não cartões mais longos.",
            )
            Choice(
                "Tamanho do curso", CoursePrompt.Size.entries, size, { size = it }, { it.label },
                hint = size.description.substringAfter("— ").replaceFirstChar { it.uppercase() } + ".",
            )
            Choice(
                "Ilustrações", CoursePrompt.Images.entries, images, { images = it }, { it.label },
                hint = images.hint + if (images == CoursePrompt.Images.BUILT_IN) " Diagramas, gráficos e pictogramas desenhados pelo próprio app." else " A IA entrega um arquivo .mnemosyne; use “Importar arquivo”.",
            )
            OutlinedTextField(
                value = notes, onValueChange = { notes = it.take(2_000) },
                label = { Text("Observações (opcional)") },
                placeholder = { Text("Ex.: dar ênfase a exemplos práticos; incluir as críticas ao autor") },
                minLines = 2, modifier = Modifier.fillMaxWidth(),
            )

            Step("2", "Leve o prompt para a IA")
            Text(
                "Abra uma conversa nova na IA, anexe o livro ou o PDF (se houver) e cole o prompt.",
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { Clipboard.copy(context, "Prompt do Mnemosyne", prompt); copied = true }) { Text("Copiar prompt") }
                OutlinedButton(onClick = { Clipboard.share(context, "Enviar o prompt para…", prompt) }) { Text("Enviar para um app") }
            }
            if (copied) {
                Text("Prompt copiado. Agora cole na conversa com a IA.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
            }
            TextButton(onClick = { showPrompt = !showPrompt }) { Text(if (showPrompt) "Esconder o prompt" else "Ver o prompt (${prompt.length / 1000} mil caracteres)") }
            if (showPrompt) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                    SelectionContainer {
                        Text(prompt, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            Step("3", "Traga o curso para o app")
            Text(
                "Se a IA responder com um bloco de código, toque no botão de copiar do bloco e depois em “Importar o texto copiado”. Se ela entregar um arquivo course.json, baixe-o e use “Importar arquivo”.",
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = import.pasteText) { Text("Importar o texto copiado") }
                OutlinedButton(onClick = import.pickFile) { Text("Importar arquivo") }
            }

            Step("4", "Se der erro")
            Text(
                "O app mostra o que está errado e oferece “Copiar os erros para a IA”. Cole na mesma conversa: a mensagem já pede a correção.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "A importação confere a estrutura do curso, não a veracidade do conteúdo. Confira as referências e as respostas, sobretudo no que for importante para você. Cursos longos podem vir em partes; cada parte é importada como um curso.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun <T> Choice(
    title: String,
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    hint: String? = null,
) {
    Column(Modifier.padding(top = 4.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { o -> FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(label(o)) }) }
        }
        hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun Step(number: String, title: String) {
    Column(Modifier.padding(top = 14.dp)) {
        Kicker("Passo $number")
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
    }
}
