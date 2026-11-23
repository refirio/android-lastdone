package org.refirio.lastdone.data.local.preferences

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.text.Normalizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONException

class RecentIconsStore(private val dataStore: DataStore<Preferences>) {
    val icons = dataStore.data.map { decode(it[KEY]) }.catch { error ->
        Log.w("LastDone", "Failed to read recent icons", error)
        emit(emptyList())
    }.distinctUntilChanged()

    // This auxiliary write runs only after Room has committed. A failed write is
    // logged and another successful item save can record the icon again.
    suspend fun recordAfterSave(icon: String?) {
        if (icon.isNullOrBlank()) return

        try {
            dataStore.edit { preferences ->
                val updated = (listOf(icon) + decode(preferences[KEY]))
                    .distinctBy { Normalizer.normalize(it, Normalizer.Form.NFC) }
                    .take(MAX_ICONS)
                preferences[KEY] = JSONArray(updated).toString()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w("LastDone", "Failed to update recent icons after item save", error)
        }
    }

    private fun decode(json: String?): List<String> {
        if (json == null) return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map { array.getString(it) }
        } catch (error: JSONException) {
            Log.w("LastDone", "Could not decode recent icons", error)
            emptyList()
        }
    }

    private companion object {
        val KEY = stringPreferencesKey("recent_icons")
        const val MAX_ICONS = 10
    }
}
