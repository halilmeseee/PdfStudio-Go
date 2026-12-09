package com.halil.pdfstudiogo.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.halil.pdfstudiogo.model.RecentFileEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.recentDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pdfstudio_recent_files"
)

class RecentFilesRepository(private val context: Context) {

    private val historyKey = stringPreferencesKey("recent_entries_json")
    private val maxEntries = 50

    val recentFilesFlow: Flow<List<RecentFileEntry>> = context.recentDataStore.data.map { prefs ->
        decodeEntries(prefs[historyKey].orEmpty())
    }

    suspend fun addEntries(newEntries: List<RecentFileEntry>) {
        if (newEntries.isEmpty()) return
        context.recentDataStore.edit { prefs ->
            val current = decodeEntries(prefs[historyKey].orEmpty()).toMutableList()
            for (entry in newEntries.reversed()) {
                current.removeAll { it.localPath == entry.localPath }
                current.add(0, entry)
            }
            val trimmed = current.take(maxEntries)
            prefs[historyKey] = encodeEntries(trimmed)
        }
    }

    suspend fun removeEntry(id: String) {
        context.recentDataStore.edit { prefs ->
            val updated = decodeEntries(prefs[historyKey].orEmpty()).filterNot { it.id == id }
            prefs[historyKey] = encodeEntries(updated)
        }
    }

    suspend fun clearAll() {
        context.recentDataStore.edit { prefs ->
            prefs[historyKey] = "[]"
        }
    }

    private fun encodeEntries(entries: List<RecentFileEntry>): String {
        val array = JSONArray()
        for (e in entries) {
            val obj = JSONObject().apply {
                put("id", e.id)
                put("fileName", e.fileName)
                put("localPath", e.localPath)
                put("contentUri", e.contentUri)
                put("mimeType", e.mimeType)
                put("toolLabel", e.toolLabel)
                put("sizeBytes", e.sizeBytes)
                put("pageCount", e.pageCount)
                put("timestampMillis", e.timestampMillis)
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun decodeEntries(raw: String): List<RecentFileEntry> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            val result = ArrayList<RecentFileEntry>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                result.add(
                    RecentFileEntry(
                        id = obj.optString("id"),
                        fileName = obj.optString("fileName"),
                        localPath = obj.optString("localPath"),
                        contentUri = obj.optString("contentUri"),
                        mimeType = obj.optString("mimeType", "application/pdf"),
                        toolLabel = obj.optString("toolLabel", "Processed"),
                        sizeBytes = obj.optLong("sizeBytes", 0L),
                        pageCount = obj.optInt("pageCount", 0),
                        timestampMillis = obj.optLong("timestampMillis", 0L)
                    )
                )
            }
            result
        }.getOrDefault(emptyList())
    }
}
