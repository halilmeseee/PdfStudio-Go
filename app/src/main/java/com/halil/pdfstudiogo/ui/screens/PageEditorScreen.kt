package com.halil.pdfstudiogo.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.halil.pdfstudiogo.R
import com.halil.pdfstudiogo.engine.EditorFontFamily
import com.halil.pdfstudiogo.engine.NormalizedPoint
import com.halil.pdfstudiogo.engine.PageAnnotation
import com.halil.pdfstudiogo.engine.PageEditorEngine
import com.halil.pdfstudiogo.engine.PageEditorTool
import com.halil.pdfstudiogo.engine.RenderedEditorPage
import com.halil.pdfstudiogo.model.CustomFontEntry
import com.halil.pdfstudiogo.model.EditablePage
import com.halil.pdfstudiogo.ui.theme.PdfStudioColors
import com.halil.pdfstudiogo.ui.theme.PdfStudioThemeTokens
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private data class EditorColorSwatch(
    val color: Color,
    val argb: Int,
    @StringRes val labelRes: Int
)

private val EditorSwatches = listOf(
    EditorColorSwatch(Color(0xFF111827), 0xFF111827.toInt(), R.string.editor_color_black),
    EditorColorSwatch(Color(0xFFDC2626), 0xFFDC2626.toInt(), R.string.editor_color_red),
    EditorColorSwatch(Color(0xFF2563EB), 0xFF2563EB.toInt(), R.string.editor_color_blue),
    EditorColorSwatch(Color(0xFF16A34A), 0xFF16A34A.toInt(), R.string.editor_color_green),
    EditorColorSwatch(Color(0xFFFACC15), 0xFFFACC15.toInt(), R.string.editor_color_yellow),
    EditorColorSwatch(Color(0xFFFFFFFF), 0xFFFFFFFF.toInt(), R.string.editor_color_white)
)

private val FontSizePresets = listOf(8, 10, 12, 14, 16, 18, 20, 24, 28, 36, 48, 60, 72)

private data class PendingTextDialog(
    val normalizedX: Float,
    val normalizedY: Float,
    val isTextEdit: Boolean,
    val editingId: String? = null,
    val initialText: String = ""
)

private enum class CanvasGestureMode {
    NONE,
    TRANSFORM,
    DRAW_STROKE,
    DRAW_WHITEOUT_RECT,
    DRAW_WHITEOUT_BRUSH,
    DRAG_OR_TAP_TEXT,
    RESIZE_TEXT,
    TAP_NEW_TEXT
}

private enum class WhiteoutShapeMode {
    BOX,
    BRUSH
}

private fun normalizeWhiteoutRect(
    start: NormalizedPoint,
    end: NormalizedPoint,
    strokeWidthRef: Float
): FloatArray {
    var left = min(start.x, end.x).coerceIn(0f, 1f)
    var right = max(start.x, end.x).coerceIn(0f, 1f)
    var top = min(start.y, end.y).coerceIn(0f, 1f)
    var bottom = max(start.y, end.y).coerceIn(0f, 1f)

    // Ensure horizontal swipes across a line of text or single taps never collapse to a 0px sliver
    val minBand = ((strokeWidthRef * 2.0f) / 1000f).coerceIn(0.018f, 0.065f)
    if (bottom - top < minBand) {
        val midY = (top + bottom) / 2f
        top = (midY - minBand / 2f).coerceIn(0f, 1f - minBand)
        bottom = (top + minBand).coerceAtMost(1f)
    }
    if (right - left < minBand) {
        val midX = (left + right) / 2f
        left = (midX - minBand / 2f).coerceIn(0f, 1f - minBand)
        right = (left + minBand).coerceAtMost(1f)
    }
    return floatArrayOf(left, top, right, bottom)
}

