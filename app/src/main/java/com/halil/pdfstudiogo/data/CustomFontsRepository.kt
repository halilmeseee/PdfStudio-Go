package com.halil.pdfstudiogo.data

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.halil.pdfstudiogo.model.CustomFontEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

private val Context.customFontsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pdfstudio_custom_fonts"
)

class CustomFontsRepository(private val context: Context) {

    private val fontsKey = stringPreferencesKey("custom_fonts_json")

    private val fontsDir: File
        get() = File(context.filesDir, "custom_fonts").apply { mkdirs() }

    val customFontsFlow: Flow<List<CustomFontEntry>> = context.customFontsDataStore.data.map { prefs ->
        decodeEntries(prefs[fontsKey].orEmpty()).filter { entry ->
            File(entry.filePath).let { it.exists() && it.isFile && it.length() > 0L }
        }
    }

    suspend fun importFont(uri: Uri): Result<CustomFontEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val rawName = resolveDisplayFileName(uri) ?: "CustomFont.ttf"
            val lowerName = rawName.lowercase(Locale.ROOT)
            val mime = resolver.getType(uri)?.lowercase(Locale.ROOT).orEmpty()

            val hasValidExt = lowerName.endsWith(".ttf") || lowerName.endsWith(".otf")
            val hasValidMime = mime in setOf(
                "font/ttf",
                "font/otf",
                "font/sfnt",
                "application/x-font-ttf",
                "application/x-font-truetype",
                "application/x-font-opentype",
                "application/font-sfnt"
            )

            if (!hasValidExt && !hasValidMime) {
                throw IllegalArgumentException("INVALID_FONT_EXTENSION")
            }

            val ext = when {
                lowerName.endsWith(".otf") || mime.contains("otf") || mime.contains("opentype") -> "otf"
                else -> "ttf"
            }

            val baseName = rawName
                .substringAfterLast('/')
                .substringBeforeLast('.', rawName)
                .trim()
                .ifEmpty { "Custom Font" }

            val cleanDisplayName = baseName
                .replace('_', ' ')
                .replace('-', ' ')
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifEmpty { "Custom Font" }

            val safeSlug = baseName
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .take(48)
                .ifEmpty { "font" }

            val uniqueId = UUID.randomUUID().toString()
            val storedFileName = "${safeSlug}_${uniqueId.take(8)}.$ext"
            val destFile = File(fontsDir, storedFileName)

            try {
                resolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output)
                        output.flush()
                    }
                } ?: throw IllegalStateException("UNREADABLE_FONT_URI")

                if (!destFile.exists() || destFile.length() < 12L || !hasValidSfntHeader(destFile)) {
                    throw IllegalArgumentException("INVALID_FONT_FILE")
                }

                // Verify Android can actually parse and build a Typeface from this file
                val loaded = Typeface.createFromFile(destFile)
                if (loaded == null) {
                    throw IllegalArgumentException("INVALID_FONT_FILE")
                }
            } catch (t: Throwable) {
                destFile.delete()
                throw t
            }

            val entry = CustomFontEntry(
                id = uniqueId,
                displayName = cleanDisplayName,
                filePath = destFile.absolutePath,
                fileName = if (hasValidExt) rawName.substringAfterLast('/') else "$baseName.$ext"
            )

            context.customFontsDataStore.edit { prefs ->
                val current = decodeEntries(prefs[fontsKey].orEmpty())
                    .filter { File(it.filePath).exists() }
                    .toMutableList()
                current.add(entry)
                prefs[fontsKey] = encodeEntries(current)
            }

            entry
        }
    }

    suspend fun deleteFont(entry: CustomFontEntry) = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(entry.filePath)
            if (file.exists()) {
                file.delete()
            }
        }
        context.customFontsDataStore.edit { prefs ->
            val updated = decodeEntries(prefs[fontsKey].orEmpty()).filterNot { it.id == entry.id }
            prefs[fontsKey] = encodeEntries(updated)
        }
    }

    private fun resolveDisplayFileName(uri: Uri): String? {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
    }

    private fun hasValidSfntHeader(file: File): Boolean {
        val header = ByteArray(4)
        val read = file.inputStream().use { it.read(header) }
        if (read < 4) return false
        val b0 = header[0].toInt() and 0xFF
        val b1 = header[1].toInt() and 0xFF
        val b2 = header[2].toInt() and 0xFF
        val b3 = header[3].toInt() and 0xFF
        val isTrueType = (b0 == 0x00 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00)
        val tag = String(header, Charsets.US_ASCII)
        return isTrueType || tag == "OTTO" || tag == "true" || tag == "typ1" || tag == "ttcf"
    }

    private fun encodeEntries(entries: List<CustomFontEntry>): String {
        val array = JSONArray()
        for (e in entries) {
            val obj = JSONObject().apply {
                put("id", e.id)
                put("displayName", e.displayName)
                put("filePath", e.filePath)
                put("fileName", e.fileName)
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun decodeEntries(raw: String): List<CustomFontEntry> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            val list = ArrayList<CustomFontEntry>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val path = obj.optString("filePath")
                val name = obj.optString("displayName")
                if (path.isBlank() || name.isBlank()) continue
                list.add(
                    CustomFontEntry(
                        id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                        displayName = name,
                        filePath = path,
                        fileName = obj.optString("fileName").ifBlank { File(path).name }
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }
}
