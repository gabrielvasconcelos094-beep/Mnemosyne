package app.mnemosyne.ui

import android.content.Context
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.mnemosyne.AppContainer
import app.mnemosyne.coursepackage.Issue
import app.mnemosyne.data.ImportOutcome
import app.mnemosyne.data.UserSettings
import app.mnemosyne.ui.components.MnIcons
import app.mnemosyne.ui.course.CourseScreen
import app.mnemosyne.ui.home.HomeScreen
import app.mnemosyne.ui.library.LibraryScreen
import app.mnemosyne.ui.progress.ProgressScreen
import app.mnemosyne.ui.reader.ReaderScreen
import app.mnemosyne.ui.review.FlashcardEditorScreen
import app.mnemosyne.ui.review.ReviewScreen
import app.mnemosyne.ui.review.ReviewSessionScreen
import app.mnemosyne.ui.settings.SettingsScreen
import app.mnemosyne.ui.authoring.AuthoringScreen
import app.mnemosyne.ui.authoring.CoursePrompt
import app.mnemosyne.ui.theme.MnemosyneTheme
import app.mnemosyne.ui.theme.isDarkTheme
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

// ---------- Routes ----------

@Serializable object HomeRoute
@Serializable object LibraryRoute
@Serializable object ReviewRoute
@Serializable object ProgressRoute
@Serializable object SettingsRoute
@Serializable object AuthoringRoute
@Serializable object ReviewSessionRoute
@Serializable data class CourseRoute(val courseId: String)
@Serializable data class ReaderRoute(val courseId: String, val lessonId: String, val startCardId: String? = null)
@Serializable data class FlashcardEditorRoute(
    val flashcardId: String? = null,
    val courseId: String? = null,
    val lessonId: String? = null,
    val cardId: String? = null,
)

val LocalContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer not provided") }

/** Asset bundled in the APK and generated from examples/demo-course at build time. */
const val DEMO_ASSET = "demo/fundamentos-da-memoria.mnemosyne"

// ---------- Import ----------

sealed interface ImportUiState {
    data object Idle : ImportUiState
    data object Running : ImportUiState
    data class Done(val outcome: ImportOutcome) : ImportUiState
}

class ImportController(private val container: AppContainer, private val context: Context) {
    var state by mutableStateOf<ImportUiState>(ImportUiState.Idle)
        private set

    suspend fun importUri(uri: Uri) = execute { context.contentResolver.openInputStream(uri) ?: error("Não foi possível abrir o arquivo.") }

    suspend fun importDemo() = execute { context.assets.open(DEMO_ASSET) }

    /** Imports a course.json pasted from a chat answer (prose and ``` fences are tolerated). */
    suspend fun importText(text: String?) {
        val json = text?.let(CoursePrompt::extractJson)
        if (json == null) {
            state = ImportUiState.Done(
                ImportOutcome.Rejected(
                    listOf(
                        Issue(
                            app.mnemosyne.coursepackage.Severity.ERROR, "clipboard.empty", "área de transferência",
                            "Não há um curso no texto copiado. Na resposta da IA, use o botão de copiar do bloco de código (o texto começa com “{” e termina com “}”) e tente de novo.",
                        ),
                    ),
                    emptyList(),
                    fromClipboard = true,
                ),
            )
            return
        }
        val bytes = json.toByteArray(Charsets.UTF_8)
        execute { java.io.ByteArrayInputStream(bytes) }
    }

    private suspend fun execute(open: () -> java.io.InputStream) {
        state = ImportUiState.Running
        state = ImportUiState.Done(
            try {
                container.importer.import(open).also {
                    if (it is ImportOutcome.Imported) container.study.activateFlashcardsOfCompletedLessons(it.courseId)
                }
            } catch (e: Exception) {
                ImportOutcome.Rejected(listOf(Issue(app.mnemosyne.coursepackage.Severity.ERROR, "io", "arquivo", e.message ?: "Erro de leitura.")), emptyList())
            },
        )
    }

    fun dismiss() { state = ImportUiState.Idle }
}

val LocalImport = staticCompositionLocalOf<ImportActions> { error("ImportActions not provided") }

