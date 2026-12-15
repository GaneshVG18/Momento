package app.memento.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.memento.core.settings.MementoSettings
import app.memento.core.settings.SettingsCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlin.random.Random

private val Context.store: DataStore<Preferences> by preferencesDataStore(
    name = "memento",
    // A file that cannot be read at all is replaced by an empty one rather than crashing the app.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/**
 * All of MEMENTO's settings, stored on this device only, as one versioned JSON document inside
 * Preferences DataStore. Using the same codec as export/restore means there is exactly one
 * format to keep correct, and a field that fails to parse falls back to its default instead of
 * losing everything else.
 */
class SettingsRepository(context: Context) {

    private val store = context.applicationContext.store

    val settings: Flow<MementoSettings> = store.data.map { prefs -> read(prefs) }

    suspend fun current(): MementoSettings = settings.first()

    suspend fun update(transform: (MementoSettings) -> MementoSettings) {
        store.edit { prefs ->
            val next = transform(read(prefs)).withSalt()
            prefs[KEY] = SettingsCodec.encode(next)
        }
    }

    /** Wipes everything, including the rotation salt. */
    suspend fun reset() {
        store.edit { it.clear() }
    }

    private fun read(prefs: Preferences): MementoSettings {
        val raw = prefs[KEY] ?: return MementoSettings()
        return when (val result = SettingsCodec.decode(raw, fallbackSalt = 0L)) {
            is SettingsCodec.DecodeResult.Ok -> result.settings
            is SettingsCodec.DecodeResult.Rejected -> MementoSettings()
        }
    }

    private fun MementoSettings.withSalt(): MementoSettings =
        if (installSalt != 0L) this else copy(installSalt = Random.nextLong().let { if (it == 0L) 1L else it })

    private companion object {
        val KEY = stringPreferencesKey("settings_v1")
    }
}
