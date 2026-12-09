package com.halil.pdfstudiogo.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.halil.pdfstudiogo.R
import com.halil.pdfstudiogo.ui.theme.PdfStudioColors
import com.halil.pdfstudiogo.ui.theme.PdfStudioThemeTokens

@Composable
fun PageMoreActionsButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(Color(0xCC12151C))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MoreHoriz,
            contentDescription = stringResource(R.string.edit_pages_more_actions),
            tint = Color.White,
            modifier = Modifier.size(18.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageActionBottomSheet(
    displayPageNumber: Int,
    canDelete: Boolean,
    canReorder: Boolean,
    onDismiss: () -> Unit,
    onEditPageContent: () -> Unit,
    onDeletePage: () -> Unit,
    onRotateCw: () -> Unit,
    onRotateCcw: () -> Unit,
    onInsertBlankAfter: () -> Unit,
    onExtractPage: () -> Unit,
    onMovePage: () -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.cardSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.page_menu_title, displayPageNumber),
                style = MaterialTheme.typography.titleLarge,
                color = ext.textPrimary,
                modifier = Modifier.padding(bottom = 4.dp)
            )

            PageActionRow(
                icon = Icons.Rounded.Draw,
                accent = PdfStudioColors.AccentBlue,
                label = stringResource(R.string.page_menu_edit_content),
                onClick = {
                    onDismiss()
                    onEditPageContent()
                }
            )
            PageActionRow(
                icon = Icons.AutoMirrored.Rounded.RotateRight,
                accent = PdfStudioColors.AccentTeal,
                label = stringResource(R.string.page_menu_rotate_cw),
                onClick = {
                    onDismiss()
                    onRotateCw()
                }
            )
            PageActionRow(
                icon = Icons.AutoMirrored.Rounded.RotateLeft,
                accent = PdfStudioColors.AccentTeal,
                label = stringResource(R.string.page_menu_rotate_ccw),
                onClick = {
                    onDismiss()
                    onRotateCcw()
                }
            )
            PageActionRow(
                icon = Icons.Rounded.NoteAdd,
                accent = PdfStudioColors.AccentIndigo,
                label = stringResource(R.string.page_menu_insert_blank_after),
                onClick = {
                    onDismiss()
                    onInsertBlankAfter()
                }
            )
            PageActionRow(
                icon = Icons.Rounded.FileUpload,
                accent = PdfStudioColors.AccentAmber,
                label = stringResource(R.string.page_menu_extract_page),
                onClick = {
                    onDismiss()
                    onExtractPage()
                }
            )
            if (canReorder) {
                PageActionRow(
                    icon = Icons.Rounded.OpenWith,
                    accent = PdfStudioColors.AccentIndigo,
                    label = stringResource(R.string.page_menu_move_reorder),
                    onClick = {
                        onDismiss()
                        onMovePage()
                    }
                )
            }
            PageActionRow(
                icon = Icons.Rounded.DeleteOutline,
                accent = PdfStudioColors.AccentCrimson,
                label = stringResource(R.string.page_menu_delete_page),
                enabled = canDelete,
                onClick = {
                    onDismiss()
                    onDeletePage()
                }
            )

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun PageActionRow(
    icon: ImageVector,
    accent: Color,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = ext.elevatedSurface.copy(alpha = if (enabled) 1f else 0.5f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MatteIconBadge(
                icon = icon,
                accentColor = if (enabled) accent else ext.textSecondary,
                containerSize = 36.dp,
                iconSize = 19.dp,
                cornerRadius = 10.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) ext.textPrimary else ext.textSecondary
            )
        }
    }
}

@Composable
fun MovePageDialog(
    currentIndex: Int,
    totalPages: Int,
    onDismiss: () -> Unit,
    onMoveToIndex: (Int) -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    var targetOneBased by remember(currentIndex, totalPages) {
        mutableIntStateOf((currentIndex + 1).coerceIn(1, totalPages.coerceAtLeast(1)))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.cardSurface,
        titleContentColor = ext.textPrimary,
        textContentColor = ext.textSecondary,
        title = {
            Text(
                text = stringResource(R.string.move_page_title, currentIndex + 1),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.move_page_hint, totalPages),
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = currentIndex > 0) {
                                onMoveToIndex(currentIndex - 1)
                                onDismiss()
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = ext.elevatedSurface
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = null,
                                tint = if (currentIndex > 0) ext.textPrimary else ext.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.move_page_earlier),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (currentIndex > 0) ext.textPrimary else ext.textSecondary
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = currentIndex < totalPages - 1) {
                                onMoveToIndex(currentIndex + 1)
                                onDismiss()
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = ext.elevatedSurface
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = null,
                                tint = if (currentIndex < totalPages - 1) ext.textPrimary else ext.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.move_page_later),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (currentIndex < totalPages - 1) ext.textPrimary else ext.textSecondary
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.move_page_position),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ext.elevatedSurface)
                                .clickable(enabled = targetOneBased > 1) { targetOneBased-- },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "−",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (targetOneBased > 1) ext.textPrimary else ext.textSecondary
                            )
                        }
                        Text(
                            text = "$targetOneBased",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ext.textPrimary
                        )
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ext.elevatedSurface)
                                .clickable(enabled = targetOneBased < totalPages) { targetOneBased++ },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "+",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (targetOneBased < totalPages) ext.textPrimary else ext.textSecondary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val destIdx = (targetOneBased - 1).coerceIn(0, (totalPages - 1).coerceAtLeast(0))
                    if (destIdx != currentIndex) {
                        onMoveToIndex(destIdx)
                    }
                    onDismiss()
                }
            ) {
                Text(
                    text = stringResource(R.string.move_page_confirm),
                    color = PdfStudioColors.AccentCrimson
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    color = ext.textSecondary
                )
            }
        }
    )
}
