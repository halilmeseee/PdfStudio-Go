package com.halil.pdfstudiogo.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.halil.pdfstudiogo.R
import com.halil.pdfstudiogo.engine.PdfEngine
import com.halil.pdfstudiogo.model.EditablePage
import com.halil.pdfstudiogo.ui.components.MovePageDialog
import com.halil.pdfstudiogo.ui.components.PageActionBottomSheet
import com.halil.pdfstudiogo.ui.components.PageMoreActionsButton
import com.halil.pdfstudiogo.ui.components.PdfPageThumbnail
import com.halil.pdfstudiogo.ui.theme.PdfStudioColors
import com.halil.pdfstudiogo.ui.theme.PdfStudioThemeTokens
import java.io.File

@Composable
fun DeletePagesScreen(
    fileName: String,
    pdfFile: File,
    pages: List<EditablePage>,
    markedPageIds: Set<String>,
    pdfEngine: PdfEngine,
    onBack: () -> Unit,
    onToggleMark: (String) -> Unit,
    onSelectOdd: () -> Unit,
    onSelectEven: () -> Unit,
    onClearSelection: () -> Unit,
    onEditPageContent: (String) -> Unit,
    onDeleteSinglePage: (String) -> Unit,
    onRotatePageCw: (String) -> Unit,
    onRotatePageCcw: (String) -> Unit,
    onInsertBlankAfter: (String) -> Unit,
    onExtractPage: (String) -> Unit,
    onReorderPages: (Int, Int) -> Unit,
    onConfirmDelete: () -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    val markedCount = markedPageIds.size
    val allMarked = markedCount >= pages.size && pages.isNotEmpty()
    val canDelete = markedCount > 0 && !allMarked

    var actionMenuPageId by remember { mutableStateOf<String?>(null) }
    var moveDialogPageId by remember { mutableStateOf<String?>(null) }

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
                        text = stringResource(R.string.tool_delete_pages_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = ext.textPrimary
                    )
                    Text(
                        text = fileName,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (markedCount > 0) PdfStudioColors.AccentCrimson.copy(alpha = 0.18f)
                            else ext.cardSurface
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (markedCount == 1) {
                            stringResource(R.string.delete_pages_marked_singular)
                        } else {
                            stringResource(R.string.delete_pages_marked_plural, markedCount)
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (markedCount > 0) PdfStudioColors.AccentCrimson else ext.textSecondary
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickSelectPill(
                    label = stringResource(R.string.delete_pages_odd),
                    onClick = onSelectOdd,
                    modifier = Modifier.weight(1f)
                )
                QuickSelectPill(
                    label = stringResource(R.string.delete_pages_even),
                    onClick = onSelectEven,
                    modifier = Modifier.weight(1f)
                )
                QuickSelectPill(
                    label = stringResource(R.string.delete_pages_clear),
                    onClick = onClearSelection,
                    modifier = Modifier.weight(1f)
                )
            }

            if (allMarked) {
                Text(
                    text = stringResource(R.string.delete_pages_keep_one),
                    style = MaterialTheme.typography.bodySmall,
                    color = PdfStudioColors.AccentCrimson,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(pages, key = { _, page -> page.id }) { index, page ->
                    val isMarked = markedPageIds.contains(page.id)
                    DeletePageTile(
                        pdfFile = pdfFile,
                        page = page,
                        displayIndex = index + 1,
                        isMarked = isMarked,
                        pdfEngine = pdfEngine,
                        onToggle = { onToggleMark(page.id) },
                        onOpenActions = { actionMenuPageId = page.id }
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Button(
                onClick = onConfirmDelete,
                enabled = canDelete,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .shadow(if (canDelete) 14.dp else 0.dp, RoundedCornerShape(999.dp)),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PdfStudioColors.AccentCrimson,
                    contentColor = Color.White,
                    disabledContainerColor = ext.elevatedSurface,
                    disabledContentColor = ext.textSecondary
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when (markedCount) {
                        0 -> stringResource(R.string.delete_pages_tap_prompt)
                        1 -> stringResource(R.string.delete_pages_confirm_singular)
                        else -> stringResource(R.string.delete_pages_confirm_plural, markedCount)
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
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
}

@Composable
private fun QuickSelectPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PdfStudioThemeTokens.extended
    Surface(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.subtleBorder)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = ext.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DeletePageTile(
    pdfFile: File,
    page: EditablePage,
    displayIndex: Int,
    isMarked: Boolean,
    pdfEngine: PdfEngine,
    onToggle: () -> Unit,
    onOpenActions: () -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onToggle),
        shape = RoundedCornerShape(18.dp),
        color = ext.cardSurface,
        border = BorderStroke(
            width = if (isMarked) 2.5.dp else 1.dp,
            color = if (isMarked) PdfStudioColors.AccentCrimson else ext.subtleBorder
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

                if (isMarked) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x7812151C))
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(PdfStudioColors.AccentCrimson),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.delete_pages_marked_cd),
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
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
                    color = if (isMarked) PdfStudioColors.AccentCrimson else ext.textPrimary
                )
                if (isMarked) {
                    Text(
                        text = stringResource(R.string.delete_pages_marked_badge),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = PdfStudioColors.AccentCrimson
                    )
                }
            }
        }
    }
}