/** What screens can trigger: pick a file, paste a course.json, or install the demo course. */
data class ImportActions(val pickFile: () -> Unit, val importDemo: () -> Unit, val pasteText: () -> Unit = {})

// ---------- App ----------

@Composable
fun MnemosyneApp(container: AppContainer) {
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = UserSettings())
    val context = LocalContext.current
    val systemAnimationsOff = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    MnemosyneTheme(
        themeMode = settings.themeMode,
        readingFont = settings.readingFont,
        textScale = settings.textScale,
        reduceMotion = settings.reduceMotion || systemAnimationsOff,
        wideLineSpacing = settings.wideLineSpacing,
    ) {
        SystemBarIcons(dark = isDarkTheme(settings.themeMode))
        val nav = rememberNavController()
        val scope = rememberCoroutineScope()
        val importer = remember { ImportController(container, context.applicationContext) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) scope.launch { importer.importUri(uri) }
        }
        val actions = remember {
            ImportActions(
                pickFile = { picker.launch(arrayOf("application/zip", "application/json", "application/octet-stream", "*/*")) },
                importDemo = { scope.launch { importer.importDemo() } },
                pasteText = { scope.launch { importer.importText(Clipboard.read(context)) } },
            )
        }
        CompositionLocalProvider(LocalContainer provides container, LocalImport provides actions) {
            AppScaffold(nav, settings)
            ImportDialog(importer) { courseId ->
                importer.dismiss()
                nav.navigate(CourseRoute(courseId))
            }
        }
    }
}

private data class Tab(val route: Any, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(HomeRoute, "Hoje", MnIcons.Today),
    Tab(LibraryRoute, "Biblioteca", MnIcons.Library),
    Tab(ReviewRoute, "Revisão", MnIcons.Review),
    Tab(ProgressRoute, "Progresso", MnIcons.Progress),
)

@Composable
private fun AppScaffold(nav: NavHostController, settings: UserSettings) {
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    val onTab = tabs.any { t -> destination?.hasRoute(t.route::class) == true }
    val reduceMotion = app.mnemosyne.ui.theme.LocalReadingPrefs.current.reduceMotion

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (onTab) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 0.dp) {
                    tabs.forEach { tab ->
                        val selected = destination?.hasRoute(tab.route::class) == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = HomeRoute,
            modifier = Modifier.padding(bottom = padding.calculateBottomPadding()),
            enterTransition = { if (reduceMotion) EnterTransition.None else fadeIn() },
            exitTransition = { if (reduceMotion) ExitTransition.None else fadeOut() },
        ) {
            composable<HomeRoute> {
                HomeScreen(
                    openCourse = { nav.navigate(CourseRoute(it)) },
                    openLesson = { c, l -> nav.navigate(ReaderRoute(c, l)) },
                    startReview = { nav.navigate(ReviewSessionRoute) },
                    openLibrary = { nav.navigate(LibraryRoute) },
                    openSettings = { nav.navigate(SettingsRoute) },
                    openAuthoring = { nav.navigate(AuthoringRoute) },
                )
            }
            composable<LibraryRoute> {
                LibraryScreen(
                    openAuthoring = { nav.navigate(AuthoringRoute) },
                    openCourse = { nav.navigate(CourseRoute(it)) },
                    openCard = { c, l, card -> nav.navigate(ReaderRoute(c, l, card)) },
                )
            }
            composable<ReviewRoute> {
                ReviewScreen(
                    startSession = { nav.navigate(ReviewSessionRoute) },
                    editFlashcard = { nav.navigate(FlashcardEditorRoute(flashcardId = it)) },
                    newFlashcard = { nav.navigate(FlashcardEditorRoute()) },
                )
            }
            composable<ProgressRoute> { ProgressScreen() }
            composable<SettingsRoute> { SettingsScreen(onBack = { nav.popBackStack() }, openAuthoring = { nav.navigate(AuthoringRoute) }) }
            composable<AuthoringRoute> { AuthoringScreen(onBack = { nav.popBackStack() }) }
            composable<CourseRoute> { back ->
                val route = back.toRoute<CourseRoute>()
                CourseScreen(
                    courseId = route.courseId,
                    onBack = { nav.popBackStack() },
                    openLesson = { lesson, card -> nav.navigate(ReaderRoute(route.courseId, lesson, card)) },
                )
            }
            composable<ReaderRoute> { back ->
                val route = back.toRoute<ReaderRoute>()
                ReaderScreen(
                    courseId = route.courseId,
                    lessonId = route.lessonId,
                    startCardId = route.startCardId,
                    onClose = { nav.popBackStack() },
                    openLesson = { next ->
                        nav.navigate(ReaderRoute(route.courseId, next)) { popUpTo<ReaderRoute> { inclusive = true } }
                    },
                    makeFlashcard = { cardId -> nav.navigate(FlashcardEditorRoute(courseId = route.courseId, lessonId = route.lessonId, cardId = cardId)) },
                )
            }
            composable<ReviewSessionRoute> { ReviewSessionScreen(onClose = { nav.popBackStack() }) }
            composable<FlashcardEditorRoute> { back ->
                val r = back.toRoute<FlashcardEditorRoute>()
                FlashcardEditorScreen(r.flashcardId, r.courseId, r.lessonId, r.cardId, onDone = { nav.popBackStack() })
            }
        }
    }
}

