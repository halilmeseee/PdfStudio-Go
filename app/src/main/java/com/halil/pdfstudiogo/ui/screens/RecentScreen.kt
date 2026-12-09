package com.halil.pdfstudiogo.ui.screens

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.halil.pdfstudiogo.R
import com.halil.pdfstudiogo.model.RecentFileEntry
import com.halil.pdfstudiogo.model.formatFileSize
import com.halil.pdfstudiogo.ui.components.MatteIconBadge
import com.halil.pdfstudiogo.ui.theme.PdfStudioColors
import com.halil.pdfstudiogo.ui.theme.PdfStudioThemeTokens

private enum class RecentFilter(@StringRes val labelRes: Int) {
    ALL(R.string.recent_filter_all),
    PDF(R.string.recent_filter_pdf),
    PPTX(R.string.recent_filter_pptx)
}

@Composable
fun RecentScreen(
    entries: List<RecentFileEntry>,
    onOpenEntry: (RecentFileEntry) -> Unit,
    onShareEntry: (RecentFileEntry) -> Unit,
    onDeleteEntry: (RecentFileEntry) -> Unit,
    onClearAll: () -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    var filter by remember { mutableStateOf(RecentFilter.ALL) }

    val filtered = remember(entries, filter) {
        when (filter) {
            RecentFilter.ALL -> entries
            RecentFilter.PDF -> entries.filter {
                it.mimeType.contains("pdf", true) || it.fileName.endsWith(".pdf", true)
            }
            RecentFilter.PPTX -> entries.filter {
                it.mimeType.contains("presentation", true) || it.fileName.endsWith(".pptx", true)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = stringResource(R.string.recent_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = ext.textPrimary
                )
                Text(
                    text = stringResource(R.string.recent_count_format, entries.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
            }
            if (entries.isNotEmpty()) {
                TextButton(onClick = onClearAll) {
                    Text(stringResource(R.string.action_clear_all), color = PdfStudioColors.AccentCrimson)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RecentFilter.entries.forEach { option ->
                val selected = filter == option
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (selected) PdfStudioColors.AccentCrimson
                            else ext.cardSurface
                        )
                        .clickable { filter = option }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = stringResource(option.labelRes),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) Color.White else ext.textSecondary
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 110.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 40.dp)
                ) {
                    MatteIconBadge(
                        icon = Icons.Rounded.History,
                        accentColor = PdfStudioColors.AccentIndigo,
                        containerSize = 60.dp,
                        iconSize = 30.dp,
                        cornerRadius = 18.dp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.recent_empty_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = ext.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.recent_empty_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textSecondary
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 116.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { entry ->
                    RecentFileCard(
                        entry = entry,
                        onOpen = { onOpenEntry(entry) },
                        onShare = { onShareEntry(entry) },
                        onDelete = { onDeleteEntry(entry) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentFileCard(
    entry: RecentFileEntry,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    val isPptx = entry.mimeType.contains("presentation", true) || entry.fileName.endsWith(".pptx", true)
    val accent = if (isPptx) PdfStudioColors.AccentCoral else PdfStudioColors.AccentCrimson
    val icon = if (isPptx) Icons.Rounded.Slideshow else Icons.Rounded.PictureAsPdf
    val relativeTime = remember(entry.timestampMillis) {
        DateUtils.getRelativeTimeSpanString(
            entry.timestampMillis,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS
        ).toString()
    }
    val countLabel = if (isPptx) {
        if (entry.pageCount == 1) stringResource(R.string.unit_slide_singular)
        else stringResource(R.string.unit_slide_plural, entry.pageCount)
    } else {
        if (entry.pageCount == 1) stringResource(R.string.unit_page_singular)
        else stringResource(R.string.unit_page_plural, entry.pageCount)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(18.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.subtleBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MatteIconBadge(
                icon = icon,
                accentColor = accent,
                containerSize = 44.dp,
                iconSize = 22.dp,
                cornerRadius = 13.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.fileName,
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(ext.elevatedSurface)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = entry.toolLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = accent
                        )
                    }
                    Text(
                        text = "${formatFileSize(entry.sizeBytes)} • $countLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = relativeTime,
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textSecondary
                )
            }
            IconButton(onClick = onOpen, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.OpenInNew,
                    contentDescription = stringResource(R.string.action_open),
                    tint = ext.textPrimary,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(onClick = onShare, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = stringResource(R.string.action_share),
                    tint = ext.textPrimary,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.DeleteSweep,
                    contentDescription = stringResource(R.string.action_remove),
                    tint = ext.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}
