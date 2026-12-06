package app.mnemosyne

import android.content.Context
import app.mnemosyne.data.BackupManager
import app.mnemosyne.data.CourseFiles
import app.mnemosyne.data.CourseImporter
import app.mnemosyne.data.FlashcardRepository
import app.mnemosyne.data.LibraryRepository
import app.mnemosyne.data.SettingsRepository
import app.mnemosyne.data.StatsRepository
import app.mnemosyne.data.StudyRepository
import app.mnemosyne.data.db.MnemosyneDatabase
import app.mnemosyne.srs.FsrsSpacedRepetition
import app.mnemosyne.srs.SpacedRepetitionScheduler
import app.mnemosyne.ui.components.ImageLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Manual dependency container. The graph is small and stable, so a DI framework would add
 * build complexity without benefit (ADR-0001).
 */
class AppContainer(context: Context, val database: MnemosyneDatabase = MnemosyneDatabase.create(context)) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settings = SettingsRepository(context)
    val files = CourseFiles(context.filesDir, context.cacheDir)

    @Volatile
    private var scheduler: SpacedRepetitionScheduler = FsrsSpacedRepetition()
    private val currentScheduler: () -> SpacedRepetitionScheduler = { scheduler }

    val importer = CourseImporter(database, files)
    val library = LibraryRepository(database, files)
    val study = StudyRepository(database, currentScheduler)
    val flashcards = FlashcardRepository(database, currentScheduler)
    val stats = StatsRepository(database)
    val backup = BackupManager(database, files, importer)
    val images = ImageLoader(maxBytes = 24 * 1024 * 1024)

    init {
        appScope.launch {
            settings.settings.map { it.desiredRetention }.distinctUntilChanged().collect { r ->
                scheduler = FsrsSpacedRepetition(desiredRetention = r.toDouble())
            }
        }
    }
}
