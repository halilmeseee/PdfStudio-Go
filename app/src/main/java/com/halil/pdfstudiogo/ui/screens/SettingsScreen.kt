package com.halil.pdfstudiogo.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.halil.pdfstudiogo.R
import com.halil.pdfstudiogo.model.AppLanguage
import com.halil.pdfstudiogo.model.AppSettings
import com.halil.pdfstudiogo.model.CustomFontEntry
import com.halil.pdfstudiogo.model.ThemeMode
import com.halil.pdfstudiogo.ui.theme.PdfStudioColors
import com.halil.pdfstudiogo.ui.theme.PdfStudioThemeTokens
import java.io.File

@Composable
fun SettingsScreen(
    settings: AppSettings,
    customFonts: List<CustomFontEntry>,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectDpi: (Int) -> Unit,
    onTogglePreserveAspect: (Boolean) -> Unit,
    onToggleAutoSaveDownloads: (Boolean) -> Unit,
    onImportFontUri: (Uri) -> Unit,
    onDeleteCustomFont: (CustomFontEntry) -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    val dpiOptions = listOf(150, 200, 300)

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportFontUri(uri)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = ext.textPrimary
                )
                Text(
                    text = stringResource(R.string.settings_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
            }
        }

        // Language selector (System, Türkçe, English)
        item {
            SettingsSectionCard(title = stringResource(R.string.settings_language)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        SelectablePill(
                            label = stringResource(lang.labelRes),
                            selected = settings.language == lang,
                            onClick = { onSelectLanguage(lang) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.settings_language_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
            }
        }

        item {
            SettingsSectionCard(title = stringResource(R.string.settings_appearance)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        SelectablePill(
                            label = stringResource(mode.labelRes),
                            selected = settings.themeMode == mode,
                            onClick = { onSelectTheme(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item {
            SettingsSectionCard(title = stringResource(R.string.settings_default_dpi)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    dpiOptions.forEach { dpi ->
                        SelectablePill(
                            label = "$dpi DPI",
                            selected = settings.defaultExportDpi == dpi,
                            onClick = { onSelectDpi(dpi) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.settings_dpi_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
            }
        }

        item {
            SettingsSectionCard(title = stringResource(R.string.settings_export_prefs)) {
                SettingToggleRow(
                    title = stringResource(R.string.settings_preserve_aspect),
                    subtitle = stringResource(R.string.settings_preserve_aspect_sub),
                    checked = settings.preserveAspectRatio,
                    onCheckedChange = onTogglePreserveAspect
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = ext.subtleBorder
                )
                SettingToggleRow(
                    title = stringResource(R.string.settings_auto_save),
                    subtitle = stringResource(R.string.settings_auto_save_sub),
                    checked = settings.autoSaveToDownloads,
                    onCheckedChange = onToggleAutoSaveDownloads
                )
            }
        }

        // Custom Fonts Import & Management
        item {
            SettingsSectionCard(title = stringResource(R.string.settings_custom_fonts)) {
                Text(
                    text = stringResource(R.string.settings_custom_fonts_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(13.dp))
                        .background(PdfStudioColors.AccentCrimson)
                        .clickable {
                            fontPickerLauncher.launch(
                                arrayOf(
                                    "font/ttf",
                                    "font/otf",
                                    "application/x-font-ttf",
                                    "application/x-font-opentype",
                                    "*/*"
                                )
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileUpload,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.settings_import_font),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (customFonts.isEmpty()) {
                    Text(
                        text = stringResource(R.string.settings_custom_fonts_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        customFonts.forEach { fontEntry ->
                            CustomFontRow(
                                entry = fontEntry,
                                onDelete = { onDeleteCustomFont(fontEntry) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = ext.cardSurface,
                border = BorderStroke(1.dp, ext.subtleBorder)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = stringResource(R.string.settings_about_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = ext.textSecondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_pdfstudio_logo),
                            contentDescription = stringResource(R.string.app_name),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(13.dp))
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                color = ext.textPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.settings_about_version),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(PdfStudioColors.AccentTeal.copy(alpha = if (ext.isDark) 0.14f else 0.10f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = PdfStudioColors.AccentTeal,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.settings_privacy_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.subtleBorder)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = ext.textPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SelectablePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PdfStudioThemeTokens.extended
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(
                if (selected) PdfStudioColors.AccentCrimson
                else ext.elevatedSurface
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) Color.White else ext.textSecondary
        )
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = ext.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ext.textSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = PdfStudioColors.AccentCrimson,
                uncheckedThumbColor = ext.textSecondary,
                uncheckedTrackColor = ext.elevatedSurface
            )
        )
    }
}

@Composable
private fun CustomFontRow(
    entry: CustomFontEntry,
    onDelete: () -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    val previewFamily = remember(entry.filePath) {
        runCatching {
            val file = File(entry.filePath)
            if (file.exists()) FontFamily(Font(file)) else FontFamily.SansSerif
        }.getOrDefault(FontFamily.SansSerif)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(ext.elevatedSurface)
            .border(1.dp, ext.subtleBorder, RoundedCornerShape(13.dp))
            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(PdfStudioColors.AccentIndigo.copy(alpha = if (ext.isDark) 0.20f else 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.FontDownload,
                contentDescription = null,
                tint = PdfStudioColors.AccentIndigo,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.displayName,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = previewFamily),
                color = ext.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = entry.fileName,
                style = MaterialTheme.typography.labelSmall,
                color = ext.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = stringResource(R.string.settings_delete_font_cd),
                tint = PdfStudioColors.AccentCrimson,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