@Composable
fun PageEditorScreen(
    fileName: String,
    pdfFile: File,
    pages: List<EditablePage>,
    pagePosition: Int,
    customFonts: List<CustomFontEntry>,
    pageEditorEngine: PageEditorEngine,
    onBack: () -> Unit,
    onApplyChanges: (List<PageAnnotation>) -> Unit
) {
    val ext = PdfStudioThemeTokens.extended

    var renderedPage by remember(pdfFile.absolutePath, pagePosition, pages) {
        mutableStateOf<RenderedEditorPage?>(null)
    }
    var isLoading by remember(pdfFile.absolutePath, pagePosition, pages) {
        mutableStateOf(true)
    }

    LaunchedEffect(pdfFile.absolutePath, pagePosition, pages) {
        isLoading = true
        renderedPage = pageEditorEngine.renderPageForEditing(
            sourcePdf = pdfFile,
            pages = pages,
            pagePosition = pagePosition
        )
        isLoading = false
    }

    DisposableEffect(renderedPage) {
        val current = renderedPage?.bitmap
        onDispose {
            if (current != null && !current.isRecycled) {
                current.recycle()
            }
        }
    }

    // Undo / redo history stack of annotation snapshots
    var history by remember(pdfFile.absolutePath, pagePosition) {
        mutableStateOf<List<List<PageAnnotation>>>(listOf(emptyList()))
    }
    var historyIndex by remember(pdfFile.absolutePath, pagePosition) {
        mutableIntStateOf(0)
    }
    val annotations = history.getOrElse(historyIndex) { emptyList() }
    val canUndo = historyIndex > 0
    val canRedo = historyIndex < history.lastIndex

    var activeTool by remember { mutableStateOf(PageEditorTool.PEN) }
    var drawSwatch by remember { mutableStateOf(EditorSwatches[1]) } // Crimson default for drawing
    var textSwatch by remember { mutableStateOf(EditorSwatches[0]) } // Black default for text
    var strokeWidthRef by remember { mutableFloatStateOf(10f) }
    var whiteoutMode by remember { mutableStateOf(WhiteoutShapeMode.BOX) }
    var whiteoutAutoMatchBg by remember { mutableStateOf(true) }

    // Typography state (8pt..72pt + built-in & imported custom fonts)
    var textFontFamily by remember { mutableStateOf(EditorFontFamily.SANS_SERIF) }
    var selectedCustomFontPath by remember { mutableStateOf<String?>(null) }
    var textSizePt by remember { mutableFloatStateOf(16f) }
    var textIsBold by remember { mutableStateOf(false) }
    var textIsItalic by remember { mutableStateOf(false) }
    var showFontDropdown by remember { mutableStateOf(false) }
    var showSizeDropdown by remember { mutableStateOf(false) }

    val customComposeFonts = remember(customFonts) {
        buildMap<String, FontFamily> {
            customFonts.forEach { entry ->
                val file = File(entry.filePath)
                if (file.exists()) {
                    runCatching { FontFamily(Font(file)) }.getOrNull()?.let { family ->
                        put(entry.filePath, family)
                    }
                }
            }
        }
    }

    fun resolveComposeFontFamily(
        builtIn: EditorFontFamily,
        customPath: String?
    ): FontFamily {
        if (!customPath.isNullOrBlank()) {
            customComposeFonts[customPath]?.let { return it }
            val file = File(customPath)
            if (file.exists()) {
                runCatching { FontFamily(Font(file)) }.getOrNull()?.let { return it }
            }
        }
        return when (builtIn) {
            EditorFontFamily.SANS_SERIF -> FontFamily.SansSerif
            EditorFontFamily.SERIF -> FontFamily.Serif
            EditorFontFamily.MONOSPACE -> FontFamily.Monospace
        }
    }

    val textMeasurer = rememberTextMeasurer()

    // Selected / dragging text box
    var selectedTextBoxId by remember { mutableStateOf<String?>(null) }
    var draggingTextBox by remember { mutableStateOf<PageAnnotation.TextBox?>(null) }

    // Zoom & pan state (1.0f..5.0f)
    var zoomScale by remember(pdfFile.absolutePath, pagePosition) { mutableFloatStateOf(1f) }
    var panOffset by remember(pdfFile.absolutePath, pagePosition) { mutableStateOf(Offset.Zero) }

    // Live in-progress gestures
    var activeStrokePoints by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }
    var activeWhiteoutPoints by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }
    var whiteoutStart by remember { mutableStateOf<NormalizedPoint?>(null) }
    var whiteoutEnd by remember { mutableStateOf<NormalizedPoint?>(null) }
    var liveWhiteoutBgArgb by remember { mutableIntStateOf(android.graphics.Color.WHITE) }
    var pendingTextDialog by remember { mutableStateOf<PendingTextDialog?>(null) }

    fun clearActiveGestures() {
        activeStrokePoints = emptyList()
        activeWhiteoutPoints = emptyList()
        whiteoutStart = null
        whiteoutEnd = null
        draggingTextBox = null
    }

    val isTextTool = activeTool == PageEditorTool.TEXT_EDIT || activeTool == PageEditorTool.ADD_TEXT
    val selectedTextBox = remember(annotations, selectedTextBoxId) {
        annotations.filterIsInstance<PageAnnotation.TextBox>().firstOrNull { it.id == selectedTextBoxId }
    }

    fun commitAnnotations(next: List<PageAnnotation>) {
        val truncated = history.take(historyIndex + 1)
        history = truncated + listOf(next)
        historyIndex = history.lastIndex
    }

    fun syncTypographyFromBox(box: PageAnnotation.TextBox) {
        textFontFamily = box.fontFamily
        selectedCustomFontPath = box.customFontPath
        textSizePt = box.fontSizePt.coerceIn(8f, 72f)
        textIsBold = box.isBold
        textIsItalic = box.isItalic
        EditorSwatches.firstOrNull { it.argb == box.colorArgb }?.let { textSwatch = it }
    }

    fun updateSelectedTextBox(transform: (PageAnnotation.TextBox) -> PageAnnotation.TextBox) {
        val id = selectedTextBoxId ?: return
        var changed = false
        val updated = annotations.map { ann ->
            if (ann is PageAnnotation.TextBox && ann.id == id) {
                changed = true
                transform(ann)
            } else {
                ann
            }
        }
        if (changed) {
            commitAnnotations(updated)
        }
    }

    fun stepTextSize(delta: Float) {
        val nextSize = (textSizePt + delta).roundToInt().coerceIn(8, 72).toFloat()
        textSizePt = nextSize
        updateSelectedTextBox { it.copy(fontSizePt = nextSize) }
    }

    fun setTextSize(pt: Float) {
        val clamped = pt.coerceIn(8f, 72f)
        textSizePt = clamped
        updateSelectedTextBox { it.copy(fontSizePt = clamped) }
    }

    fun resetZoom() {
        zoomScale = 1f
        panOffset = Offset.Zero
    }

    // Keep selectedTextBoxId valid across undo/redo
    LaunchedEffect(annotations) {
        val id = selectedTextBoxId
        if (id != null && annotations.none { it is PageAnnotation.TextBox && it.id == id }) {
            selectedTextBoxId = null
        }
    }

    val isZoomed = zoomScale > 1.01f
    val zoomPercent = (zoomScale * 100f).roundToInt()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = ext.textPrimary
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.page_editor_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val pageCounter = stringResource(
                    R.string.page_editor_page_counter,
                    pagePosition + 1,
                    pages.size.coerceAtLeast(1)
                )
                val subtitle = if (isZoomed) {
                    "$pageCounter • $zoomPercent% • $fileName"
                } else {
                    "$pageCounter • $fileName"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // 100% Reset Zoom Button
            val resetZoomCd = stringResource(R.string.editor_zoom_reset)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (isZoomed) PdfStudioColors.AccentCrimson.copy(alpha = if (ext.isDark) 0.24f else 0.14f)
                        else ext.elevatedSurface
                    )
                    .border(
                        width = 1.dp,
                        color = if (isZoomed) PdfStudioColors.AccentCrimson.copy(alpha = 0.65f) else ext.subtleBorder,
                        shape = RoundedCornerShape(999.dp)
                    )
                    .clickable(onClick = ::resetZoom)
                    .semantics { contentDescription = resetZoomCd }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "100%",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isZoomed) PdfStudioColors.AccentCrimson else ext.textSecondary
                )
            }

            IconButton(
                onClick = {
                    if (canUndo) {
                        clearActiveGestures()
                        historyIndex--
                    }
                },
                enabled = canUndo,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = stringResource(R.string.action_undo),
                    tint = if (canUndo) ext.textPrimary else ext.textSecondary.copy(alpha = 0.35f)
                )
            }

            IconButton(
                onClick = {
                    if (canRedo) {
                        clearActiveGestures()
                        historyIndex++
                    }
                },
                enabled = canRedo,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Redo,
                    contentDescription = stringResource(R.string.action_redo),
                    tint = if (canRedo) ext.textPrimary else ext.textSecondary.copy(alpha = 0.35f)
                )
            }

            Spacer(modifier = Modifier.width(2.dp))

            val canApply = renderedPage != null && !isLoading
            Box(
                modifier = Modifier
                    .padding(end = 4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (canApply) PdfStudioColors.AccentCrimson else ext.elevatedSurface)
                    .clickable(enabled = canApply) {
                        selectedTextBoxId = null
                        onApplyChanges(annotations)
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = stringResource(R.string.page_editor_apply_changes),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (canApply) Color.White else ext.textSecondary
                )
            }
        }

        // Interactive Page Canvas Area (with 2-Finger Pinch-to-Zoom & Pan)
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clipToBounds(),
            contentAlignment = Alignment.Center
        ) {
            val pageData = renderedPage
            val bmp = pageData?.bitmap
            when {
                isLoading -> {
                    CircularProgressIndicator(
                        color = PdfStudioColors.AccentCrimson,
                        strokeWidth = 3.dp
                    )
                }
                pageData == null || bmp == null || bmp.isRecycled -> {
                    Text(
                        text = stringResource(R.string.editor_render_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textSecondary
                    )
                }
                else -> {
                    val density = LocalDensity.current
                    val viewportW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                    val viewportH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

                    val bmpAspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                    val containerAspect = maxWidth.value / maxHeight.value.coerceAtLeast(1f)
                    val fittedW = if (bmpAspect > containerAspect) maxWidth else maxHeight * bmpAspect
                    val fittedH = if (bmpAspect > containerAspect) maxWidth / bmpAspect else maxHeight

                    val pageW = with(density) { fittedW.toPx() }.coerceAtLeast(1f)
                    val pageH = with(density) { fittedH.toPx() }.coerceAtLeast(1f)
                    val pdfWidthPt = pageData.pdfWidthPt.toFloat().coerceAtLeast(1f)

                    // Live state refs for pointerInput so gestures never restart on state change
                    val currentTool by rememberUpdatedState(activeTool)
                    val currentAnnotations by rememberUpdatedState(annotations)
                    val currentDrawSwatch by rememberUpdatedState(drawSwatch)
                    val currentStrokeWidthRef by rememberUpdatedState(strokeWidthRef)
                    val currentWhiteoutMode by rememberUpdatedState(whiteoutMode)
                    val currentWhiteoutAutoBg by rememberUpdatedState(whiteoutAutoMatchBg)
                    val currentSelectedTextBoxId by rememberUpdatedState(selectedTextBoxId)
                    val currentZoom by rememberUpdatedState(zoomScale)
                    val currentPan by rememberUpdatedState(panOffset)
                    val currentBmp by rememberUpdatedState(bmp)

                    fun viewportToNormalized(viewPos: Offset): NormalizedPoint {
                        val cx = viewportW / 2f
                        val cy = viewportH / 2f
                        val scale = currentZoom.coerceAtLeast(1f)
                        val localX = (viewPos.x - cx - currentPan.x) / scale + pageW / 2f
                        val localY = (viewPos.y - cy - currentPan.y) / scale + pageH / 2f
                        return NormalizedPoint(
                            x = localX / pageW,
                            y = localY / pageH
                        )
                    }

                    fun clampPan(rawPan: Offset, scale: Float): Offset {
                        if (scale <= 1.005f) return Offset.Zero
                        val maxX = max(0f, (pageW * scale - viewportW) / 2f) + pageW * 0.14f
                        val maxY = max(0f, (pageH * scale - viewportH) / 2f) + pageH * 0.14f
                        return Offset(
                            x = rawPan.x.coerceIn(-maxX, maxX),
                            y = rawPan.y.coerceIn(-maxY, maxY)
                        )
                    }

                    // Stationary full-viewport gesture layer: maps viewport touches -> exact normalized
                    // page coordinates at any zoom/pan level without coordinate drift.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(pageW, pageH, viewportW, viewportH, pdfWidthPt) {
                                val slopPx = viewConfiguration.touchSlop
                                val densityPx = density.density
                                awaitEachGesture {
                                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                                    val downPos = firstDown.position
                                    val downNorm = viewportToNormalized(downPos)
                                    val tool = currentTool
                                    val isCurrentTextTool =
                                        tool == PageEditorTool.TEXT_EDIT || tool == PageEditorTool.ADD_TEXT

                                    var mode = CanvasGestureMode.NONE
                                    var movedBeyondSlop = false
                                    var targetTextBox: PageAnnotation.TextBox? = null
                                    var wasAlreadySelected = false
                                    var grabOffsetNormX = 0f
                                    var grabOffsetNormY = 0f
                                    var resizeStartDiag = 1f
                                    var resizeStartLeft = 0f
                                    var resizeStartTop = 0f
                                    var resizeStartFontPt = 16f

                                    val onPageWithSlop = downNorm.x in -0.05f..1.05f && downNorm.y in -0.05f..1.05f
                                    val strictlyOnPage = downNorm.x in 0f..1f && downNorm.y in 0f..1f

                                    if (onPageWithSlop) {
                                        if (isCurrentTextTool) {
                                            val selBox = currentAnnotations
                                                .filterIsInstance<PageAnnotation.TextBox>()
                                                .firstOrNull { it.id == currentSelectedTextBoxId }

                                            val handleRadius = (26f * densityPx) / currentZoom.coerceAtLeast(1f)
                                            if (selBox != null && pageEditorEngine.isHitResizeHandle(
                                                    textBox = selBox,
                                                    nx = downNorm.x,
                                                    ny = downNorm.y,
                                                    canvasWidth = pageW,
                                                    canvasHeight = pageH,
                                                    pdfPageWidthPt = pdfWidthPt,
                                                    handleHitRadiusPx = handleRadius
                                                )
                                            ) {
                                                mode = CanvasGestureMode.RESIZE_TEXT
                                                targetTextBox = selBox
                                                val startRect = pageEditorEngine.measureTextBoxRect(
                                                    selBox, pageW, pageH, pdfWidthPt
                                                )
                                                resizeStartLeft = startRect.left
                                                resizeStartTop = startRect.top
                                                resizeStartDiag = hypot(startRect.width(), startRect.height())
                                                    .coerceAtLeast(12f)
                                                resizeStartFontPt = selBox.fontSizePt
                                                draggingTextBox = selBox
                                            } else {
                                                val hitSlop = (16f * densityPx) / currentZoom.coerceAtLeast(1f)
                                                val hit = pageEditorEngine.findHitTextBox(
                                                    annotations = currentAnnotations,
                                                    nx = downNorm.x,
                                                    ny = downNorm.y,
                                                    canvasWidth = pageW,
                                                    canvasHeight = pageH,
                                                    pdfPageWidthPt = pdfWidthPt,
                                                    extraHitSlopPx = hitSlop
                                                )
                                                if (hit != null) {
                                                    mode = CanvasGestureMode.DRAG_OR_TAP_TEXT
                                                    targetTextBox = hit
                                                    wasAlreadySelected = hit.id == currentSelectedTextBoxId
                                                    selectedTextBoxId = hit.id
                                                    syncTypographyFromBox(hit)
                                                    grabOffsetNormX = downNorm.x - hit.x
                                                    grabOffsetNormY = downNorm.y - hit.y
                                                } else if (strictlyOnPage) {
                                                    mode = CanvasGestureMode.TAP_NEW_TEXT
                                                }
                                            }
                                        } else if (strictlyOnPage) {
                                            selectedTextBoxId = null
                                            val clamped = NormalizedPoint(
                                                x = downNorm.x.coerceIn(0f, 1f),
                                                y = downNorm.y.coerceIn(0f, 1f)
                                            )
                                            if (tool == PageEditorTool.WHITEOUT) {
                                                val bgArgb = if (currentWhiteoutAutoBg) {
                                                    pageEditorEngine.sampleBackgroundColor(
                                                        bitmap = currentBmp,
                                                        normX = clamped.x,
                                                        normY = clamped.y
                                                    )
                                                } else {
                                                    android.graphics.Color.WHITE
                                                }
                                                liveWhiteoutBgArgb = bgArgb or (0xFF shl 24)
                                                if (currentWhiteoutMode == WhiteoutShapeMode.BRUSH) {
                                                    mode = CanvasGestureMode.DRAW_WHITEOUT_BRUSH
                                                    activeWhiteoutPoints = listOf(clamped)
                                                } else {
                                                    mode = CanvasGestureMode.DRAW_WHITEOUT_RECT
                                                    whiteoutStart = clamped
                                                    whiteoutEnd = clamped
                                                }
                                            } else {
                                                mode = CanvasGestureMode.DRAW_STROKE
                                                activeStrokePoints = listOf(clamped)
                                            }
                                        }
                                    }

                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val pressed = event.changes.filter { it.pressed }

                                        if (pressed.isEmpty()) {
                                            // Pointer gesture completed — commit final action if single-finger
                                            when (mode) {
                                                CanvasGestureMode.DRAW_STROKE -> {
                                                    if (activeStrokePoints.isNotEmpty()) {
                                                        val stroke = PageAnnotation.Stroke(
                                                            points = activeStrokePoints,
                                                            colorArgb = currentDrawSwatch.argb,
                                                            widthRef = currentStrokeWidthRef,
                                                            isHighlighter = tool == PageEditorTool.HIGHLIGHTER
                                                        )
                                                        commitAnnotations(currentAnnotations + stroke)
                                                        activeStrokePoints = emptyList()
                                                    }
                                                }
                                                CanvasGestureMode.DRAW_WHITEOUT_RECT -> {
                                                    val s = whiteoutStart
                                                    val e = whiteoutEnd
                                                    if (s != null && e != null) {
                                                        val bounds = normalizeWhiteoutRect(s, e, currentStrokeWidthRef)
                                                        val midX = (bounds[0] + bounds[2]) / 2f
                                                        val midY = (bounds[1] + bounds[3]) / 2f
                                                        val bgArgb = if (currentWhiteoutAutoBg) {
                                                            pageEditorEngine.sampleBackgroundColor(
                                                                bitmap = currentBmp,
                                                                normX = midX,
                                                                normY = midY
                                                            )
                                                        } else {
                                                            android.graphics.Color.WHITE
                                                        }
                                                        val rect = PageAnnotation.WhiteoutRect(
                                                            left = bounds[0],
                                                            top = bounds[1],
                                                            right = bounds[2],
                                                            bottom = bounds[3],
                                                            backgroundColorArgb = bgArgb or (0xFF shl 24)
                                                        )
                                                        commitAnnotations(currentAnnotations + rect)
                                                    }
                                                    whiteoutStart = null
                                                    whiteoutEnd = null
                                                }
                                                CanvasGestureMode.DRAW_WHITEOUT_BRUSH -> {
                                                    if (activeWhiteoutPoints.isNotEmpty()) {
                                                        val maskStroke = PageAnnotation.WhiteoutStroke(
                                                            points = activeWhiteoutPoints,
                                                            widthRef = currentStrokeWidthRef,
                                                            backgroundColorArgb = liveWhiteoutBgArgb or (0xFF shl 24)
                                                        )
                                                        commitAnnotations(currentAnnotations + maskStroke)
                                                        activeWhiteoutPoints = emptyList()
                                                    }
                                                }
                                                CanvasGestureMode.DRAG_OR_TAP_TEXT -> {
                                                    val movedBox = draggingTextBox
                                                    val origBox = targetTextBox
                                                    if (movedBox != null) {
                                                        val finalized = if (movedBox.hasWhiteoutBackground) {
                                                            movedBox.copy(
                                                                backgroundColorArgb = pageEditorEngine.sampleBackgroundColor(
                                                                    currentBmp, movedBox.x, movedBox.y
                                                                )
                                                            )
                                                        } else {
                                                            movedBox
                                                        }
                                                        commitAnnotations(
                                                            currentAnnotations.map { ann ->
                                                                if (ann.id == finalized.id) finalized else ann
                                                            }
                                                        )
                                                        draggingTextBox = null
                                                    } else if (origBox != null && wasAlreadySelected && !movedBeyondSlop) {
                                                        pendingTextDialog = PendingTextDialog(
                                                            normalizedX = origBox.x,
                                                            normalizedY = origBox.y,
                                                            isTextEdit = origBox.hasWhiteoutBackground,
                                                            editingId = origBox.id,
                                                            initialText = origBox.text
                                                        )
                                                    }
                                                }
                                                CanvasGestureMode.RESIZE_TEXT -> {
                                                    val resized = draggingTextBox
                                                    if (resized != null) {
                                                        commitAnnotations(
                                                            currentAnnotations.map { ann ->
                                                                if (ann.id == resized.id) resized else ann
                                                            }
                                                        )
                                                        textSizePt = resized.fontSizePt.roundToInt().toFloat()
                                                        draggingTextBox = null
                                                    }
                                                }
                                                CanvasGestureMode.TAP_NEW_TEXT -> {
                                                    if (!movedBeyondSlop && strictlyOnPage) {
                                                        pendingTextDialog = PendingTextDialog(
                                                            normalizedX = downNorm.x.coerceIn(0.01f, 0.94f),
                                                            normalizedY = downNorm.y.coerceIn(0.01f, 0.94f),
                                                            isTextEdit = tool == PageEditorTool.TEXT_EDIT
                                                        )
                                                    }
                                                }
                                                CanvasGestureMode.TRANSFORM, CanvasGestureMode.NONE -> Unit
                                            }
                                            break
                                        }

                                        // 2+ fingers: switch immediately into pinch-to-zoom & 2-finger pan
                                        if (pressed.size >= 2) {
                                            if (mode != CanvasGestureMode.TRANSFORM) {
                                                mode = CanvasGestureMode.TRANSFORM
                                                clearActiveGestures()
                                            }

                                            val zoomChange = event.calculateZoom()
                                            val panChange = event.calculatePan()
                                            val centroid = event.calculateCentroid(useCurrent = false)

                                            if (zoomChange != 1f || panChange != Offset.Zero) {
                                                val oldScale = currentZoom
                                                val newScale = (oldScale * zoomChange).coerceIn(1f, 5f)
                                                val scaleRatio = newScale / oldScale
                                                val center = Offset(viewportW / 2f, viewportH / 2f)
                                                val oldPan = currentPan
                                                val rawPan = oldPan + panChange +
                                                    (centroid - center - oldPan) * (1f - scaleRatio)
                                                val clamped = clampPan(rawPan, newScale)

                                                zoomScale = if (newScale <= 1.005f) 1f else newScale
                                                panOffset = if (newScale <= 1.005f) Offset.Zero else clamped
                                            }

                                            event.changes.forEach { it.consume() }
                                            continue
                                        }

                                        // Once in 2-finger TRANSFORM mode, ignore remaining single finger until full release
                                        if (mode == CanvasGestureMode.TRANSFORM) {
                                            event.changes.forEach { it.consume() }
                                            continue
                                        }

                                        // Single-finger active drag/move
                                        val change = pressed[0]
                                        if (!movedBeyondSlop &&
                                            (change.position - downPos).getDistance() > slopPx * 0.45f
                                        ) {
                                            movedBeyondSlop = true
                                        }
                                        val norm = viewportToNormalized(change.position)

                                        when (mode) {
                                            CanvasGestureMode.DRAW_STROKE -> {
                                                change.consume()
                                                val pt = NormalizedPoint(
                                                    x = norm.x.coerceIn(0f, 1f),
                                                    y = norm.y.coerceIn(0f, 1f)
                                                )
                                                activeStrokePoints = activeStrokePoints + pt
                                            }
                                            CanvasGestureMode.DRAW_WHITEOUT_RECT -> {
                                                change.consume()
                                                whiteoutEnd = NormalizedPoint(
                                                    x = norm.x.coerceIn(0f, 1f),
                                                    y = norm.y.coerceIn(0f, 1f)
                                                )
                                            }
                                            CanvasGestureMode.DRAW_WHITEOUT_BRUSH -> {
                                                change.consume()
                                                val pt = NormalizedPoint(
                                                    x = norm.x.coerceIn(0f, 1f),
                                                    y = norm.y.coerceIn(0f, 1f)
                                                )
                                                activeWhiteoutPoints = activeWhiteoutPoints + pt
                                            }
                                            CanvasGestureMode.DRAG_OR_TAP_TEXT -> {
                                                val box = targetTextBox
                                                if (box != null && movedBeyondSlop) {
                                                    change.consume()
                                                    val nx = (norm.x - grabOffsetNormX).coerceIn(0.01f, 0.95f)
                                                    val ny = (norm.y - grabOffsetNormY).coerceIn(0.01f, 0.95f)
                                                    draggingTextBox = box.copy(x = nx, y = ny)
                                                }
                                            }
                                            CanvasGestureMode.RESIZE_TEXT -> {
                                                val box = targetTextBox
                                                if (box != null) {
                                                    change.consume()
                                                    val curW = (norm.x * pageW - resizeStartLeft).coerceAtLeast(12f)
                                                    val curH = (norm.y * pageH - resizeStartTop).coerceAtLeast(12f)
                                                    val curDiag = hypot(curW, curH)
                                                    val nextPt = (resizeStartFontPt * (curDiag / resizeStartDiag))
                                                        .coerceIn(8f, 72f)
                                                    draggingTextBox = box.copy(fontSizePt = nextPt)
                                                    textSizePt = nextPt.roundToInt().toFloat()
                                                }
                                            }
                                            CanvasGestureMode.TAP_NEW_TEXT,
                                            CanvasGestureMode.TRANSFORM,
                                            CanvasGestureMode.NONE -> Unit
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        // Zoomable & pannable PDF page container
                        Box(
                            modifier = Modifier
                                .size(width = fittedW, height = fittedH)
                                .graphicsLayer {
                                    scaleX = zoomScale
                                    scaleY = zoomScale
                                    translationX = panOffset.x
                                    translationY = panOffset.y
                                }
                                .shadow(10.dp, RoundedCornerShape(6.dp))
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White)
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = stringResource(R.string.page_preview_cd),
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize()
                            )

                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val activeDragBox = draggingTextBox
                                val invZoom = 1f / zoomScale.coerceAtLeast(1f)
                                val resolvedAnnotations = buildList {
                                    for (ann in annotations) {
                                        if (activeDragBox != null && ann.id == activeDragBox.id) {
                                            add(activeDragBox)
                                        } else {
                                            add(ann)
                                        }
                                    }
                                    if (activeWhiteoutPoints.isNotEmpty()) {
                                        add(
                                            PageAnnotation.WhiteoutStroke(
                                                points = activeWhiteoutPoints,
                                                widthRef = strokeWidthRef,
                                                backgroundColorArgb = liveWhiteoutBgArgb or (0xFF shl 24)
                                            )
                                        )
                                    }
                                    if (activeStrokePoints.isNotEmpty()) {
                                        add(
                                            PageAnnotation.Stroke(
                                                points = activeStrokePoints,
                                                colorArgb = drawSwatch.argb,
                                                widthRef = strokeWidthRef,
                                                isHighlighter = activeTool == PageEditorTool.HIGHLIGHTER
                                            )
                                        )
                                    }
                                }

                                // STRICT LAYER Z-INDEX ORDER (matching PdfDocument flattening 1:1):
                                // Layer 1: Base PDF page bitmap (Image underneath this Canvas)
                                // Layer 2: Whiteout masks (rectangles & strokes + live drag rect) — FIRST
                                for (ann in resolvedAnnotations) {
                                    when (ann) {
                                        is PageAnnotation.WhiteoutRect -> {
                                            val left = ann.left * size.width
                                            val top = ann.top * size.height
                                            val rectW = (ann.right - ann.left) * size.width
                                            val rectH = (ann.bottom - ann.top) * size.height
                                            drawRect(
                                                color = Color(ann.backgroundColorArgb or (0xFF shl 24)),
                                                topLeft = Offset(left, top),
                                                size = Size(rectW, rectH)
                                            )
                                        }
                                        is PageAnnotation.WhiteoutStroke -> {
                                            drawIntoCanvas { canvas ->
                                                pageEditorEngine.drawSingleAnnotation(
                                                    canvas = canvas.nativeCanvas,
                                                    width = size.width,
                                                    height = size.height,
                                                    annotation = ann,
                                                    pdfPageWidthPt = pdfWidthPt
                                                )
                                            }
                                        }
                                        else -> Unit
                                    }
                                }

                                val ws = whiteoutStart
                                val we = whiteoutEnd
                                val liveWhiteoutBounds = if (ws != null && we != null) {
                                    normalizeWhiteoutRect(ws, we, strokeWidthRef)
                                } else null

                                if (liveWhiteoutBounds != null) {
                                    val left = liveWhiteoutBounds[0] * size.width
                                    val top = liveWhiteoutBounds[1] * size.height
                                    val rectW = (liveWhiteoutBounds[2] - liveWhiteoutBounds[0]) * size.width
                                    val rectH = (liveWhiteoutBounds[3] - liveWhiteoutBounds[1]) * size.height
                                    drawRect(
                                        color = Color(liveWhiteoutBgArgb or (0xFF shl 24)),
                                        topLeft = Offset(left, top),
                                        size = Size(rectW, rectH)
                                    )
                                }

                                // Layer 3: Pen & Highlighter strokes — SECOND
                                for (ann in resolvedAnnotations) {
                                    if (ann is PageAnnotation.Stroke) {
                                        drawIntoCanvas { canvas ->
                                            pageEditorEngine.drawSingleAnnotation(
                                                canvas = canvas.nativeCanvas,
                                                width = size.width,
                                                height = size.height,
                                                annotation = ann,
                                                pdfPageWidthPt = pdfWidthPt
                                            )
                                        }
                                    }
                                }

                                // Layer 4: Text Edit & Add Text boxes — LAST (highest Z-index, ALWAYS on top of Whiteout)
                                for (ann in resolvedAnnotations) {
                                    if (ann !is PageAnnotation.TextBox || ann.text.isEmpty()) continue
                                    val textSizePx = pageEditorEngine.resolveTextSizePx(
                                        fontSizePt = ann.fontSizePt,
                                        targetCanvasWidth = size.width,
                                        pdfPageWidthPt = pdfWidthPt
                                    )
                                    if (ann.hasWhiteoutBackground) {
                                        val maskRect = pageEditorEngine.measureTextBoxRect(
                                            annotation = ann,
                                            canvasWidth = size.width,
                                            canvasHeight = size.height,
                                            pdfPageWidthPt = pdfWidthPt
                                        )
                                        drawRect(
                                            color = Color(ann.backgroundColorArgb or (0xFF shl 24)),
                                            topLeft = Offset(maskRect.left, maskRect.top),
                                            size = Size(maskRect.width(), maskRect.height())
                                        )
                                    }
                                    val composeFamily = resolveComposeFontFamily(
                                        builtIn = ann.fontFamily,
                                        customPath = ann.customFontPath
                                    )
                                    val layout = textMeasurer.measure(
                                        text = ann.text,
                                        style = TextStyle(
                                            color = Color(ann.colorArgb),
                                            fontFamily = composeFamily,
                                            fontSize = textSizePx.toSp(),
                                            fontWeight = if (ann.isBold) FontWeight.Bold else FontWeight.Normal,
                                            fontStyle = if (ann.isItalic) FontStyle.Italic else FontStyle.Normal,
                                            lineHeight = (textSizePx * 1.18f).toSp(),
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        )
                                    )
                                    drawText(
                                        textLayoutResult = layout,
                                        topLeft = Offset(ann.x * size.width, ann.y * size.height)
                                    )
                                }

                                // Layer 5 (interactive UI overlays only, never flattened):
                                // Bounding box borders & corner handle for placed text boxes
                                val accentBlue = Color(0xFF2563EB)
                                val subtleSlate = Color(0xFF64748B).copy(alpha = 0.55f)

                                for (ann in resolvedAnnotations) {
                                    if (ann !is PageAnnotation.TextBox) continue
                                    val isSelected = ann.id == selectedTextBoxId
                                    if (!isSelected && !isTextTool) continue

                                    val rect = pageEditorEngine.measureTextBoxRect(
                                        annotation = ann,
                                        canvasWidth = size.width,
                                        canvasHeight = size.height,
                                        pdfPageWidthPt = pdfWidthPt
                                    )

                                    if (isSelected) {
                                        drawRect(
                                            color = accentBlue,
                                            topLeft = Offset(rect.left, rect.top),
                                            size = Size(rect.width(), rect.height()),
                                            style = Stroke(width = 2.dp.toPx() * invZoom)
                                        )
                                        val smallDotR = 3.2.dp.toPx() * invZoom
                                        listOf(
                                            Offset(rect.left, rect.top),
                                            Offset(rect.right, rect.top),
                                            Offset(rect.left, rect.bottom)
                                        ).forEach { corner ->
                                            drawCircle(color = Color.White, radius = smallDotR, center = corner)
                                            drawCircle(
                                                color = accentBlue,
                                                radius = smallDotR,
                                                center = corner,
                                                style = Stroke(width = 1.5.dp.toPx() * invZoom)
                                            )
                                        }
                                        val handleCenter = Offset(rect.right, rect.bottom)
                                        val handleR = 6.8.dp.toPx() * invZoom
                                        drawCircle(color = Color.White, radius = handleR, center = handleCenter)
                                        drawCircle(
                                            color = accentBlue,
                                            radius = handleR,
                                            center = handleCenter,
                                            style = Stroke(width = 2.2.dp.toPx() * invZoom)
                                        )
                                    } else {
                                        drawRect(
                                            color = subtleSlate,
                                            topLeft = Offset(rect.left, rect.top),
                                            size = Size(rect.width(), rect.height()),
                                            style = Stroke(
                                                width = 1.2.dp.toPx() * invZoom,
                                                pathEffect = PathEffect.dashPathEffect(
                                                    floatArrayOf(8f * invZoom, 6f * invZoom),
                                                    0f
                                                )
                                            )
                                        )
                                    }
                                }

                                // Dashed outline guide while dragging a Whiteout rectangle
                                if (liveWhiteoutBounds != null) {
                                    val left = liveWhiteoutBounds[0] * size.width
                                    val top = liveWhiteoutBounds[1] * size.height
                                    val rectW = (liveWhiteoutBounds[2] - liveWhiteoutBounds[0]) * size.width
                                    val rectH = (liveWhiteoutBounds[3] - liveWhiteoutBounds[1]) * size.height
                                    drawRect(
                                        color = Color(0xFF64748B),
                                        topLeft = Offset(left, top),
                                        size = Size(rectW, rectH),
                                        style = Stroke(
                                            width = 1.8.dp.toPx() * invZoom,
                                            pathEffect = PathEffect.dashPathEffect(
                                                floatArrayOf(10f * invZoom, 8f * invZoom),
                                                0f
                                            )
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Editor Controls
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = ext.cardSurface,
            border = BorderStroke(1.dp, ext.subtleBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Contextual tool hint
                Text(
                    text = when (activeTool) {
                        PageEditorTool.TEXT_EDIT -> stringResource(R.string.editor_tap_hint_text_edit)
                        PageEditorTool.WHITEOUT -> stringResource(R.string.editor_tap_hint_whiteout)
                        PageEditorTool.PEN -> stringResource(R.string.editor_tap_hint_pen)
                        PageEditorTool.HIGHLIGHTER -> stringResource(R.string.editor_tap_hint_highlighter)
                        PageEditorTool.ADD_TEXT -> stringResource(R.string.editor_tap_hint_add_text)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (isTextTool) {
                    // Compact Typography Bar (Font Family Dropdown incl. Custom Fonts, 8pt-72pt Stepper/Dropdown, Bold/Italic)
                    val activeCustomFont = remember(customFonts, selectedCustomFontPath) {
                        customFonts.firstOrNull { it.filePath == selectedCustomFontPath }
                    }
                    val activeFontLabel = activeCustomFont?.displayName ?: when (textFontFamily) {
                        EditorFontFamily.SANS_SERIF -> stringResource(R.string.editor_font_sans)
                        EditorFontFamily.SERIF -> stringResource(R.string.editor_font_serif)
                        EditorFontFamily.MONOSPACE -> stringResource(R.string.editor_font_mono)
                    }
                    val activeComposeFamily = resolveComposeFontFamily(textFontFamily, selectedCustomFontPath)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Font Family Dropdown (Built-in + Imported Custom Fonts)
                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        PdfStudioColors.AccentCrimson.copy(alpha = if (ext.isDark) 0.18f else 0.10f)
                                    )
                                    .border(
                                        1.dp,
                                        PdfStudioColors.AccentCrimson.copy(alpha = 0.55f),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { showFontDropdown = true }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = activeFontLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = activeComposeFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    ),
                                    color = ext.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = ext.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = showFontDropdown,
                                onDismissRequest = { showFontDropdown = false }
                            ) {
                                val builtIns = listOf(
                                    Triple(EditorFontFamily.SANS_SERIF, R.string.editor_font_sans, FontFamily.SansSerif),
                                    Triple(EditorFontFamily.SERIF, R.string.editor_font_serif, FontFamily.Serif),
                                    Triple(EditorFontFamily.MONOSPACE, R.string.editor_font_mono, FontFamily.Monospace)
                                )
                                builtIns.forEach { (familyEnum, labelRes, preview) ->
                                    val isCurrent = selectedCustomFontPath == null && textFontFamily == familyEnum
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = stringResource(labelRes),
                                                fontFamily = preview,
                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isCurrent) PdfStudioColors.AccentCrimson else ext.textPrimary
                                            )
                                        },
                                        onClick = {
                                            textFontFamily = familyEnum
                                            selectedCustomFontPath = null
                                            updateSelectedTextBox {
                                                it.copy(fontFamily = familyEnum, customFontPath = null)
                                            }
                                            showFontDropdown = false
                                        }
                                    )
                                }

                                if (customFonts.isNotEmpty()) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 4.dp),
                                        color = ext.subtleBorder
                                    )
                                    customFonts.forEach { customFont ->
                                        val isCurrent = selectedCustomFontPath == customFont.filePath
                                        val customPreview = customComposeFonts[customFont.filePath] ?: FontFamily.SansSerif
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = customFont.displayName,
                                                    fontFamily = customPreview,
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isCurrent) PdfStudioColors.AccentCrimson else ext.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            onClick = {
                                                selectedCustomFontPath = customFont.filePath
                                                updateSelectedTextBox {
                                                    it.copy(customFontPath = customFont.filePath)
                                                }
                                                showFontDropdown = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .height(22.dp)
                                .width(1.dp)
                                .background(ext.subtleBorder)
                        )

                        // Font Size Stepper + Preset Dropdown (8pt to 72pt)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(ext.elevatedSurface)
                                .border(1.dp, ext.subtleBorder, RoundedCornerShape(10.dp)),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clickable(enabled = textSizePt > 8f) {
                                        stepTextSize(if (textSizePt <= 12f) -1f else -2f)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Remove,
                                    contentDescription = stringResource(R.string.editor_decrease_size),
                                    tint = if (textSizePt > 8f) ext.textPrimary else ext.textSecondary.copy(alpha = 0.35f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            Box {
                                Row(
                                    modifier = Modifier
                                        .clickable { showSizeDropdown = true }
                                        .padding(horizontal = 6.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${textSizePt.roundToInt()}pt",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = ext.textPrimary
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = ext.textSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showSizeDropdown,
                                    onDismissRequest = { showSizeDropdown = false }
                                ) {
                                    FontSizePresets.forEach { preset ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "${preset}pt",
                                                    fontWeight = if (textSizePt.roundToInt() == preset) {
                                                        FontWeight.Bold
                                                    } else {
                                                        FontWeight.Normal
                                                    }
                                                )
                                            },
                                            onClick = {
                                                setTextSize(preset.toFloat())
                                                showSizeDropdown = false
                                            }
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clickable(enabled = textSizePt < 72f) {
                                        stepTextSize(if (textSizePt < 12f) 1f else 2f)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.editor_increase_size),
                                    tint = if (textSizePt < 72f) ext.textPrimary else ext.textSecondary.copy(alpha = 0.35f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .height(22.dp)
                                .width(1.dp)
                                .background(ext.subtleBorder)
                        )

                        // Bold & Italic Style Toggles
                        StyleToggleChip(
                            icon = Icons.Rounded.FormatBold,
                            contentDesc = stringResource(R.string.editor_style_bold),
                            selected = textIsBold,
                            onClick = {
                                val next = !textIsBold
                                textIsBold = next
                                updateSelectedTextBox { it.copy(isBold = next) }
                            }
                        )
                        StyleToggleChip(
                            icon = Icons.Rounded.FormatItalic,
                            contentDesc = stringResource(R.string.editor_style_italic),
                            selected = textIsItalic,
                            onClick = {
                                val next = !textIsItalic
                                textIsItalic = next
                                updateSelectedTextBox { it.copy(isItalic = next) }
                            }
                        )
                    }

                    // Text Color Swatches + Selected Box Quick Edit / Delete Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EditorSwatches.forEach { swatch ->
                                ColorSwatchDot(
                                    swatch = swatch,
                                    selected = textSwatch == swatch,
                                    onClick = {
                                        textSwatch = swatch
                                        updateSelectedTextBox { it.copy(colorArgb = swatch.argb) }
                                    }
                                )
                            }
                        }

                        if (selectedTextBox != null) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ext.elevatedSurface)
                                        .border(1.dp, ext.subtleBorder, RoundedCornerShape(8.dp))
                                        .clickable {
                                            pendingTextDialog = PendingTextDialog(
                                                normalizedX = selectedTextBox.x,
                                                normalizedY = selectedTextBox.y,
                                                isTextEdit = selectedTextBox.hasWhiteoutBackground,
                                                editingId = selectedTextBox.id,
                                                initialText = selectedTextBox.text
                                            )
                                        }
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.editor_edit_selected_text),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = ext.textPrimary
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(PdfStudioColors.AccentCrimson.copy(alpha = 0.14f))
                                        .clickable {
                                            commitAnnotations(annotations.filterNot { it.id == selectedTextBox.id })
                                            selectedTextBoxId = null
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.editor_delete_selected_text),
                                        tint = PdfStudioColors.AccentCrimson,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                } else if (activeTool == PageEditorTool.WHITEOUT) {
                    // Whiteout (Daksil) controls: Box / Brush mode + Auto Background / Pure White + Thickness
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WhiteoutOptionChip(
                            label = stringResource(R.string.editor_whiteout_box),
                            selected = whiteoutMode == WhiteoutShapeMode.BOX,
                            onClick = { whiteoutMode = WhiteoutShapeMode.BOX }
                        )
                        WhiteoutOptionChip(
                            label = stringResource(R.string.editor_whiteout_brush),
                            selected = whiteoutMode == WhiteoutShapeMode.BRUSH,
                            onClick = { whiteoutMode = WhiteoutShapeMode.BRUSH }
                        )
                        Box(
                            modifier = Modifier
                                .height(20.dp)
                                .width(1.dp)
                                .background(ext.subtleBorder)
                        )
                        WhiteoutOptionChip(
                            label = stringResource(R.string.editor_whiteout_auto_bg),
                            selected = whiteoutAutoMatchBg,
                            onClick = { whiteoutAutoMatchBg = true }
                        )
                        WhiteoutOptionChip(
                            label = stringResource(R.string.editor_whiteout_pure_white),
                            selected = !whiteoutAutoMatchBg,
                            onClick = { whiteoutAutoMatchBg = false }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.editor_stroke_width),
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.textSecondary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Slider(
                            value = strokeWidthRef,
                            onValueChange = { strokeWidthRef = it },
                            valueRange = 4f..32f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = PdfStudioColors.AccentCrimson,
                                activeTrackColor = PdfStudioColors.AccentCrimson,
                                inactiveTrackColor = ext.elevatedSurface
                            )
                        )
                    }
                } else {
                    // Drawing tools (Pen / Highlighter): Color swatch row + stroke width slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EditorSwatches.forEach { swatch ->
                            ColorSwatchDot(
                                swatch = swatch,
                                selected = drawSwatch == swatch,
                                onClick = { drawSwatch = swatch }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.editor_stroke_width),
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.textSecondary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Slider(
                            value = strokeWidthRef,
                            onValueChange = { strokeWidthRef = it },
                            valueRange = 2f..32f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = PdfStudioColors.AccentCrimson,
                                activeTrackColor = PdfStudioColors.AccentCrimson,
                                inactiveTrackColor = ext.elevatedSurface
                            )
                        )
                    }
                }

                // 5-Tool Selector Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EditorToolButton(
                        icon = Icons.Rounded.EditNote,
                        label = stringResource(R.string.editor_tool_text_edit),
                        selected = activeTool == PageEditorTool.TEXT_EDIT,
                        onClick = { activeTool = PageEditorTool.TEXT_EDIT },
                        modifier = Modifier.weight(1f)
                    )
                    EditorToolButton(
                        icon = Icons.Rounded.CleaningServices,
                        label = stringResource(R.string.editor_tool_whiteout),
                        selected = activeTool == PageEditorTool.WHITEOUT,
                        onClick = {
                            activeTool = PageEditorTool.WHITEOUT
                            selectedTextBoxId = null
                        },
                        modifier = Modifier.weight(1f)
                    )
                    EditorToolButton(
                        icon = Icons.Rounded.Edit,
                        label = stringResource(R.string.editor_tool_pen),
                        selected = activeTool == PageEditorTool.PEN,
                        onClick = {
                            activeTool = PageEditorTool.PEN
                            selectedTextBoxId = null
                        },
                        modifier = Modifier.weight(1f)
                    )
                    EditorToolButton(
                        icon = Icons.Rounded.Brush,
                        label = stringResource(R.string.editor_tool_highlighter),
                        selected = activeTool == PageEditorTool.HIGHLIGHTER,
                        onClick = {
                            activeTool = PageEditorTool.HIGHLIGHTER
                            selectedTextBoxId = null
                        },
                        modifier = Modifier.weight(1f)
                    )
                    EditorToolButton(
                        icon = Icons.Rounded.Title,
                        label = stringResource(R.string.editor_tool_add_text),
                        selected = activeTool == PageEditorTool.ADD_TEXT,
                        onClick = { activeTool = PageEditorTool.ADD_TEXT },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    pendingTextDialog?.let { dialog ->
        var textValue by remember(dialog) { mutableStateOf(dialog.initialText) }
        AlertDialog(
            onDismissRequest = { pendingTextDialog = null },
            containerColor = ext.cardSurface,
            titleContentColor = ext.textPrimary,
            textContentColor = ext.textSecondary,
            title = {
                Text(
                    text = stringResource(
                        if (dialog.isTextEdit) R.string.editor_dialog_text_edit_title
                        else R.string.editor_dialog_add_text_title
                    ),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = textValue,
                        onValueChange = { textValue = it },
                        placeholder = { Text(stringResource(R.string.editor_dialog_text_placeholder)) },
                        minLines = 2,
                        maxLines = 5,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = resolveComposeFontFamily(textFontFamily, selectedCustomFontPath),
                            fontWeight = if (textIsBold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (textIsItalic) FontStyle.Italic else FontStyle.Normal
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PdfStudioColors.AccentCrimson,
                            unfocusedBorderColor = ext.subtleBorder
                        )
                    )
                    if (dialog.isTextEdit) {
                        Text(
                            text = stringResource(R.string.editor_dialog_text_edit_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = textValue.trim()
                        if (cleaned.isNotEmpty()) {
                            if (dialog.editingId != null) {
                                val updated = annotations.map { ann ->
                                    if (ann is PageAnnotation.TextBox && ann.id == dialog.editingId) {
                                        ann.copy(
                                            text = cleaned,
                                            colorArgb = textSwatch.argb,
                                            fontSizePt = textSizePt,
                                            fontFamily = textFontFamily,
                                            customFontPath = selectedCustomFontPath,
                                            isBold = textIsBold,
                                            isItalic = textIsItalic
                                        )
                                    } else {
                                        ann
                                    }
                                }
                                commitAnnotations(updated)
                                selectedTextBoxId = dialog.editingId
                            } else {
                                val bgColor = if (dialog.isTextEdit) {
                                    pageEditorEngine.sampleBackgroundColor(
                                        bitmap = renderedPage?.bitmap,
                                        normX = dialog.normalizedX,
                                        normY = dialog.normalizedY
                                    )
                                } else {
                                    android.graphics.Color.WHITE
                                }
                                val created = PageAnnotation.TextBox(
                                    x = dialog.normalizedX,
                                    y = dialog.normalizedY,
                                    text = cleaned,
                                    colorArgb = textSwatch.argb,
                                    fontSizePt = textSizePt,
                                    fontFamily = textFontFamily,
                                    customFontPath = selectedCustomFontPath,
                                    isBold = textIsBold,
                                    isItalic = textIsItalic,
                                    hasWhiteoutBackground = dialog.isTextEdit,
                                    backgroundColorArgb = bgColor
                                )
                                commitAnnotations(annotations + created)
                                selectedTextBoxId = created.id
                            }
                        } else if (dialog.editingId != null) {
                            commitAnnotations(annotations.filterNot { it.id == dialog.editingId })
                            if (selectedTextBoxId == dialog.editingId) selectedTextBoxId = null
                        }
                        pendingTextDialog = null
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_apply),
                        color = PdfStudioColors.AccentCrimson
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingTextDialog = null }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = ext.textSecondary
                    )
                }
            }
        )
    }
}

