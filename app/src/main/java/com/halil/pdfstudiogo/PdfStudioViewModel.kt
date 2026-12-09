package com.halil.pdfstudiogo

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.halil.pdfstudiogo.data.CustomFontsRepository
import com.halil.pdfstudiogo.data.RecentFilesRepository
import com.halil.pdfstudiogo.data.SettingsRepository
import com.halil.pdfstudiogo.engine.FileStorageManager
import com.halil.pdfstudiogo.engine.PageAnnotation
import com.halil.pdfstudiogo.engine.PageEditorEngine
import com.halil.pdfstudiogo.engine.PageRangeParser
import com.halil.pdfstudiogo.engine.PdfEngine
import com.halil.pdfstudiogo.engine.PptxEngine
import com.halil.pdfstudiogo.model.AppLanguage
import com.halil.pdfstudiogo.model.AppSettings
import com.halil.pdfstudiogo.model.CompressionPreset
import com.halil.pdfstudiogo.model.CustomFontEntry
import com.halil.pdfstudiogo.model.EditablePage
import com.halil.pdfstudiogo.model.ExportedFile
import com.halil.pdfstudiogo.model.ImageMargin
import com.halil.pdfstudiogo.model.ImagePageSize
import com.halil.pdfstudiogo.model.ProcessingResult
import com.halil.pdfstudiogo.model.QueuedFile
import com.halil.pdfstudiogo.model.RecentFileEntry
import com.halil.pdfstudiogo.model.SplitMode
import com.halil.pdfstudiogo.model.ThemeMode
import com.halil.pdfstudiogo.model.ToolType
import com.halil.pdfstudiogo.util.LocaleHelper
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class EditorState(
    val sourceFile: QueuedFile? = null,
    val pages: List<EditablePage> = emptyList(),
    val selectedIds: Set<String> = emptySet(),
    val deleteMarkedIds: Set<String> = emptySet()
)

data class PageEditorSession(
    val sourceFile: QueuedFile,
    val pages: List<EditablePage>,
    val pagePosition: Int
)

data class ProcessingUiState(
    val isRunning: Boolean = false,
    val progress: Float = 0f,
    val statusMessage: String = ""
)

sealed interface NavigationEvent {
    data class OpenQueue(val tool: ToolType) : NavigationEvent
    data object OpenEditPages : NavigationEvent
    data object OpenDeletePages : NavigationEvent
    data object OpenPageEditor : NavigationEvent
}

class PdfStudioViewModel(application: Application) : AndroidViewModel(application) {

    val pdfEngine = PdfEngine()
    val pageEditorEngine = PageEditorEngine()
    private val pptxEngine = PptxEngine()
    val storageManager = FileStorageManager(application, pdfEngine)
    private val settingsRepo = SettingsRepository(application)
    private val recentRepo = RecentFilesRepository(application)
    private val customFontsRepo = CustomFontsRepository(application)

    private fun str(@StringRes resId: Int, vararg args: Any): String {
        val ctx = LocaleHelper.localizedContext(getApplication(), settings.value.language)
        return if (args.isEmpty()) ctx.getString(resId) else ctx.getString(resId, *args)
    }

