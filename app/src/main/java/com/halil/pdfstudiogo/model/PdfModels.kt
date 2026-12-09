package com.halil.pdfstudiogo.model

import android.net.Uri
import androidx.annotation.StringRes
import com.halil.pdfstudiogo.R
import java.util.UUID

enum class ToolType(
    val routeId: String,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    val acceptedMimeTypes: Array<String>,
    val allowsMultiple: Boolean
) {
    MERGE_PDF(
        routeId = "merge_pdf",
        titleRes = R.string.tool_merge_title,
        subtitleRes = R.string.tool_merge_subtitle,
        acceptedMimeTypes = arrayOf("application/pdf"),
        allowsMultiple = true
    ),
    SPLIT_PDF(
        routeId = "split_pdf",
        titleRes = R.string.tool_split_title,
        subtitleRes = R.string.tool_split_subtitle,
        acceptedMimeTypes = arrayOf("application/pdf"),
        allowsMultiple = false
    ),
    COMPRESS_PDF(
        routeId = "compress_pdf",
        titleRes = R.string.tool_compress_title,
        subtitleRes = R.string.tool_compress_subtitle,
        acceptedMimeTypes = arrayOf("application/pdf"),
        allowsMultiple = false
    ),
    PDF_TO_PPTX(
        routeId = "pdf_to_pptx",
        titleRes = R.string.tool_pdf_to_pptx_title,
        subtitleRes = R.string.tool_pdf_to_pptx_subtitle,
        acceptedMimeTypes = arrayOf("application/pdf"),
        allowsMultiple = false
    ),
    PPTX_TO_PDF(
        routeId = "pptx_to_pdf",
        titleRes = R.string.tool_pptx_to_pdf_title,
        subtitleRes = R.string.tool_pptx_to_pdf_subtitle,
        acceptedMimeTypes = arrayOf(
            "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        ),
        allowsMultiple = false
    ),
    IMAGES_TO_PDF(
        routeId = "images_to_pdf",
        titleRes = R.string.tool_images_to_pdf_title,
        subtitleRes = R.string.tool_images_to_pdf_subtitle,
        acceptedMimeTypes = arrayOf("image/jpeg", "image/png", "image/webp"),
        allowsMultiple = true
    ),
    EDIT_PAGES(
        routeId = "edit_pages",
        titleRes = R.string.tool_edit_delete_title,
        subtitleRes = R.string.tool_edit_delete_subtitle,
        acceptedMimeTypes = arrayOf("application/pdf"),
        allowsMultiple = false
    ),
    DELETE_PAGES(
        routeId = "delete_pages",
        titleRes = R.string.tool_delete_pages_title,
        subtitleRes = R.string.tool_delete_pages_subtitle,
        acceptedMimeTypes = arrayOf("application/pdf"),
        allowsMultiple = false
    ),
    PAGE_EDITOR(
        routeId = "page_editor",
        titleRes = R.string.tool_page_editor_title,
        subtitleRes = R.string.tool_page_editor_subtitle,
        acceptedMimeTypes = arrayOf("application/pdf"),
        allowsMultiple = false
    );

    companion object {
        fun fromRouteId(id: String?): ToolType =
            entries.firstOrNull { it.routeId == id } ?: MERGE_PDF
    }
}

data class QueuedFile(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val displayName: String,
    val localPath: String,
    val sizeBytes: Long,
    val pageCount: Int? = null,
    val mimeType: String
)

data class EditablePage(
    val id: String = UUID.randomUUID().toString(),
    val sourcePageIndex: Int = -1,
    val rotationDegrees: Int = 0,
    val isBlank: Boolean = false,
    val insertedImagePath: String? = null
)

enum class CompressionPreset(
    @StringRes val labelRes: Int,
    @StringRes val subtitleRes: Int,
    val dpi: Int,
    val jpegQuality: Int
) {
    HIGH_300(R.string.opt_compress_high, R.string.opt_compress_high_sub, 300, 88),
    BALANCED_150(R.string.opt_compress_balanced, R.string.opt_compress_balanced_sub, 150, 74),
    MAX_96(R.string.opt_compress_max, R.string.opt_compress_max_sub, 96, 56)
}

enum class SplitMode(@StringRes val labelRes: Int) {
    PAGE_RANGE(R.string.opt_split_range),
    EVERY_PAGE(R.string.opt_split_every),
    CHUNK_SIZE(R.string.opt_split_chunks)
}

enum class ImagePageSize(@StringRes val labelRes: Int, val widthPt: Int, val heightPt: Int) {
    A4(R.string.opt_page_size_a4, 595, 842),
    LETTER(R.string.opt_page_size_letter, 612, 792),
    FIT_IMAGE(R.string.opt_page_size_fit, 0, 0)
}

enum class ImageMargin(@StringRes val labelRes: Int, val marginPt: Int) {
    NONE(R.string.opt_margin_none, 0),
    SMALL(R.string.opt_margin_small, 24),
    MEDIUM(R.string.opt_margin_medium, 48)
}

enum class ThemeMode(@StringRes val labelRes: Int) {
    DARK(R.string.theme_dark),
    LIGHT(R.string.theme_light),
    SYSTEM(R.string.theme_system)
}

/** UI language. SYSTEM follows the device language (Turkish devices get Turkish, everything else English). */
enum class AppLanguage(@StringRes val labelRes: Int) {
    SYSTEM(R.string.lang_system),
    TURKISH(R.string.lang_turkish),
    ENGLISH(R.string.lang_english)
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val defaultExportDpi: Int = 200,
    val preserveAspectRatio: Boolean = true,
    val autoSaveToDownloads: Boolean = true
)

data class CustomFontEntry(
    val id: String = UUID.randomUUID().toString(),
    val displayName: String,
    val filePath: String,
    val fileName: String
)

data class RecentFileEntry(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val localPath: String,
    val contentUri: String,
    val mimeType: String,
    val toolLabel: String,
    val sizeBytes: Long,
    val pageCount: Int,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class ExportedFile(
    val fileName: String,
    val localPath: String,
    val contentUri: String,
    val mimeType: String,
    val sizeBytes: Long,
    val pageCount: Int,
    val savedToDownloads: Boolean
)

data class ProcessingResult(
    val outputs: List<ExportedFile>,
    val originalBytes: Long,
    val resultBytes: Long,
    val toolLabel: String
)

fun formatFileSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format("%.2f MB", mb)
}
