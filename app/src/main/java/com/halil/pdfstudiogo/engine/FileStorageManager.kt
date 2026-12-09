package com.halil.pdfstudiogo.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.halil.pdfstudiogo.model.ExportedFile
import com.halil.pdfstudiogo.model.QueuedFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class FileStorageManager(
    private val context: Context,
    private val pdfEngine: PdfEngine
) {

    private val workspaceDir: File
        get() = File(context.cacheDir, "workspace").apply { mkdirs() }

    private val exportsDir: File
        get() = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir,
            "PdfStudioGo"
        ).apply { mkdirs() }

    suspend fun importUri(uri: Uri): QueuedFile? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var displayName = "document_${System.currentTimeMillis()}"
            var sizeBytes = 0L

            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0) {
                            cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                        }
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx)
                        }
                    }
                }

            val mimeType = resolver.getType(uri) ?: guessMimeFromName(displayName)
            val safeName = sanitizeFileName(displayName)
            val targetFile = File(workspaceDir, "${UUID.randomUUID().toString().take(8)}_$safeName")

            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@runCatching null

            val finalSize = if (sizeBytes > 0L) sizeBytes else targetFile.length()
            val pageCount = if (mimeType == "application/pdf" || safeName.endsWith(".pdf", true)) {
                runCatching { pdfEngine.getPageCount(targetFile) }.getOrNull()
            } else {
                null
            }

            QueuedFile(
                uri = uri,
                displayName = displayName,
                localPath = targetFile.absolutePath,
                sizeBytes = finalSize,
                pageCount = pageCount,
                mimeType = mimeType
            )
        }.getOrNull()
    }

    suspend fun importLocalFile(file: File, mimeType: String): QueuedFile? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        val pageCount = if (mimeType == "application/pdf" || file.name.endsWith(".pdf", true)) {
            runCatching { pdfEngine.getPageCount(file) }.getOrNull()
        } else {
            null
        }
        QueuedFile(
            uri = getShareUri(file),
            displayName = file.name,
            localPath = file.absolutePath,
            sizeBytes = file.length(),
            pageCount = pageCount,
            mimeType = mimeType
        )
    }

    fun exportsDirectory(): File = exportsDir

    fun createWorkingOutputFile(prefix: String, extension: String): File {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safePrefix = sanitizeFileName(prefix).take(32).ifBlank { "PdfStudio" }
        return File(exportsDir, "${safePrefix}_$stamp.$extension")
    }

    suspend fun finalizeExport(
        sourceFile: File,
        mimeType: String,
        pageCount: Int,
        autoSaveToDownloads: Boolean
    ): ExportedFile = withContext(Dispatchers.IO) {
        var savedToDownloads = false
        var finalUriString = getShareUri(sourceFile).toString()

        if (autoSaveToDownloads) {
            val savedUri = saveToDownloads(sourceFile, mimeType)
            if (savedUri != null) {
                savedToDownloads = true
                finalUriString = savedUri.toString()
            }
        }

        ExportedFile(
            fileName = sourceFile.name,
            localPath = sourceFile.absolutePath,
            contentUri = finalUriString,
            mimeType = mimeType,
            sizeBytes = sourceFile.length(),
            pageCount = pageCount,
            savedToDownloads = savedToDownloads
        )
    }

    suspend fun copyToUserUri(localFile: File, destinationUri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(destinationUri)?.use { output ->
                FileInputStream(localFile).use { input ->
                    input.copyTo(output)
                }
            } != null
        }.getOrDefault(false)
    }

    private fun saveToDownloads(sourceFile: File, mimeType: String): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, sourceFile.name)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/PdfStudioGo")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching null
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out)
                    }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            }.getOrNull()
        } else {
            runCatching {
                @Suppress("DEPRECATION")
                val dlDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "PdfStudioGo"
                ).apply { mkdirs() }
                val dest = File(dlDir, sourceFile.name)
                sourceFile.copyTo(dest, overwrite = true)
                getShareUri(sourceFile)
            }.getOrNull()
        }
    }

    fun getShareUri(file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun shareFile(localPath: String, fallbackUri: String, mimeType: String, title: String) {
        val file = File(localPath)
        val uri = if (file.exists()) getShareUri(file) else Uri.parse(fallbackUri)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Share $title").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun openFile(localPath: String, fallbackUri: String, mimeType: String): Boolean {
        val file = File(localPath)
        val uri = if (file.exists()) getShareUri(file) else Uri.parse(fallbackUri)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(Intent.createChooser(intent, "Open with").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        }.getOrDefault(false)
    }

    private fun guessMimeFromName(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "pdf" -> "application/pdf"
        "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "jpg", "jpeg" -> "image/jpeg"
        else -> "application/octet-stream"
    }

    private fun sanitizeFileName(name: String): String =
        name.replace(Regex("[^A-Za-z0-9._-]"), "_")
}
