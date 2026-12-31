package id.septianadi27.komikbox.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

data class AppSettings(
    val baseUrl: String = ApiClient.DEFAULT_BASE,
    val theme: String = "system",
    val lowQuality: Boolean = false,
    val autoScrollSpeed: Float = 90f,
    val autoNext: Boolean = true,
    val autoNextDelay: Int = 3,
    val alwaysAwake: Boolean = true,
    val awakeMinutes: Int = 60,
    val tapToScroll: Boolean = false,
    val hasOnboarded: Boolean = false
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val baseUrl = stringPreferencesKey("base_url")
        val theme = stringPreferencesKey("theme")
        val lowQuality = booleanPreferencesKey("low_quality")
        val autoScrollSpeed = doublePreferencesKey("auto_scroll_speed")
        val autoNext = booleanPreferencesKey("auto_next")
        val autoNextDelay = intPreferencesKey("auto_next_delay")
        val alwaysAwake = booleanPreferencesKey("always_awake")
        val awakeMinutes = intPreferencesKey("awake_minutes")
        val tapToScroll = booleanPreferencesKey("tap_to_scroll")
        val onboarded = booleanPreferencesKey("onboarded")
    }

    val flow: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            baseUrl = p[Keys.baseUrl] ?: ApiClient.DEFAULT_BASE,
            theme = p[Keys.theme] ?: "system",
            lowQuality = p[Keys.lowQuality] ?: false,
            autoScrollSpeed = (p[Keys.autoScrollSpeed] ?: 90.0).toFloat(),
            autoNext = p[Keys.autoNext] ?: true,
            autoNextDelay = p[Keys.autoNextDelay] ?: 3,
            alwaysAwake = p[Keys.alwaysAwake] ?: true,
            awakeMinutes = p[Keys.awakeMinutes] ?: 60,
            tapToScroll = p[Keys.tapToScroll] ?: false,
            hasOnboarded = p[Keys.onboarded] ?: false
        )
    }

    private suspend fun set(block: suspend (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }

    suspend fun setBaseUrl(v: String) = set { it[Keys.baseUrl] = v.trim() }
    suspend fun setTheme(v: String) = set { it[Keys.theme] = v }
    suspend fun setLowQuality(v: Boolean) = set { it[Keys.lowQuality] = v }
    suspend fun setAutoScrollSpeed(v: Float) = set { it[Keys.autoScrollSpeed] = v.toDouble() }
    suspend fun setAutoNext(v: Boolean) = set { it[Keys.autoNext] = v }
    suspend fun setAutoNextDelay(v: Int) = set { it[Keys.autoNextDelay] = v }
    suspend fun setAlwaysAwake(v: Boolean) = set { it[Keys.alwaysAwake] = v }
    suspend fun setAwakeMinutes(v: Int) = set { it[Keys.awakeMinutes] = v }
    suspend fun setTapToScroll(v: Boolean) = set { it[Keys.tapToScroll] = v }
    suspend fun setOnboarded() = set { it[Keys.onboarded] = true }
}
