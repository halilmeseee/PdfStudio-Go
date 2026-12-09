package com.halil.pdfstudiogo.ui.screens

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.halil.pdfstudiogo.R
import com.halil.pdfstudiogo.model.RecentFileEntry
import com.halil.pdfstudiogo.model.ToolType
import com.halil.pdfstudiogo.model.formatFileSize
import com.halil.pdfstudiogo.ui.components.MatteIconBadge
import com.halil.pdfstudiogo.ui.theme.PdfStudioColors
import com.halil.pdfstudiogo.ui.theme.PdfStudioThemeTokens

private data class HomeToolCardSpec(
    val tool: ToolType,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    val icon: ImageVector,
    val accent: Color,
    val showNewBadge: Boolean = false
)

@Composable
fun ToolsScreen(
    recentFiles: List<RecentFileEntry>,
    onSelectTool: (ToolType) -> Unit,
    onOpenRecent: (RecentFileEntry) -> Unit,
    onSeeAllRecent: () -> Unit
) {
    val ext = PdfStudioThemeTokens.extended

    val homeTools = remember {
        listOf(
            HomeToolCardSpec(
                tool = ToolType.MERGE_PDF,
                titleRes = R.string.tool_merge_title,
                subtitleRes = R.string.tool_merge_subtitle,
                icon = Icons.Rounded.MergeType,
                accent = PdfStudioColors.AccentCrimson
            ),
            HomeToolCardSpec(
                tool = ToolType.SPLIT_PDF,
                titleRes = R.string.tool_split_title,
                subtitleRes = R.string.tool_split_subtitle,
                icon = Icons.Rounded.CallSplit,
                accent = PdfStudioColors.AccentAmber
            ),
            HomeToolCardSpec(
                tool = ToolType.COMPRESS_PDF,
                titleRes = R.string.tool_compress_title,
                subtitleRes = R.string.tool_compress_subtitle,
                icon = Icons.Rounded.Compress,
                accent = PdfStudioColors.AccentTeal
            ),
            HomeToolCardSpec(
                tool = ToolType.EDIT_PAGES,
                titleRes = R.string.tool_edit_delete_title,
                subtitleRes = R.string.tool_edit_delete_subtitle,
                icon = Icons.Rounded.AutoAwesomeMotion,
                accent = PdfStudioColors.AccentRose
            ),
            HomeToolCardSpec(
                tool = ToolType.PAGE_EDITOR,
                titleRes = R.string.tool_page_editor_title,
                subtitleRes = R.string.tool_page_editor_subtitle,
                icon = Icons.Rounded.Draw,
                accent = PdfStudioColors.AccentIndigo,
                showNewBadge = true
            ),
            HomeToolCardSpec(
                tool = ToolType.PDF_TO_PPTX,
                titleRes = R.string.tool_pptx_pdf_title,
                subtitleRes = R.string.tool_pptx_pdf_subtitle,
                icon = Icons.Rounded.SwapHoriz,
                accent = PdfStudioColors.AccentCoral
            )
        )
    }

    val toolRows = remember(homeTools) { homeTools.chunked(2) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Minimal Top App Bar (Logo + Title only)
        item {
            MinimalTopAppBar()
        }

        // Clean 2-Column 6-Card Grid (directly tappable, no inner action pills)
        items(toolRows.size) { rowIndex ->
            val pair = toolRows[rowIndex]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { spec ->
                    HomeToolGridCard(
                        spec = spec,
                        onClick = { onSelectTool(spec.tool) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        // Recent Documents Horizontal Row
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.home_recent_documents),
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.textPrimary
                )
                if (recentFiles.isNotEmpty()) {
                    TextButton(
                        onClick = onSeeAllRecent,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_see_all),
                            style = MaterialTheme.typography.labelLarge,
                            color = PdfStudioColors.AccentCrimson
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (recentFiles.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = ext.cardSurface,
                    border = BorderStroke(1.dp, ext.subtleBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MatteIconBadge(
                            icon = Icons.Rounded.History,
                            accentColor = PdfStudioColors.AccentIndigo,
                            containerSize = 40.dp,
                            iconSize = 20.dp,
                            cornerRadius = 12.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.home_recent_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(recentFiles.take(10), key = { it.id }) { entry ->
                        RecentDocumentHorizontalCard(
                            entry = entry,
                            onClick = { onOpenRecent(entry) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalTopAppBar() {
    val ext = PdfStudioThemeTokens.extended
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_pdfstudio_logo),
            contentDescription = stringResource(R.string.logo_content_desc),
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = ext.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HomeToolGridCard(
    spec: HomeToolCardSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PdfStudioThemeTokens.extended
    Surface(
        modifier = modifier
            .height(158.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.subtleBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                MatteIconBadge(
                    icon = spec.icon,
                    accentColor = spec.accent,
                    containerSize = 46.dp,
                    iconSize = 24.dp
                )
                if (spec.showNewBadge) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(PdfStudioColors.AccentCrimson)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_badge_new),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = Color.White
                        )
                    }
                }
            }

            Column {
                Text(
                    text = stringResource(spec.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(spec.subtitleRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RecentDocumentHorizontalCard(
    entry: RecentFileEntry,
    onClick: () -> Unit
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
            .width(224.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.subtleBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MatteIconBadge(
                    icon = icon,
                    accentColor = accent,
                    containerSize = 38.dp,
                    iconSize = 19.dp,
                    cornerRadius = 11.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(ext.elevatedSurface)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = entry.toolLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = entry.fileName,
                style = MaterialTheme.typography.titleSmall,
                color = ext.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "${formatFileSize(entry.sizeBytes)} • $countLabel",
                style = MaterialTheme.typography.bodySmall,
                color = ext.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = relativeTime,
                style = MaterialTheme.typography.labelSmall,
                color = ext.textSecondary,
                maxLines = 1
            )
        }
    }
}