@Composable
private fun ImportDialog(controller: ImportController, openCourse: (String) -> Unit) {
    val context = LocalContext.current
    when (val s = controller.state) {
        ImportUiState.Idle -> Unit
        ImportUiState.Running -> AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            title = { Text("Importando curso") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(16.dp))
                    Text("Verificando a estrutura e a segurança do pacote…")
                }
            },
        )
        is ImportUiState.Done -> when (val o = s.outcome) {
            is ImportOutcome.Imported -> AlertDialog(
                onDismissRequest = controller::dismiss,
                title = { Text(if (o.updatedFrom != null) "Curso atualizado" else "Curso importado") },
                text = {
                    Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                        Text(o.title, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        if (o.updatedFrom != null) {
                            Text("Versão ${o.updatedFrom} → ${o.version}. Seu progresso, respostas, marcadores e revisões foram preservados.")
                            Spacer(Modifier.height(8.dp))
                        }
                        Text(
                            "A estrutura do pacote foi validada. Isso não garante que o conteúdo seja correto: ele foi produzido externamente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (o.warnings.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Text("Observações (${o.warnings.size})", style = MaterialTheme.typography.labelLarge)
                            o.warnings.take(12).forEach { IssueLine(it) }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { openCourse(o.courseId) }) { Text("Abrir curso") } },
                dismissButton = { TextButton(onClick = controller::dismiss) { Text("Fechar") } },
            )
            is ImportOutcome.Rejected -> AlertDialog(
                onDismissRequest = controller::dismiss,
                title = { Text("Não foi possível importar") },
                text = {
                    Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                        Text("O pacote tem problemas que impedem a importação. Nada foi alterado na sua biblioteca.")
                        Spacer(Modifier.height(12.dp))
                        o.errors.take(20).forEach { IssueLine(it) }
                        if (o.errors.size > 20) Text("… e mais ${o.errors.size - 20} problemas.")
                        if (!o.fromClipboard) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "Copie os erros e cole na conversa com a IA que produziu o curso: a mensagem já pede a versão corrigida.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                confirmButton = {
                    if (o.fromClipboard) {
                        TextButton(onClick = controller::dismiss) { Text("Entendi") }
                    } else {
                        TextButton(onClick = {
                            Clipboard.copy(context, "Erros do Mnemosyne", CoursePrompt.fixRequest(o.errors, o.warnings))
                            controller.dismiss()
                        }) { Text("Copiar os erros para a IA") }
                    }
                },
                dismissButton = { if (!o.fromClipboard) TextButton(onClick = controller::dismiss) { Text("Fechar") } },
            )
        }
    }
}

@Composable
private fun IssueLine(issue: Issue) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(issue.message, style = MaterialTheme.typography.bodyMedium)
        Text(issue.path, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Status/navigation bar icons must contrast with the app theme, which can differ from the system's. */
@Composable
private fun SystemBarIcons(dark: Boolean) {
    val view = androidx.compose.ui.platform.LocalView.current
    if (view.isInEditMode) return
    androidx.compose.runtime.SideEffect {
        val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
        androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}
