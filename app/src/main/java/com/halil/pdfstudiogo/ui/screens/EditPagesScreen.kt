package com.halil.pdfstudiogo.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.halil.pdfstudiogo.R
import com.halil.pdfstudiogo.engine.PdfEngine
import com.halil.pdfstudiogo.model.EditablePage
import com.halil.pdfstudiogo.ui.components.MatteIconBadge
import com.halil.pdfstudiogo.ui.components.MovePageDialog
import com.halil.pdfstudiogo.ui.components.PageActionBottomSheet
import com.halil.pdfstudiogo.ui.components.PageMoreActionsButton
import com.halil.pdfstudiogo.ui.components.PdfPageThumbnail
import com.halil.pdfstudiogo.ui.theme.PdfStudioColors
import com.halil.pdfstudiogo.ui.theme.PdfStudioThemeTokens
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditPagesScreen(
    fileName: String,
    pdfFile: File,
    pages: List<EditablePage>,
    selectedPageIds: Set<String>,
    pdfEngine: PdfEngine,
    onBack: () -> Unit,
    onSwitchToDeleteMode: () -> Unit,
    onToggleSelect: (String) -> Unit,
    onReorderPages: (Int, Int) -> Unit,
    onRotateSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onAddBlankPage: () -> Unit,
    onPickImagePage: () -> Unit,
    onEditPageContent: (String) -> Unit,
    onDeleteSinglePage: (String) -> Unit,
    onRotatePageCw: (String) -> Unit,
    onRotatePageCcw: (String) -> Unit,
    onInsertBlankAfter: (String) -> Unit,
    onExtractPage: (String) -> Unit,
    onSave: () -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    val gridState = rememberLazyGridState()
    var showAddSheet by remember { mutableStateOf(false) }
    var actionMenuPageId by remember { mutableStateOf<String?>(null) }
    var moveDialogPageId by remember { mutableStateOf<String?>(null) }

    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    val pageCountText = if (pages.size == 1) {
        stringResource(R.string.unit_page_singular)
    } else {
        stringResource(R.string.unit_page_plural, pages.size)
    }
    val selectedSuffix = if (selectedPageIds.isNotEmpty()) {
        stringResource(R.string.edit_pages_selected_suffix, selectedPageIds.size)
    } else {
        ""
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
                        text = stringResource(R.string.edit_pages_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = ext.textPrimary
                    )
                    Text(
                        text = "$fileName • $pageCountText$selectedSuffix",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(PdfStudioColors.AccentCrimson.copy(alpha = if (ext.isDark) 0.18f else 0.12f))
                        .clickable(onClick = onSwitchToDeleteMode)
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = stringResource(R.string.edit_pages_delete_mode),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = PdfStudioColors.AccentCrimson
                    )
                }
            }

            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(pages) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { offset ->
                                val hit = gridState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                                    offset.x >= item.offset.x &&
                                        offset.x <= item.offset.x + item.size.width &&
                                        offset.y >= item.offset.y &&
                                        offset.y <= item.offset.y + item.size.height
                                }
                                if (hit != null && hit.index in pages.indices) {
                                    draggingId = pages[hit.index].id
                                    dragOffsetX = 0f
                                    dragOffsetY = 0f
                                }
                            },
                            onDragEnd = {
                                draggingId = null
                                dragOffsetX = 0f
                                dragOffsetY = 0f
                            },
                            onDragCancel = {
                                draggingId = null
                                dragOffsetX = 0f
                                dragOffsetY = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val currentId = draggingId ?: return@detectDragGesturesAfterLongPress
                                dragOffsetX += dragAmount.x
                                dragOffsetY += dragAmount.y

                                val fromIdx = pages.indexOfFirst { it.id == currentId }
                                if (fromIdx == -1) return@detectDragGesturesAfterLongPress
                                val draggedInfo = gridState.layoutInfo.visibleItemsInfo
                                    .firstOrNull { it.index == fromIdx }
                                    ?: return@detectDragGesturesAfterLongPress

                                val centerX = draggedInfo.offset.x + draggedInfo.size.width / 2f + dragOffsetX
                                val centerY = draggedInfo.offset.y + draggedInfo.size.height / 2f + dragOffsetY

                                val target = gridState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                                    item.index != fromIdx &&
                                        centerX >= item.offset.x &&
                                        centerX <= item.offset.x + item.size.width &&
                                        centerY >= item.offset.y &&
                                        centerY <= item.offset.y + item.size.height
                                }
                                if (target != null && target.index in pages.indices) {
                                    onReorderPages(fromIdx, target.index)
                                    dragOffsetX = 0f
                                    dragOffsetY = 0f
                                }
                            }
                        )
                    },
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 120.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(pages, key = { _, page -> page.id }) { index, page ->
                    val isSelected = selectedPageIds.contains(page.id)
                    val isDragging = draggingId == page.id

                    EditPageTile(
                        pdfFile = pdfFile,
                        page = page,
                        displayIndex = index + 1,
                        isSelected = isSelected,
                        isDragging = isDragging,
                        dragOffsetX = if (isDragging) dragOffsetX else 0f,
                        dragOffsetY = if (isDragging) dragOffsetY else 0f,
                        pdfEngine = pdfEngine,
                        onToggleSelect = { onToggleSelect(page.id) },
                        onQuickReorder = {
                            if (pages.size > 1) moveDialogPageId = page.id
                        },
                        onOpenActions = { actionMenuPageId = page.id }
                    )
                }
            }
        }

        FloatingEditActionBar(
            selectedCount = selectedPageIds.size,
            canSave = pages.isNotEmpty(),
            onRotate = onRotateSelected,
            onDelete = {
                if (selectedPageIds.isEmpty()) onSwitchToDeleteMode() else onDeleteSelected()
            },
            onAddPage = { showAddSheet = true },
            onSave = onSave,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    actionMenuPageId?.let { targetId ->
        val idx = pages.indexOfFirst { it.id == targetId }
        if (idx in pages.indices) {
            PageActionBottomSheet(
                displayPageNumber = idx + 1,
                canDelete = pages.size > 1,
                canReorder = pages.size > 1,
                onDismiss = { actionMenuPageId = null },
                onEditPageContent = { onEditPageContent(targetId) },
                onDeletePage = { onDeleteSinglePage(targetId) },
                onRotateCw = { onRotatePageCw(targetId) },
                onRotateCcw = { onRotatePageCcw(targetId) },
                onInsertBlankAfter = { onInsertBlankAfter(targetId) },
                onExtractPage = { onExtractPage(targetId) },
                onMovePage = { moveDialogPageId = targetId }
            )
        } else {
            actionMenuPageId = null
        }
    }

    moveDialogPageId?.let { targetId ->
        val idx = pages.indexOfFirst { it.id == targetId }
        if (idx in pages.indices && pages.size > 1) {
            MovePageDialog(
                currentIndex = idx,
                totalPages = pages.size,
                onDismiss = { moveDialogPageId = null },
                onMoveToIndex = { destIdx -> onReorderPages(idx, destIdx) }
            )
        } else {
            moveDialogPageId = null
        }
    }

    if (showAddSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = sheetState,
            containerColor = ext.cardSurface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.action_add_page),
                    style = MaterialTheme.typography.titleLarge,
                    color = ext.textPrimary
                )
                AddPageOptionRow(
                    icon = Icons.Rounded.Description,
                    accent = PdfStudioColors.AccentIndigo,
                    title = stringResource(R.string.edit_pages_add_blank),
                    subtitle = stringResource(R.string.edit_pages_add_blank_sub),
                    onClick = {
                        showAddSheet = false
                        onAddBlankPage()
                    }
                )
                AddPageOptionRow(
                    icon = Icons.Rounded.Image,
                    accent = PdfStudioColors.AccentAmber,
                    title = stringResource(R.string.edit_pages_add_image),
                    subtitle = stringResource(R.string.edit_pages_add_image_sub),
                    onClick = {
                        showAddSheet = false
                        onPickImagePage()
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun EditPageTile(
    pdfFile: File,
    page: EditablePage,
    displayIndex: Int,
    isSelected: Boolean,
    isDragging: Boolean,
    dragOffsetX: Float,
    dragOffsetY: Float,
    pdfEngine: PdfEngine,
    onToggleSelect: () -> Unit,
    onQuickReorder: () -> Unit,
    onOpenActions: () -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    val normRot = ((page.rotationDegrees % 360) + 360) % 360

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 10f else 0f)
            .graphicsLayer {
                translationX = dragOffsetX
                translationY = dragOffsetY
                scaleX = if (isDragging) 1.04f else 1f
                scaleY = if (isDragging) 1.04f else 1f
            }
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onToggleSelect),
        shape = RoundedCornerShape(18.dp),
        color = ext.cardSurface,
        border = BorderStroke(
            width = if (isSelected || isDragging) 2.dp else 1.dp,
            color = when {
                isDragging -> PdfStudioColors.AccentIndigo
                isSelected -> PdfStudioColors.AccentCrimson
                else -> ext.subtleBorder
            }
        )
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.74f)
            ) {
                PdfPageThumbnail(
                    pdfFile = pdfFile,
                    editablePage = page,
                    pdfEngine = pdfEngine,
                    modifier = Modifier.fillMaxSize()
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xCC12151C))
                        .clickable(onClick = onQuickReorder),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragIndicator,
                        contentDescription = stringResource(R.string.edit_pages_drag_reorder_cd),
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) PdfStudioColors.AccentCrimson
                            else Color(0xB312151C)
                        )
                        .border(
                            width = 1.5.dp,
                            color = if (isSelected) PdfStudioColors.AccentCrimson else Color.White.copy(alpha = 0.7f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = stringResource(R.string.edit_pages_selected_cd),
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                PageMoreActionsButton(
                    onClick = onOpenActions,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.page_number_format, displayIndex),
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.textPrimary
                )
                if (normRot != 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(PdfStudioColors.AccentTeal.copy(alpha = 0.16f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${normRot}°",
                            style = MaterialTheme.typography.labelSmall,
                            color = PdfStudioColors.AccentTeal
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingEditActionBar(
    selectedCount: Int,
    canSave: Boolean,
    onRotate: () -> Unit,
    onDelete: () -> Unit,
    onAddPage: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PdfStudioThemeTokens.extended
    val shape = RoundedCornerShape(30.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(16.dp, shape)
                .clip(shape)
                .background(ext.glassSurface)
                .border(1.dp, ext.glassBorder, shape)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ActionBarItem(
                icon = Icons.AutoMirrored.Rounded.RotateRight,
                label = stringResource(R.string.action_rotate),
                tint = ext.textPrimary,
                onClick = onRotate,
                modifier = Modifier.weight(1f)
            )
            ActionBarItem(
                icon = Icons.Rounded.DeleteOutline,
                label = if (selectedCount > 0) {
                    stringResource(R.string.edit_pages_delete_count, selectedCount)
                } else {
                    stringResource(R.string.action_delete)
                },
                tint = PdfStudioColors.AccentCrimson,
                onClick = onDelete,
                modifier = Modifier.weight(1f)
            )
            ActionBarItem(
                icon = Icons.Rounded.Add,
                label = stringResource(R.string.action_add_page),
                tint = ext.textPrimary,
                onClick = onAddPage,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Row(
                modifier = Modifier
                    .height(46.dp)
                    .clip(RoundedCornerShape(23.dp))
                    .background(if (canSave) PdfStudioColors.AccentCrimson else ext.elevatedSurface)
                    .clickable(enabled = canSave, onClick = onSave)
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_save),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun ActionBarItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AddPageOptionRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = ext.elevatedSurface
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MatteIconBadge(icon = icon, accentColor = accent, containerSize = 42.dp, iconSize = 22.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
            }
        }
    }
}
