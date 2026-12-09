package com.halil.pdfstudiogo.ui.screens

import android.content.ClipDescription
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.halil.pdfstudiogo.R
import com.halil.pdfstudiogo.model.CompressionPreset
import com.halil.pdfstudiogo.model.ImageMargin
import com.halil.pdfstudiogo.model.ImagePageSize
import com.halil.pdfstudiogo.model.QueuedFile
import com.halil.pdfstudiogo.model.RecentFileEntry
import com.halil.pdfstudiogo.model.SplitMode
import com.halil.pdfstudiogo.model.ToolType
import com.halil.pdfstudiogo.model.formatFileSize
import com.halil.pdfstudiogo.ui.components.MatteIconBadge
import com.halil.pdfstudiogo.ui.theme.PdfStudioColors
import com.halil.pdfstudiogo.ui.theme.PdfStudioThemeTokens
import java.io.File

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FileQueueScreen(
    tool: ToolType,
    queuedFiles: List<QueuedFile>,
    recentFiles: List<RecentFileEntry>,
    defaultDpi: Int,
    onBack: () -> Unit,
    onSwitchTool: (ToolType) -> Unit,
    onPickFromDevice: () -> Unit,
    onDroppedUris: (List<Uri>) -> Unit,
    onPickRecent: (RecentFileEntry) -> Unit,
    onMoveFile: (Int, Int) -> Unit,
    onRemoveFile: (String) -> Unit,
    onRunMerge: () -> Unit,
    onRunSplit: (SplitMode, String, Int) -> Unit,
    onRunCompress: (CompressionPreset) -> Unit,
    onRunPdfToPptx: (Int) -> Unit,
    onRunPptxToPdf: () -> Unit,
    onRunImagesToPdf: (ImagePageSize, ImageMargin) -> Unit,
    onOpenPageEditor: (QueuedFile) -> Unit,
    onOpenSinglePageEditor: (QueuedFile, Int) -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    var showRecentSheet by remember { mutableStateOf(false) }
    var isDragHovered by remember { mutableStateOf(false) }

    var splitMode by remember { mutableStateOf(SplitMode.PAGE_RANGE) }
    var pageRangeText by remember { mutableStateOf("1-2") }
    var chunkSize by remember { mutableIntStateOf(2) }
    var compressionPreset by remember { mutableStateOf(CompressionPreset.BALANCED_150) }
    var exportDpi by remember(defaultDpi) { mutableIntStateOf(defaultDpi) }
    var imagePageSize by remember { mutableStateOf(ImagePageSize.A4) }
    var imageMargin by remember { mutableStateOf(ImageMargin.SMALL) }

    val firstQueued = queuedFiles.firstOrNull()
    val totalPages = (firstQueued?.pageCount ?: 1).coerceAtLeast(1)
    var selectedEditPage by remember(firstQueued?.id, totalPages) { mutableIntStateOf(1) }

    val isPptxConversion = tool == ToolType.PDF_TO_PPTX || tool == ToolType.PPTX_TO_PDF

    val compatibleRecents = remember(recentFiles, tool) {
        recentFiles.filter { entry ->
            File(entry.localPath).exists() && when (tool) {
                ToolType.PPTX_TO_PDF -> entry.mimeType.contains("presentation", true) ||
                    entry.fileName.endsWith(".pptx", true)
                ToolType.IMAGES_TO_PDF -> entry.mimeType.startsWith("image/", true)
                else -> entry.mimeType.contains("pdf", true) ||
                    entry.fileName.endsWith(".pdf", true)
            }
        }
    }

    val dragTarget = remember(tool) {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) {
                isDragHovered = true
            }

            override fun onExited(event: DragAndDropEvent) {
                isDragHovered = false
            }

            override fun onEnded(event: DragAndDropEvent) {
                isDragHovered = false
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                isDragHovered = false
                val clipData = event.toAndroidDragEvent().clipData ?: return false
                val uris = mutableListOf<Uri>()
                for (i in 0 until clipData.itemCount) {
                    clipData.getItemAt(i).uri?.let { uris.add(it) }
                }
                if (uris.isNotEmpty()) {
                    onDroppedUris(uris)
                    return true
                }
                return false
            }
        }
    }

    val canExecute = when (tool) {
        ToolType.MERGE_PDF -> queuedFiles.size >= 2
        else -> queuedFiles.isNotEmpty()
    }

    val primaryButtonText = when (tool) {
        ToolType.MERGE_PDF -> if (queuedFiles.size >= 2) {
            stringResource(R.string.queue_btn_merge_count, queuedFiles.size)
        } else {
            stringResource(R.string.queue_btn_merge_min)
        }
        ToolType.SPLIT_PDF -> stringResource(R.string.queue_btn_split)
        ToolType.COMPRESS_PDF -> stringResource(R.string.queue_btn_compress_dpi, compressionPreset.dpi)
        ToolType.PDF_TO_PPTX -> stringResource(R.string.queue_btn_pdf_to_pptx, exportDpi)
        ToolType.PPTX_TO_PDF -> stringResource(R.string.queue_btn_pptx_to_pdf)
        ToolType.IMAGES_TO_PDF -> if (queuedFiles.size == 1) {
            stringResource(R.string.queue_btn_images_single)
        } else {
            stringResource(R.string.queue_btn_images_plural, queuedFiles.size)
        }
        ToolType.EDIT_PAGES -> stringResource(R.string.queue_btn_open_edit_pages)
        ToolType.DELETE_PAGES -> stringResource(R.string.queue_btn_delete_pages)
        ToolType.PAGE_EDITOR -> stringResource(R.string.queue_btn_open_page_editor, selectedEditPage)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = ext.textPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(tool.titleRes),
                        style = MaterialTheme.typography.titleLarge,
                        color = ext.textPrimary
                    )
                    Text(
                        text = stringResource(tool.subtitleRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (isPptxConversion) {
                    item {
                        OptionCard(title = stringResource(R.string.queue_conversion_direction)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OptionPill(
                                    label = stringResource(R.string.queue_dir_pdf_to_pptx),
                                    selected = tool == ToolType.PDF_TO_PPTX,
                                    onClick = {
                                        if (tool != ToolType.PDF_TO_PPTX) {
                                            onSwitchTool(ToolType.PDF_TO_PPTX)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                OptionPill(
                                    label = stringResource(R.string.queue_dir_pptx_to_pdf),
                                    selected = tool == ToolType.PPTX_TO_PDF,
                                    onClick = {
                                        if (tool != ToolType.PPTX_TO_PDF) {
                                            onSwitchTool(ToolType.PPTX_TO_PDF)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                item {
                    val borderColor by animateColorAsState(
                        targetValue = if (isDragHovered) PdfStudioColors.AccentCrimson else ext.subtleBorder,
                        label = "dropzoneBorder"
                    )
                    val fillColor by animateColorAsState(
                        targetValue = if (isDragHovered) {
                            PdfStudioColors.AccentCrimson.copy(alpha = 0.08f)
                        } else {
                            ext.cardSurface
                        },
                        label = "dropzoneFill"
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(fillColor)
                            .dragAndDropTarget(
                                shouldStartDragAndDrop = { event ->
                                    event.mimeTypes().any { mime ->
                                        mime == ClipDescription.MIMETYPE_TEXT_URILIST ||
                                            mime.startsWith("application/pdf") ||
                                            mime.startsWith("image/") ||
                                            mime.contains("presentation") ||
                                            mime == "*/*"
                                    }
                                },
                                target = dragTarget
                            )
                            .clickable(onClick = onPickFromDevice)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawRoundRect(
                                color = borderColor,
                                style = Stroke(
                                    width = if (isDragHovered) 5f else 3.5f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f)
                                ),
                                cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx())
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                MatteIconBadge(
                                    icon = Icons.Rounded.UploadFile,
                                    accentColor = PdfStudioColors.AccentCrimson,
                                    containerSize = 50.dp,
                                    iconSize = 26.dp,
                                    cornerRadius = 15.dp
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = stringResource(
                                        if (isDragHovered) R.string.queue_drop_release
                                        else R.string.queue_drop_prompt
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = when (tool) {
                                        ToolType.PPTX_TO_PDF -> stringResource(R.string.queue_hint_pptx)
                                        ToolType.IMAGES_TO_PDF -> stringResource(R.string.queue_hint_images)
                                        else -> stringResource(R.string.queue_hint_pdf)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }

                            Button(
                                onClick = onPickFromDevice,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PdfStudioColors.AccentCrimson,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 26.dp, vertical = 11.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.queue_select_files),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickPickChip(
                            icon = Icons.Rounded.FolderOpen,
                            label = stringResource(R.string.queue_device_storage),
                            onClick = onPickFromDevice,
                            modifier = Modifier.weight(1f)
                        )
                        QuickPickChip(
                            icon = Icons.Rounded.History,
                            label = stringResource(R.string.queue_recent_files),
                            badge = if (compatibleRecents.isNotEmpty()) "${compatibleRecents.size}" else null,
                            onClick = { showRecentSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (queuedFiles.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.queue_header_format, queuedFiles.size),
                                style = MaterialTheme.typography.titleMedium,
                                color = ext.textPrimary
                            )
                            if (tool.allowsMultiple && queuedFiles.size > 1) {
                                Text(
                                    text = stringResource(R.string.queue_reorder_hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.textSecondary
                                )
                            }
                        }
                    }

                    itemsIndexed(queuedFiles, key = { _, f -> f.id }) { index, file ->
                        QueuedFileRow(
                            file = file,
                            index = index,
                            total = queuedFiles.size,
                            canReorder = tool.allowsMultiple && queuedFiles.size > 1,
                            onMoveUp = { onMoveFile(index, index - 1) },
                            onMoveDown = { onMoveFile(index, index + 1) },
                            onRemove = { onRemoveFile(file.id) }
                        )
                    }

                    item {
                        ToolOptionsSection(
                            tool = tool,
                            totalPages = totalPages,
                            splitMode = splitMode,
                            onSplitModeChange = { splitMode = it },
                            pageRangeText = pageRangeText,
                            onPageRangeChange = { pageRangeText = it },
                            chunkSize = chunkSize,
                            onChunkSizeChange = { chunkSize = it },
                            compressionPreset = compressionPreset,
                            onCompressionChange = { compressionPreset = it },
                            exportDpi = exportDpi,
                            onDpiChange = { exportDpi = it },
                            imagePageSize = imagePageSize,
                            onImagePageSizeChange = { imagePageSize = it },
                            imageMargin = imageMargin,
                            onImageMarginChange = { imageMargin = it },
                            selectedEditPage = selectedEditPage,
                            onSelectedEditPageChange = { selectedEditPage = it }
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Button(
                onClick = {
                    when (tool) {
                        ToolType.MERGE_PDF -> onRunMerge()
                        ToolType.SPLIT_PDF -> onRunSplit(splitMode, pageRangeText, chunkSize)
                        ToolType.COMPRESS_PDF -> onRunCompress(compressionPreset)
                        ToolType.PDF_TO_PPTX -> onRunPdfToPptx(exportDpi)
                        ToolType.PPTX_TO_PDF -> onRunPptxToPdf()
                        ToolType.IMAGES_TO_PDF -> onRunImagesToPdf(imagePageSize, imageMargin)
                        ToolType.EDIT_PAGES, ToolType.DELETE_PAGES -> {
                            queuedFiles.firstOrNull()?.let(onOpenPageEditor)
                        }
                        ToolType.PAGE_EDITOR -> {
                            queuedFiles.firstOrNull()?.let { file ->
                                val zeroBased = (selectedEditPage - 1).coerceIn(0, (totalPages - 1).coerceAtLeast(0))
                                onOpenSinglePageEditor(file, zeroBased)
                            }
                        }
                    }
                },
                enabled = canExecute,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PdfStudioColors.AccentCrimson,
                    contentColor = Color.White,
                    disabledContainerColor = ext.elevatedSurface,
                    disabledContentColor = ext.textSecondary
                )
            ) {
                Text(
                    text = primaryButtonText,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }

    if (showRecentSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showRecentSheet = false },
            sheetState = sheetState,
            containerColor = ext.cardSurface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    text = stringResource(R.string.queue_pick_recent_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = ext.textPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (compatibleRecents.isEmpty()) {
                    Text(
                        text = stringResource(R.string.queue_no_compatible_recent),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textSecondary,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    compatibleRecents.take(10).forEach { entry ->
                        val isPptx = entry.fileName.endsWith(".pptx", true)
                        val countText = when {
                            isPptx && entry.pageCount == 1 -> stringResource(R.string.unit_slide_singular)
                            isPptx -> stringResource(R.string.unit_slide_plural, entry.pageCount)
                            entry.pageCount == 1 -> stringResource(R.string.unit_page_singular)
                            else -> stringResource(R.string.unit_page_plural, entry.pageCount)
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onPickRecent(entry)
                                    showRecentSheet = false
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = ext.elevatedSurface
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isPptx) {
                                        Icons.Rounded.Slideshow
                                    } else {
                                        Icons.Rounded.PictureAsPdf
                                    },
                                    contentDescription = null,
                                    tint = PdfStudioColors.AccentCrimson,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.fileName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ext.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${formatFileSize(entry.sizeBytes)} • $countText",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun QuickPickChip(
    icon: ImageVector,
    label: String,
    badge: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PdfStudioThemeTokens.extended
    Surface(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.subtleBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ext.textPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = ext.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (badge != null) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(PdfStudioColors.AccentCrimson.copy(alpha = 0.2f))
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = PdfStudioColors.AccentCrimson
                    )
                }
            }
        }
    }
}

@Composable
private fun QueuedFileRow(
    file: QueuedFile,
    index: Int,
    total: Int,
    canReorder: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    val icon = when {
        file.mimeType.startsWith("image/", true) -> Icons.Rounded.Image
        file.mimeType.contains("presentation", true) || file.displayName.endsWith(".pptx", true) -> Icons.Rounded.Slideshow
        else -> Icons.Rounded.PictureAsPdf
    }
    val accent = when {
        file.mimeType.startsWith("image/", true) -> PdfStudioColors.AccentAmber
        file.mimeType.contains("presentation", true) || file.displayName.endsWith(".pptx", true) -> PdfStudioColors.AccentCoral
        else -> PdfStudioColors.AccentCrimson
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.subtleBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MatteIconBadge(
                icon = icon,
                accentColor = accent,
                containerSize = 40.dp,
                iconSize = 20.dp,
                cornerRadius = 11.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = ext.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoBadge(text = formatFileSize(file.sizeBytes))
                    if (file.pageCount != null) {
                        val pageLabel = if (file.pageCount == 1) {
                            stringResource(R.string.unit_page_singular)
                        } else {
                            stringResource(R.string.unit_page_plural, file.pageCount)
                        }
                        InfoBadge(text = pageLabel)
                    }
                }
            }
            if (canReorder) {
                IconButton(
                    onClick = onMoveUp,
                    enabled = index > 0,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = stringResource(R.string.action_move_up),
                        tint = if (index > 0) ext.textPrimary else ext.subtleBorder,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onMoveDown,
                    enabled = index < total - 1,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowDownward,
                        contentDescription = stringResource(R.string.action_move_down),
                        tint = if (index < total - 1) ext.textPrimary else ext.subtleBorder,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.action_remove),
                    tint = ext.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun InfoBadge(text: String) {
    val ext = PdfStudioThemeTokens.extended
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(ext.elevatedSurface)
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = ext.textSecondary
        )
    }
}

@Composable
private fun ToolOptionsSection(
    tool: ToolType,
    totalPages: Int,
    splitMode: SplitMode,
    onSplitModeChange: (SplitMode) -> Unit,
    pageRangeText: String,
    onPageRangeChange: (String) -> Unit,
    chunkSize: Int,
    onChunkSizeChange: (Int) -> Unit,
    compressionPreset: CompressionPreset,
    onCompressionChange: (CompressionPreset) -> Unit,
    exportDpi: Int,
    onDpiChange: (Int) -> Unit,
    imagePageSize: ImagePageSize,
    onImagePageSizeChange: (ImagePageSize) -> Unit,
    imageMargin: ImageMargin,
    onImageMarginChange: (ImageMargin) -> Unit,
    selectedEditPage: Int,
    onSelectedEditPageChange: (Int) -> Unit
) {
    val ext = PdfStudioThemeTokens.extended

    when (tool) {
        ToolType.SPLIT_PDF -> {
            OptionCard(title = stringResource(R.string.opt_split_title)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SplitMode.entries.forEach { mode ->
                        OptionPill(
                            label = stringResource(mode.labelRes),
                            selected = splitMode == mode,
                            onClick = { onSplitModeChange(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                when (splitMode) {
                    SplitMode.PAGE_RANGE -> {
                        OutlinedTextField(
                            value = pageRangeText,
                            onValueChange = onPageRangeChange,
                            label = { Text(stringResource(R.string.opt_split_range_label)) },
                            supportingText = { Text(stringResource(R.string.opt_split_doc_pages, totalPages)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PdfStudioColors.AccentCrimson,
                                unfocusedBorderColor = ext.subtleBorder
                            )
                        )
                    }
                    SplitMode.EVERY_PAGE -> {
                        Text(
                            text = stringResource(R.string.opt_split_every_desc, totalPages),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                    SplitMode.CHUNK_SIZE -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.opt_split_pages_per_file),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textPrimary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OptionPill(
                                    label = "−",
                                    selected = false,
                                    onClick = { if (chunkSize > 1) onChunkSizeChange(chunkSize - 1) },
                                    modifier = Modifier.width(42.dp)
                                )
                                Text(
                                    text = "$chunkSize",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.textPrimary
                                )
                                OptionPill(
                                    label = "+",
                                    selected = false,
                                    onClick = { if (chunkSize < totalPages) onChunkSizeChange(chunkSize + 1) },
                                    modifier = Modifier.width(42.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        ToolType.COMPRESS_PDF -> {
            OptionCard(title = stringResource(R.string.opt_compress_title)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompressionPreset.entries.forEach { preset ->
                        val selected = compressionPreset == preset
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onCompressionChange(preset) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) {
                                PdfStudioColors.AccentCrimson.copy(alpha = if (ext.isDark) 0.18f else 0.10f)
                            } else {
                                ext.elevatedSurface
                            },
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) PdfStudioColors.AccentCrimson else Color.Transparent
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = stringResource(preset.labelRes),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) PdfStudioColors.AccentCrimson else ext.textPrimary
                                    )
                                    Text(
                                        text = stringResource(preset.subtitleRes),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.textSecondary
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.opt_dpi_format, preset.dpi),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) PdfStudioColors.AccentCrimson else ext.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        ToolType.PDF_TO_PPTX -> {
            OptionCard(title = stringResource(R.string.opt_slide_quality)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(150, 200, 300).forEach { dpi ->
                        OptionPill(
                            label = stringResource(R.string.opt_dpi_format, dpi),
                            selected = exportDpi == dpi,
                            onClick = { onDpiChange(dpi) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        ToolType.IMAGES_TO_PDF -> {
            OptionCard(title = stringResource(R.string.opt_page_layout)) {
                Text(
                    text = stringResource(R.string.opt_page_size),
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.textSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ImagePageSize.entries.forEach { size ->
                        OptionPill(
                            label = stringResource(size.labelRes),
                            selected = imagePageSize == size,
                            onClick = { onImagePageSizeChange(size) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.opt_margins),
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.textSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ImageMargin.entries.forEach { margin ->
                        OptionPill(
                            label = stringResource(margin.labelRes),
                            selected = imageMargin == margin,
                            onClick = { onImageMarginChange(margin) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        ToolType.PAGE_EDITOR -> {
            OptionCard(title = stringResource(R.string.opt_choose_page_title)) {
                Text(
                    text = stringResource(R.string.opt_choose_page_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.page_editor_page_counter, selectedEditPage, totalPages),
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.textPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OptionPill(
                            label = "−",
                            selected = false,
                            onClick = { if (selectedEditPage > 1) onSelectedEditPageChange(selectedEditPage - 1) },
                            modifier = Modifier.width(42.dp)
                        )
                        OptionPill(
                            label = "+",
                            selected = false,
                            onClick = { if (selectedEditPage < totalPages) onSelectedEditPageChange(selectedEditPage + 1) },
                            modifier = Modifier.width(42.dp)
                        )
                    }
                }
                if (totalPages > 1) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(totalPages) { idx ->
                            val pageNum = idx + 1
                            OptionPill(
                                label = stringResource(R.string.page_number_format, pageNum),
                                selected = selectedEditPage == pageNum,
                                onClick = { onSelectedEditPageChange(pageNum) },
                                modifier = Modifier.width(86.dp)
                            )
                        }
                    }
                }
            }
        }

        else -> Unit
    }
}

@Composable
private fun OptionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.subtleBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = ext.textPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun OptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PdfStudioThemeTokens.extended
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) PdfStudioColors.AccentCrimson else ext.elevatedSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) Color.White else ext.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