    val settings: StateFlow<AppSettings> = settingsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings()
    )

    val recentFiles: StateFlow<List<RecentFileEntry>> = recentRepo.recentFilesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val customFonts: StateFlow<List<CustomFontEntry>> = customFontsRepo.customFontsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val _activeTool = MutableStateFlow(ToolType.MERGE_PDF)
    val activeTool: StateFlow<ToolType> = _activeTool.asStateFlow()

    private val _queuedFiles = MutableStateFlow<List<QueuedFile>>(emptyList())
    val queuedFiles: StateFlow<List<QueuedFile>> = _queuedFiles.asStateFlow()

    private val _editorState = MutableStateFlow(EditorState())
    val editorState: StateFlow<EditorState> = _editorState.asStateFlow()

    private val _pageEditorSession = MutableStateFlow<PageEditorSession?>(null)
    val pageEditorSession: StateFlow<PageEditorSession?> = _pageEditorSession.asStateFlow()

    private val _processing = MutableStateFlow(ProcessingUiState())
    val processing: StateFlow<ProcessingUiState> = _processing.asStateFlow()

    private val _lastResult = MutableStateFlow<ProcessingResult?>(null)
    val lastResult: StateFlow<ProcessingResult?> = _lastResult.asStateFlow()

    private val _pendingSaveCopyFile = MutableStateFlow<ExportedFile?>(null)
    val pendingSaveCopyFile: StateFlow<ExportedFile?> = _pendingSaveCopyFile.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessage = _snackbarMessage.asSharedFlow()

    private val _navigationEvents = MutableSharedFlow<NavigationEvent>(extraBufferCapacity = 4)
    val navigationEvents = _navigationEvents.asSharedFlow()

    fun selectTool(tool: ToolType) {
        if (_activeTool.value != tool) {
            _activeTool.value = tool
            _queuedFiles.value = emptyList()
        }
    }

    fun addUrisToQueue(uris: List<Uri>, tool: ToolType = _activeTool.value) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val imported = mutableListOf<QueuedFile>()
            for (uri in uris) {
                storageManager.importUri(uri)?.let { imported.add(it) }
            }
            if (imported.isEmpty()) {
                _snackbarMessage.emit(str(R.string.msg_cannot_read_file))
                return@launch
            }
            _queuedFiles.update { current ->
                if (tool.allowsMultiple) current + imported else listOf(imported.first())
            }
        }
    }

    fun addRecentToQueue(entry: RecentFileEntry, tool: ToolType = _activeTool.value) {
        viewModelScope.launch {
            val file = File(entry.localPath)
            val imported = storageManager.importLocalFile(file, entry.mimeType)
            if (imported == null) {
                _snackbarMessage.emit(str(R.string.msg_file_unavailable))
                return@launch
            }
            _queuedFiles.update { current ->
                if (tool.allowsMultiple) current + imported else listOf(imported)
            }
        }
    }

    fun moveQueuedFile(fromIndex: Int, toIndex: Int) {
        _queuedFiles.update { list ->
            if (fromIndex !in list.indices || toIndex !in list.indices) return@update list
            val mutable = list.toMutableList()
            val item = mutable.removeAt(fromIndex)
            mutable.add(toIndex, item)
            mutable
        }
    }

    fun removeQueuedFile(id: String) {
        _queuedFiles.update { list -> list.filterNot { it.id == id } }
    }

    fun openFileInPageEditor(file: QueuedFile, openDeleteMode: Boolean) {
        viewModelScope.launch {
            val count = file.pageCount ?: runCatching {
                pdfEngine.getPageCount(File(file.localPath))
            }.getOrDefault(0)
            if (count <= 0) {
                _snackbarMessage.emit(str(R.string.msg_no_readable_pages))
                return@launch
            }
            val editablePages = (0 until count).map { idx ->
                EditablePage(sourcePageIndex = idx)
            }
            _editorState.value = EditorState(
                sourceFile = file.copy(pageCount = count),
                pages = editablePages,
                selectedIds = emptySet(),
                deleteMarkedIds = emptySet()
            )
            _navigationEvents.emit(
                if (openDeleteMode) NavigationEvent.OpenDeletePages
                else NavigationEvent.OpenEditPages
            )
        }
    }

    fun openPageContentEditorFromQueue(file: QueuedFile, zeroBasedPageIndex: Int) {
        viewModelScope.launch {
            val count = file.pageCount ?: runCatching {
                pdfEngine.getPageCount(File(file.localPath))
            }.getOrDefault(0)
            if (count <= 0) {
                _snackbarMessage.emit(str(R.string.msg_no_readable_pages))
                return@launch
            }
            val pages = (0 until count).map { idx -> EditablePage(sourcePageIndex = idx) }
            val safeIndex = zeroBasedPageIndex.coerceIn(0, count - 1)
            _pageEditorSession.value = PageEditorSession(
                sourceFile = file.copy(pageCount = count),
                pages = pages,
                pagePosition = safeIndex
            )
            _navigationEvents.emit(NavigationEvent.OpenPageEditor)
        }
    }

    fun openPageContentEditorFromList(pageId: String) {
        val state = _editorState.value
        val source = state.sourceFile ?: return
        val idx = state.pages.indexOfFirst { it.id == pageId }
        if (idx !in state.pages.indices) return
        _pageEditorSession.value = PageEditorSession(
            sourceFile = source,
            pages = state.pages,
            pagePosition = idx
        )
        viewModelScope.launch {
            _navigationEvents.emit(NavigationEvent.OpenPageEditor)
        }
    }

    fun applyPageEditorChanges(annotations: List<PageAnnotation>) {
        val session = _pageEditorSession.value ?: return
        val currentSettings = settings.value
        val source = session.sourceFile
        val baseName = source.displayName.substringBeforeLast(".")
        val taskTitle = str(R.string.page_editor_title)

        runProcessingTask(taskTitle) { onProgress ->
            val outFile = storageManager.createWorkingOutputFile("${baseName}_edited_p${session.pagePosition + 1}", "pdf")
            val pageCount = pageEditorEngine.applyAnnotationsAndWritePdf(
                sourcePdf = File(source.localPath),
                pages = session.pages,
                targetPagePosition = session.pagePosition,
                annotations = annotations,
                dpi = currentSettings.defaultExportDpi,
                preserveAspectRatio = currentSettings.preserveAspectRatio,
                outputFile = outFile,
                onProgress = onProgress
            )
            val exported = storageManager.finalizeExport(
                sourceFile = outFile,
                mimeType = "application/pdf",
                pageCount = pageCount,
                autoSaveToDownloads = currentSettings.autoSaveToDownloads
            )
            recordRecent(listOf(exported), str(R.string.msg_page_annotated_label))
            ProcessingResult(
                outputs = listOf(exported),
                originalBytes = source.sizeBytes,
                resultBytes = exported.sizeBytes,
                toolLabel = taskTitle
            )
        }
    }

    fun toggleEditSelection(pageId: String) {
        _editorState.update { state ->
            val next = state.selectedIds.toMutableSet()
            if (!next.add(pageId)) next.remove(pageId)
            state.copy(selectedIds = next)
        }
    }

    fun reorderEditorPages(fromIndex: Int, toIndex: Int) {
        _editorState.update { state ->
            if (fromIndex !in state.pages.indices || toIndex !in state.pages.indices) return@update state
            val mutable = state.pages.toMutableList()
            val moved = mutable.removeAt(fromIndex)
            mutable.add(toIndex, moved)
            state.copy(pages = mutable)
        }
    }

    fun rotateSelectedPages() {
        val state = _editorState.value
        val targets = if (state.selectedIds.isEmpty()) {
            state.pages.map { it.id }.toSet()
        } else {
            state.selectedIds
        }
        _editorState.update { current ->
            current.copy(
                pages = current.pages.map { page ->
                    if (targets.contains(page.id)) {
                        page.copy(rotationDegrees = (page.rotationDegrees + 90) % 360)
                    } else {
                        page
                    }
                }
            )
        }
    }

    fun rotatePageBy(pageId: String, deltaDegrees: Int) {
        _editorState.update { current ->
            current.copy(
                pages = current.pages.map { page ->
                    if (page.id == pageId) {
                        val nextRot = ((page.rotationDegrees + deltaDegrees) % 360 + 360) % 360
                        page.copy(rotationDegrees = nextRot)
                    } else {
                        page
                    }
                }
            )
        }
    }

    fun deleteSinglePage(pageId: String) {
        val state = _editorState.value
        val remaining = state.pages.filterNot { it.id == pageId }
        if (remaining.isEmpty()) {
            viewModelScope.launch {
                _snackbarMessage.emit(str(R.string.msg_keep_one_page))
            }
            return
        }
        _editorState.update { current ->
            current.copy(
                pages = remaining,
                selectedIds = current.selectedIds - pageId,
                deleteMarkedIds = current.deleteMarkedIds - pageId
            )
        }
    }

    fun insertBlankPageAfter(pageId: String) {
        _editorState.update { state ->
            val idx = state.pages.indexOfFirst { it.id == pageId }
            if (idx !in state.pages.indices) return@update state
            val mutable = state.pages.toMutableList()
            mutable.add(idx + 1, EditablePage(isBlank = true))
            state.copy(pages = mutable)
        }
    }

    fun extractSinglePage(pageId: String) {
        val state = _editorState.value
        val source = state.sourceFile ?: return
        val idx = state.pages.indexOfFirst { it.id == pageId }
        if (idx !in state.pages.indices) return
        val currentSettings = settings.value
        val baseName = source.displayName.substringBeforeLast(".")
        val taskTitle = str(R.string.msg_extract_page_label)

        runProcessingTask(taskTitle) { onProgress ->
            val outFile = storageManager.createWorkingOutputFile("${baseName}_page${idx + 1}", "pdf")
            val pageCount = pdfEngine.extractSinglePage(
                sourcePdf = File(source.localPath),
                pages = state.pages,
                pagePosition = idx,
                dpi = currentSettings.defaultExportDpi,
                preserveAspectRatio = currentSettings.preserveAspectRatio,
                outputFile = outFile,
                onProgress = onProgress
            )
            val exported = storageManager.finalizeExport(
                sourceFile = outFile,
                mimeType = "application/pdf",
                pageCount = pageCount,
                autoSaveToDownloads = currentSettings.autoSaveToDownloads
            )
            recordRecent(listOf(exported), str(R.string.msg_label_extracted))
            ProcessingResult(
                outputs = listOf(exported),
                originalBytes = source.sizeBytes,
                resultBytes = exported.sizeBytes,
                toolLabel = taskTitle
            )
        }
    }

    fun deleteSelectedEditorPages() {
        val state = _editorState.value
        if (state.selectedIds.isEmpty()) return
        val remaining = state.pages.filterNot { state.selectedIds.contains(it.id) }
        if (remaining.isEmpty()) {
            viewModelScope.launch {
                _snackbarMessage.emit(str(R.string.msg_keep_one_page))
            }
            return
        }
        _editorState.update {
            it.copy(
                pages = remaining,
                selectedIds = emptySet(),
                deleteMarkedIds = it.deleteMarkedIds - state.selectedIds
            )
        }
    }

    fun addBlankPageToEditor() {
        _editorState.update { state ->
            state.copy(pages = state.pages + EditablePage(isBlank = true))
        }
    }

    fun insertImagePageToEditor(uri: Uri) {
        viewModelScope.launch {
            val imported = storageManager.importUri(uri)
            if (imported == null) {
                _snackbarMessage.emit(str(R.string.msg_cannot_read_image))
                return@launch
            }
            _editorState.update { state ->
                state.copy(pages = state.pages + EditablePage(insertedImagePath = imported.localPath))
            }
        }
    }

    fun toggleDeleteMark(pageId: String) {
        _editorState.update { state ->
            val next = state.deleteMarkedIds.toMutableSet()
            if (!next.add(pageId)) next.remove(pageId)
            state.copy(deleteMarkedIds = next)
        }
    }

    fun markOddPages() {
        _editorState.update { state ->
            val oddIds = state.pages.mapIndexedNotNull { idx, page ->
                if ((idx + 1) % 2 == 1) page.id else null
            }.toSet()
            state.copy(deleteMarkedIds = oddIds)
        }
    }

    fun markEvenPages() {
        _editorState.update { state ->
            val evenIds = state.pages.mapIndexedNotNull { idx, page ->
                if ((idx + 1) % 2 == 0) page.id else null
            }.toSet()
            state.copy(deleteMarkedIds = evenIds)
        }
    }

    fun clearDeleteMarks() {
        _editorState.update { it.copy(deleteMarkedIds = emptySet()) }
    }

    fun saveEditedPages() {
        val state = _editorState.value
        val source = state.sourceFile ?: return
        if (state.pages.isEmpty()) return
        val currentSettings = settings.value
        val taskTitle = str(R.string.edit_pages_title)

        runProcessingTask(taskTitle) { onProgress ->
            val baseName = source.displayName.substringBeforeLast(".")
            val outFile = storageManager.createWorkingOutputFile("${baseName}_edited", "pdf")
            val pageCount = pdfEngine.rebuildPdfPages(
                sourcePdf = File(source.localPath),
                pages = state.pages,
                dpi = currentSettings.defaultExportDpi,
                preserveAspectRatio = currentSettings.preserveAspectRatio,
                outputFile = outFile,
                onProgress = onProgress
            )
            val exported = storageManager.finalizeExport(
                sourceFile = outFile,
                mimeType = "application/pdf",
                pageCount = pageCount,
                autoSaveToDownloads = currentSettings.autoSaveToDownloads
            )
            recordRecent(listOf(exported), str(R.string.msg_label_edited))
            ProcessingResult(
                outputs = listOf(exported),
                originalBytes = source.sizeBytes,
                resultBytes = exported.sizeBytes,
                toolLabel = taskTitle
            )
        }
    }

    fun saveAfterDeletingMarkedPages() {
        val state = _editorState.value
        val source = state.sourceFile ?: return
        val remaining = state.pages.filterNot { state.deleteMarkedIds.contains(it.id) }
        if (remaining.isEmpty()) {
            viewModelScope.launch {
                _snackbarMessage.emit(str(R.string.msg_keep_one_page))
            }
            return
        }
        val currentSettings = settings.value
        val taskTitle = str(R.string.tool_delete_pages_title)

        runProcessingTask(taskTitle) { onProgress ->
            val baseName = source.displayName.substringBeforeLast(".")
            val outFile = storageManager.createWorkingOutputFile("${baseName}_trimmed", "pdf")
            val pageCount = pdfEngine.rebuildPdfPages(
                sourcePdf = File(source.localPath),
                pages = remaining,
                dpi = currentSettings.defaultExportDpi,
                preserveAspectRatio = currentSettings.preserveAspectRatio,
                outputFile = outFile,
                onProgress = onProgress
            )
            val exported = storageManager.finalizeExport(
                sourceFile = outFile,
                mimeType = "application/pdf",
                pageCount = pageCount,
                autoSaveToDownloads = currentSettings.autoSaveToDownloads
            )
            _editorState.update { it.copy(pages = remaining, deleteMarkedIds = emptySet()) }
            recordRecent(listOf(exported), str(R.string.msg_label_deleted))
            ProcessingResult(
                outputs = listOf(exported),
                originalBytes = source.sizeBytes,
                resultBytes = exported.sizeBytes,
                toolLabel = taskTitle
            )
        }
    }

    fun runMergePdf() {
        val files = _queuedFiles.value
        if (files.size < 2) return
        val currentSettings = settings.value
        val originalTotal = files.sumOf { it.sizeBytes }
        val taskTitle = str(R.string.tool_merge_title)

        runProcessingTask(taskTitle) { onProgress ->
            val outFile = storageManager.createWorkingOutputFile("Merged_PdfStudio", "pdf")
            val pageCount = pdfEngine.mergePdfs(
                inputFiles = files.map { File(it.localPath) },
                dpi = currentSettings.defaultExportDpi,
                outputFile = outFile,
                onProgress = onProgress
            )
            val exported = storageManager.finalizeExport(
                sourceFile = outFile,
                mimeType = "application/pdf",
                pageCount = pageCount,
                autoSaveToDownloads = currentSettings.autoSaveToDownloads
            )
            recordRecent(listOf(exported), str(R.string.msg_label_merged))
            ProcessingResult(
                outputs = listOf(exported),
                originalBytes = originalTotal,
                resultBytes = exported.sizeBytes,
                toolLabel = taskTitle
            )
        }
    }

    fun runSplitPdf(mode: SplitMode, rangeText: String, chunkSize: Int) {
        val file = _queuedFiles.value.firstOrNull() ?: return
        val currentSettings = settings.value
        val localFile = File(file.localPath)
        val baseName = file.displayName.substringBeforeLast(".")
        val taskTitle = str(R.string.tool_split_title)

        runProcessingTask(taskTitle) { onProgress ->
            val totalPages = file.pageCount ?: pdfEngine.getPageCount(localFile)
            val exportedList = when (mode) {
                SplitMode.PAGE_RANGE -> {
                    val parsed = PageRangeParser.parse(rangeText, totalPages).getOrElse { err ->
                        throw err
                    }
                    val outFile = storageManager.createWorkingOutputFile("${baseName}_split", "pdf")
                    val pageCount = pdfEngine.splitPdfByRange(
                        inputFile = localFile,
                        zeroBasedPages = parsed,
                        dpi = currentSettings.defaultExportDpi,
                        outputFile = outFile,
                        onProgress = onProgress
                    )
                    listOf(
                        storageManager.finalizeExport(
                            sourceFile = outFile,
                            mimeType = "application/pdf",
                            pageCount = pageCount,
                            autoSaveToDownloads = currentSettings.autoSaveToDownloads
                        )
                    )
                }
                SplitMode.EVERY_PAGE, SplitMode.CHUNK_SIZE -> {
                    val perChunk = if (mode == SplitMode.EVERY_PAGE) 1 else chunkSize.coerceAtLeast(1)
                    val outDir = File(storageManager.createWorkingOutputFile(baseName, "pdf").parentFile, "")
                    val parts = pdfEngine.splitPdfIntoChunks(
                        inputFile = localFile,
                        pagesPerChunk = perChunk,
                        dpi = currentSettings.defaultExportDpi,
                        outputDir = outDir,
                        baseName = baseName,
                        onProgress = onProgress
                    )
                    parts.map { (partFile, count) ->
                        storageManager.finalizeExport(
                            sourceFile = partFile,
                            mimeType = "application/pdf",
                            pageCount = count,
                            autoSaveToDownloads = currentSettings.autoSaveToDownloads
                        )
                    }
                }
            }
            recordRecent(exportedList, str(R.string.msg_label_split))
            ProcessingResult(
                outputs = exportedList,
                originalBytes = file.sizeBytes,
                resultBytes = exportedList.sumOf { it.sizeBytes },
                toolLabel = taskTitle
            )
        }
    }

    fun runCompressPdf(preset: CompressionPreset) {
        val file = _queuedFiles.value.firstOrNull() ?: return
        val currentSettings = settings.value
        val baseName = file.displayName.substringBeforeLast(".")
        val taskTitle = str(R.string.tool_compress_title)

        runProcessingTask(taskTitle) { onProgress ->
            val outFile = storageManager.createWorkingOutputFile("${baseName}_compressed", "pdf")
            val pageCount = pdfEngine.compressPdf(
                inputFile = File(file.localPath),
                preset = preset,
                outputFile = outFile,
                onProgress = onProgress
            )
            val exported = storageManager.finalizeExport(
                sourceFile = outFile,
                mimeType = "application/pdf",
                pageCount = pageCount,
                autoSaveToDownloads = currentSettings.autoSaveToDownloads
            )
            recordRecent(listOf(exported), str(R.string.msg_label_compressed))
            ProcessingResult(
                outputs = listOf(exported),
                originalBytes = file.sizeBytes,
                resultBytes = exported.sizeBytes,
                toolLabel = taskTitle
            )
        }
    }

    fun runPdfToPptx(dpi: Int) {
        val file = _queuedFiles.value.firstOrNull() ?: return
        val currentSettings = settings.value
        val baseName = file.displayName.substringBeforeLast(".")
        val pptxMime = "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        val taskTitle = str(R.string.tool_pdf_to_pptx_title)

        runProcessingTask(taskTitle) { onProgress ->
            val outFile = storageManager.createWorkingOutputFile(baseName, "pptx")
            val slides = pptxEngine.pdfToPptx(
                pdfFile = File(file.localPath),
                dpi = dpi,
                preserveAspectRatio = currentSettings.preserveAspectRatio,
                outputFile = outFile,
                onProgress = onProgress
            )
            val exported = storageManager.finalizeExport(
                sourceFile = outFile,
                mimeType = pptxMime,
                pageCount = slides,
                autoSaveToDownloads = currentSettings.autoSaveToDownloads
            )
            recordRecent(listOf(exported), str(R.string.msg_label_pdf_to_pptx))
            ProcessingResult(
                outputs = listOf(exported),
                originalBytes = file.sizeBytes,
                resultBytes = exported.sizeBytes,
                toolLabel = taskTitle
            )
        }
    }

    fun runPptxToPdf() {
        val file = _queuedFiles.value.firstOrNull() ?: return
        val currentSettings = settings.value
        val baseName = file.displayName.substringBeforeLast(".")
        val taskTitle = str(R.string.tool_pptx_to_pdf_title)

        runProcessingTask(taskTitle) { onProgress ->
            val outFile = storageManager.createWorkingOutputFile(baseName, "pdf")
            val pages = pptxEngine.pptxToPdf(
                pptxFile = File(file.localPath),
                outputFile = outFile,
                onProgress = onProgress
            )
            val exported = storageManager.finalizeExport(
                sourceFile = outFile,
                mimeType = "application/pdf",
                pageCount = pages,
                autoSaveToDownloads = currentSettings.autoSaveToDownloads
            )
            recordRecent(listOf(exported), str(R.string.msg_label_pptx_to_pdf))
            ProcessingResult(
                outputs = listOf(exported),
                originalBytes = file.sizeBytes,
                resultBytes = exported.sizeBytes,
                toolLabel = taskTitle
            )
        }
    }

    fun runImagesToPdf(pageSize: ImagePageSize, margin: ImageMargin) {
        val files = _queuedFiles.value
        if (files.isEmpty()) return
        val currentSettings = settings.value
        val originalTotal = files.sumOf { it.sizeBytes }
        val taskTitle = str(R.string.tool_images_to_pdf_title)

        runProcessingTask(taskTitle) { onProgress ->
            val outFile = storageManager.createWorkingOutputFile("Images_PdfStudio", "pdf")
            val pages = pdfEngine.imagesToPdf(
                imageFiles = files.map { File(it.localPath) },
                pageSize = pageSize,
                margin = margin,
                preserveAspectRatio = currentSettings.preserveAspectRatio,
                dpi = currentSettings.defaultExportDpi,
                outputFile = outFile,
                onProgress = onProgress
            )
            val exported = storageManager.finalizeExport(
                sourceFile = outFile,
                mimeType = "application/pdf",
                pageCount = pages,
                autoSaveToDownloads = currentSettings.autoSaveToDownloads
            )
            recordRecent(listOf(exported), str(R.string.msg_label_images_to_pdf))
            ProcessingResult(
                outputs = listOf(exported),
                originalBytes = originalTotal,
                resultBytes = exported.sizeBytes,
                toolLabel = taskTitle
            )
        }
    }

    fun handleIncomingExternalUris(uris: List<Uri>, mimeTypeHint: String?) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val imported = uris.mapNotNull { storageManager.importUri(it) }
            if (imported.isEmpty()) {
                _snackbarMessage.emit(str(R.string.msg_cannot_open_shared))
                return@launch
            }
            val first = imported.first()
            val resolvedMime = mimeTypeHint ?: first.mimeType

            val targetTool = when {
                resolvedMime.contains("presentation", true) || first.displayName.endsWith(".pptx", true) ->
                    ToolType.PPTX_TO_PDF
                resolvedMime.startsWith("image/", true) ->
                    ToolType.IMAGES_TO_PDF
                imported.size > 1 ->
                    ToolType.MERGE_PDF
                else ->
                    ToolType.EDIT_PAGES
            }

            _activeTool.value = targetTool
            _queuedFiles.value = imported
            if (targetTool == ToolType.EDIT_PAGES) {
                openFileInPageEditor(first, openDeleteMode = false)
            } else {
                _navigationEvents.emit(NavigationEvent.OpenQueue(targetTool))
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { settingsRepo.setLanguage(language) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepo.setThemeMode(mode) }
    }

    fun setDefaultExportDpi(dpi: Int) {
        viewModelScope.launch { settingsRepo.setDefaultExportDpi(dpi) }
    }

    fun setPreserveAspectRatio(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setPreserveAspectRatio(enabled) }
    }

    fun setAutoSaveToDownloads(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAutoSaveToDownloads(enabled) }
    }

    fun importCustomFont(uri: Uri) {
        viewModelScope.launch {
            customFontsRepo.importFont(uri)
                .onSuccess { entry ->
                    _snackbarMessage.emit(str(R.string.msg_font_imported, entry.displayName))
                }
                .onFailure {
                    _snackbarMessage.emit(str(R.string.msg_font_import_failed))
                }
        }
    }

    fun deleteCustomFont(entry: CustomFontEntry) {
        viewModelScope.launch {
            customFontsRepo.deleteFont(entry)
            pageEditorEngine.evictCachedFont(entry.filePath)
            _snackbarMessage.emit(str(R.string.msg_font_deleted, entry.displayName))
        }
    }

    fun removeRecentEntry(id: String) {
        viewModelScope.launch { recentRepo.removeEntry(id) }
    }

    fun clearAllRecent() {
        viewModelScope.launch { recentRepo.clearAll() }
    }

    fun dismissResult() {
        _lastResult.value = null
    }

    fun requestSaveCopyAs(file: ExportedFile) {
        _pendingSaveCopyFile.value = file
    }

    fun completeSaveCopyAs(destinationUri: Uri?) {
        val file = _pendingSaveCopyFile.value
        _pendingSaveCopyFile.value = null
        if (file == null || destinationUri == null) return
        viewModelScope.launch {
            val ok = storageManager.copyToUserUri(File(file.localPath), destinationUri)
            _snackbarMessage.emit(
                str(if (ok) R.string.msg_copy_saved else R.string.msg_copy_failed)
            )
        }
    }

    fun openExported(file: ExportedFile) {
        val ok = storageManager.openFile(file.localPath, file.contentUri, file.mimeType)
        if (!ok) {
            viewModelScope.launch { _snackbarMessage.emit(str(R.string.msg_no_viewer)) }
        }
    }

    fun shareExported(file: ExportedFile) {
        storageManager.shareFile(file.localPath, file.contentUri, file.mimeType, file.fileName)
    }

    fun openRecent(entry: RecentFileEntry) {
        val ok = storageManager.openFile(entry.localPath, entry.contentUri, entry.mimeType)
        if (!ok) {
            viewModelScope.launch { _snackbarMessage.emit(str(R.string.msg_cannot_open_file)) }
        }
    }

    fun shareRecent(entry: RecentFileEntry) {
        storageManager.shareFile(entry.localPath, entry.contentUri, entry.mimeType, entry.fileName)
    }

    private suspend fun recordRecent(outputs: List<ExportedFile>, toolLabel: String) {
        val entries = outputs.map { out ->
            RecentFileEntry(
                fileName = out.fileName,
                localPath = out.localPath,
                contentUri = out.contentUri,
                mimeType = out.mimeType,
                toolLabel = toolLabel,
                sizeBytes = out.sizeBytes,
                pageCount = out.pageCount
            )
        }
        recentRepo.addEntries(entries)
    }

    private fun runProcessingTask(
        title: String,
        block: suspend (onProgress: (Float, String) -> Unit) -> ProcessingResult
    ) {
        if (_processing.value.isRunning) return
        viewModelScope.launch {
            _processing.value = ProcessingUiState(
                isRunning = true,
                progress = 0f,
                statusMessage = str(R.string.msg_starting_task, title)
            )
            runCatching {
                block { progress, message ->
                    _processing.value = ProcessingUiState(
                        isRunning = true,
                        progress = progress,
                        statusMessage = message
                    )
                }
            }.onSuccess { result ->
                _processing.value = ProcessingUiState()
                _lastResult.value = result
            }.onFailure { err ->
                _processing.value = ProcessingUiState()
                _snackbarMessage.emit(err.message ?: str(R.string.msg_task_failed, title))
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        pdfEngine.clearThumbnailCache()
    }
}
