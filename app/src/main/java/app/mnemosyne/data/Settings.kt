package app.mnemosyne.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** SEPIA is a warm light theme for long reading; BLACK is a dark theme with a true-black background (OLED). */
enum class ThemeMode { SYSTEM, LIGHT, SEPIA, DARK, BLACK }
enum class ReadingFont { SERIF, SANS }

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Extra text scale on top of the system font size. */
    val textScale: Float = 1f,
    val readingFont: ReadingFont = ReadingFont.SERIF,
    /** Extra line height in reading text. */
    val wideLineSpacing: Boolean = false,
    val reduceMotion: Boolean = false,
    /** Ask "how sure are you?" before showing feedback. */
    val askConfidence: Boolean = true,
    /** FSRS target retention. */
    val desiredRetention: Float = 0.9f,
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val theme = stringPreferencesKey("theme")
        val textScale = floatPreferencesKey("text_scale")
        val font = stringPreferencesKey("reading_font")
        val wideLines = booleanPreferencesKey("wide_line_spacing")
        val reduceMotion = booleanPreferencesKey("reduce_motion")
        val askConfidence = booleanPreferencesKey("ask_confidence")
        val retention = floatPreferencesKey("desired_retention")
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { p ->
        UserSettings(
            themeMode = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            textScale = (p[Keys.textScale] ?: 1f).coerceIn(0.85f, 1.6f),
            readingFont = p[Keys.font]?.let { runCatching { ReadingFont.valueOf(it) }.getOrNull() } ?: ReadingFont.SERIF,
            wideLineSpacing = p[Keys.wideLines] ?: false,
            reduceMotion = p[Keys.reduceMotion] ?: false,
            askConfidence = p[Keys.askConfidence] ?: true,
            desiredRetention = (p[Keys.retention] ?: 0.9f).coerceIn(0.8f, 0.95f),
        )
    }

    suspend fun update(change: (UserSettings) -> UserSettings) {
        context.dataStore.edit { p ->
            val current = UserSettings(
                themeMode = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
                textScale = p[Keys.textScale] ?: 1f,
                readingFont = p[Keys.font]?.let { runCatching { ReadingFont.valueOf(it) }.getOrNull() } ?: ReadingFont.SERIF,
                wideLineSpacing = p[Keys.wideLines] ?: false,
                reduceMotion = p[Keys.reduceMotion] ?: false,
                askConfidence = p[Keys.askConfidence] ?: true,
                desiredRetention = p[Keys.retention] ?: 0.9f,
            )
            val next = change(current)
            p[Keys.theme] = next.themeMode.name
            p[Keys.textScale] = next.textScale.coerceIn(0.85f, 1.6f)
            p[Keys.font] = next.readingFont.name
            p[Keys.wideLines] = next.wideLineSpacing
            p[Keys.reduceMotion] = next.reduceMotion
            p[Keys.askConfidence] = next.askConfidence
            p[Keys.retention] = next.desiredRetention.coerceIn(0.8f, 0.95f)
        }
    }
}
