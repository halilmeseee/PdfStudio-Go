package com.halil.pdfstudiogo.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.halil.pdfstudiogo.R
import com.halil.pdfstudiogo.engine.PdfEngine
import com.halil.pdfstudiogo.model.EditablePage
import com.halil.pdfstudiogo.model.ExportedFile
import com.halil.pdfstudiogo.model.ProcessingResult
import com.halil.pdfstudiogo.model.formatFileSize
import com.halil.pdfstudiogo.ui.theme.PdfStudioColors
import com.halil.pdfstudiogo.ui.theme.PdfStudioThemeTokens
import java.io.File
import kotlin.math.roundToInt

@Composable
fun MatteIconBadge(
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    containerSize: Dp = 46.dp,
    iconSize: Dp = 24.dp,
    cornerRadius: Dp = 14.dp
) {
    val ext = PdfStudioThemeTokens.extended
    Box(
        modifier = modifier
            .size(containerSize)
            .clip(RoundedCornerShape(cornerRadius))
            .background(accentColor.copy(alpha = if (ext.isDark) 0.16f else 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun ProcessingOverlay(
    progress: Float,
    statusMessage: String,
    modifier: Modifier = Modifier
) {
    val ext = PdfStudioThemeTokens.extended
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            shape = RoundedCornerShape(24.dp),
            color = ext.cardSurface,
            border = BorderStroke(1.dp, ext.subtleBorder)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(
                    color = PdfStudioColors.AccentCrimson,
                    trackColor = ext.elevatedSurface,
                    strokeWidth = 3.5.dp,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = stringResource(R.string.processing_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = statusMessage.ifBlank { stringResource(R.string.processing_default_status) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(16.dp))
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = PdfStudioColors.AccentCrimson,
                    trackColor = ext.elevatedSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${(progress.coerceIn(0f, 1f) * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.textSecondary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultBottomSheet(
    result: ProcessingResult,
    onOpen: (ExportedFile) -> Unit,
    onShare: (ExportedFile) -> Unit,
    onSaveCopyAs: (ExportedFile) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val primaryOutput = result.outputs.firstOrNull() ?: return

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.cardSurface,
        contentColor = ext.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(PdfStudioColors.AccentTeal.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = PdfStudioColors.AccentTeal,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.result_complete_format, result.toolLabel),
                        style = MaterialTheme.typography.titleLarge,
                        color = ext.textPrimary
                    )
                    Text(
                        text = if (result.outputs.size == 1) {
                            primaryOutput.fileName
                        } else {
                            stringResource(R.string.result_files_generated, result.outputs.size)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ext.elevatedSurface)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.result_output_size),
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textSecondary
                    )
                    Text(
                        text = formatFileSize(result.resultBytes),
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.textPrimary
                    )
                }
                if (result.originalBytes > 0L && result.resultBytes < result.originalBytes) {
                    val savedPct = (((result.originalBytes - result.resultBytes).toDouble() /
                        result.originalBytes.toDouble()) * 100.0).roundToInt()
                    if (savedPct > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(PdfStudioColors.AccentTeal.copy(alpha = 0.18f))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.result_smaller_format, savedPct),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = PdfStudioColors.AccentTeal
                            )
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (primaryOutput.mimeType.contains("presentation")) {
                            stringResource(R.string.result_slides)
                        } else {
                            stringResource(R.string.result_pages)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textSecondary
                    )
                    Text(
                        text = "${result.outputs.sumOf { it.pageCount }}",
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.textPrimary
                    )
                }
            }

            if (primaryOutput.savedToDownloads) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DownloadDone,
                        contentDescription = null,
                        tint = PdfStudioColors.AccentTeal,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.result_saved_downloads),
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { onOpen(primaryOutput) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PdfStudioColors.AccentCrimson,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_open))
                }

                OutlinedButton(
                    onClick = { onShare(primaryOutput) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_share))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { onSaveCopyAs(primaryOutput) }) {
                    Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_save_copy_as))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_done), color = ext.textSecondary)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
fun PdfPageThumbnail(
    pdfFile: File,
    editablePage: EditablePage,
    pdfEngine: PdfEngine,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(pdfFile.absolutePath, editablePage.id, editablePage.rotationDegrees) {
        mutableStateOf<Bitmap?>(null)
    }

    LaunchedEffect(pdfFile.absolutePath, editablePage.id, editablePage.rotationDegrees) {
        bitmap = when {
            editablePage.isBlank -> null
            editablePage.insertedImagePath != null -> {
                pdfEngine.renderImageThumbnail(
                    imageFile = File(editablePage.insertedImagePath),
                    targetWidthPx = 380,
                    rotationDegrees = editablePage.rotationDegrees
                )
            }
            editablePage.sourcePageIndex >= 0 -> {
                pdfEngine.renderThumbnail(
                    pdfFile = pdfFile,
                    pageIndex = editablePage.sourcePageIndex,
                    targetWidthPx = 380,
                    rotationDegrees = editablePage.rotationDegrees
                )
            }
            else -> null
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .border(1.dp, Color.Black.copy(alpha = 0.08f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        val current = bitmap
        when {
            editablePage.isBlank -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = Color(0xFFB0B8C8),
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.page_blank_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF7A859A)
                    )
                }
            }
            current != null && !current.isRecycled -> {
                Image(
                    bitmap = current.asImageBitmap(),
                    contentDescription = stringResource(R.string.page_preview_cd),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = PdfStudioColors.AccentCrimson.copy(alpha = 0.65f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