@Composable
private fun WhiteoutOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    val bg = if (selected) {
        PdfStudioColors.AccentCrimson.copy(alpha = if (ext.isDark) 0.24f else 0.14f)
    } else {
        ext.elevatedSurface
    }
    val borderColor = if (selected) PdfStudioColors.AccentCrimson.copy(alpha = 0.7f) else ext.subtleBorder
    val textColor = if (selected) PdfStudioColors.AccentCrimson else ext.textPrimary

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
private fun StyleToggleChip(
    icon: ImageVector,
    contentDesc: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    val bg = if (selected) {
        PdfStudioColors.AccentCrimson.copy(alpha = if (ext.isDark) 0.24f else 0.14f)
    } else {
        ext.elevatedSurface
    }
    val borderColor = if (selected) PdfStudioColors.AccentCrimson.copy(alpha = 0.7f) else ext.subtleBorder
    val tint = if (selected) PdfStudioColors.AccentCrimson else ext.textPrimary

    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun ColorSwatchDot(
    swatch: EditorColorSwatch,
    selected: Boolean,
    onClick: () -> Unit
) {
    val ext = PdfStudioThemeTokens.extended
    val desc = stringResource(swatch.labelRes)
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) PdfStudioColors.AccentCrimson else ext.subtleBorder,
                shape = CircleShape
            )
            .padding(3.dp)
            .clip(CircleShape)
            .background(swatch.color)
            .semantics { contentDescription = desc }
            .clickable(onClick = onClick)
    )
}

@Composable
private fun EditorToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PdfStudioThemeTokens.extended
    val bgColor = if (selected) {
        PdfStudioColors.AccentCrimson.copy(alpha = if (ext.isDark) 0.22f else 0.14f)
    } else {
        ext.elevatedSurface
    }
    val tint = if (selected) PdfStudioColors.AccentCrimson else ext.textSecondary

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
