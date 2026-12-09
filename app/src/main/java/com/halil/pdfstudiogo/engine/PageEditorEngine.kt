package com.halil.pdfstudiogo.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.exifinterface.media.ExifInterface
import com.halil.pdfstudiogo.model.EditablePage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class PageEditorTool {
    TEXT_EDIT,
    WHITEOUT,
    PEN,
    HIGHLIGHTER,
    ADD_TEXT
}

enum class EditorFontFamily {
    SANS_SERIF,
    SERIF,
    MONOSPACE
}

data class RenderedEditorPage(
    val bitmap: Bitmap,
    val pdfWidthPt: Int,
    val pdfHeightPt: Int
)

data class NormalizedPoint(
    val x: Float,
    val y: Float
)

sealed class PageAnnotation {
    abstract val id: String

    data class Stroke(
        override val id: String = UUID.randomUUID().toString(),
        val points: List<NormalizedPoint>,
        val colorArgb: Int,
        val widthRef: Float,
        val isHighlighter: Boolean
    ) : PageAnnotation()

    data class WhiteoutRect(
        override val id: String = UUID.randomUUID().toString(),
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val backgroundColorArgb: Int = Color.WHITE
    ) : PageAnnotation()

    data class WhiteoutStroke(
        override val id: String = UUID.randomUUID().toString(),
        val points: List<NormalizedPoint>,
        val widthRef: Float,
        val backgroundColorArgb: Int = Color.WHITE
    ) : PageAnnotation()

    data class TextBox(
        override val id: String = UUID.randomUUID().toString(),
        val x: Float,
        val y: Float,
        val text: String,
        val colorArgb: Int,
        val fontSizePt: Float = 16f,
        val fontFamily: EditorFontFamily = EditorFontFamily.SANS_SERIF,
        val customFontPath: String? = null,
        val isBold: Boolean = false,
        val isItalic: Boolean = false,
        val hasWhiteoutBackground: Boolean = false,
        val backgroundColorArgb: Int = Color.WHITE
    ) : PageAnnotation()
}

class PageEditorEngine {

    private val customTypefaceCache = ConcurrentHashMap<String, Typeface>()

    fun evictCachedFont(path: String) {
        customTypefaceCache.remove(path)
    }

    private fun loadCustomTypeface(fontPath: String): Typeface? {
        customTypefaceCache[fontPath]?.let { return it }
        val file = File(fontPath)
        if (!file.exists() || !file.isFile) return null
        val loaded = runCatching { Typeface.createFromFile(file) }.getOrNull() ?: return null
        customTypefaceCache[fontPath] = loaded
        return loaded
    }

    /**
     * Renders a single page from the document into an ARGB_8888 bitmap along with its true
     * 72-DPI PDF point dimensions for exact 1:1 coordinate and typography scaling.
     */
    suspend fun renderPageForEditing(
        sourcePdf: File,
        pages: List<EditablePage>,
        pagePosition: Int,
        maxDimensionPx: Int = 1800
    ): RenderedEditorPage? = withContext(Dispatchers.IO) {
        if (pagePosition !in pages.indices) return@withContext null
        val editable = pages[pagePosition]
        val normRot = ((editable.rotationDegrees % 360) + 360) % 360

        runCatching {
            ParcelFileDescriptor.open(sourcePdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    var defaultWidth = 595
                    var defaultHeight = 842
                    if (renderer.pageCount > 0) {
                        renderer.openPage(0).use { first ->
                            defaultWidth = first.width
                            defaultHeight = first.height
                        }
                    }

                    when {
                        editable.isBlank -> {
                            val (nw, nh) = resolveNeighborDimensions(
                                renderer = renderer,
                                pages = pages,
                                index = pagePosition,
                                defaultWidth = defaultWidth,
                                defaultHeight = defaultHeight
                            )
                            val swap = normRot == 90 || normRot == 270
                            val pageW = if (swap) nh else nw
                            val pageH = if (swap) nw else nh
                            val scale = maxDimensionPx.toFloat() / max(1, max(pageW, pageH)).toFloat()
                            val bmpW = max(1, (pageW * scale).roundToInt())
                            val bmpH = max(1, (pageH * scale).roundToInt())
                            val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888).apply {
                                eraseColor(Color.WHITE)
                            }
                            RenderedEditorPage(bmp, pageW, pageH)
                        }
                        editable.insertedImagePath != null -> {
                            val (outW, outH) = resolveNeighborDimensions(
                                renderer = renderer,
                                pages = pages,
                                index = pagePosition,
                                defaultWidth = defaultWidth,
                                defaultHeight = defaultHeight
                            )
                            val imgFile = File(editable.insertedImagePath)
                            val decoded = decodeOrientedBitmap(imgFile, maxDimensionPx) ?: return@use null
                            val rotated = rotateIfNeeded(decoded, normRot)
                            RenderedEditorPage(rotated, outW, outH)
                        }
                        editable.sourcePageIndex in 0 until renderer.pageCount -> {
                            renderer.openPage(editable.sourcePageIndex).use { srcPage ->
                                val swap = normRot == 90 || normRot == 270
                                val pdfW = if (swap) srcPage.height else srcPage.width
                                val pdfH = if (swap) srcPage.width else srcPage.height
                                val scale = maxDimensionPx.toFloat() /
                                    max(1, max(srcPage.width, srcPage.height)).toFloat()
                                val bmpW = max(1, (srcPage.width * scale).roundToInt())
                                val bmpH = max(1, (srcPage.height * scale).roundToInt())
                                val raw = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                                raw.eraseColor(Color.WHITE)
                                val matrix = Matrix().apply {
                                    setScale(
                                        bmpW.toFloat() / max(1, srcPage.width),
                                        bmpH.toFloat() / max(1, srcPage.height)
                                    )
                                }
                                srcPage.render(raw, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val rotated = rotateIfNeeded(raw, normRot)
                                RenderedEditorPage(rotated, pdfW, pdfH)
                            }
                        }
                        else -> null
                    }
                }
            }
        }.getOrNull()
    }

    fun resolveTypeface(
        fontFamily: EditorFontFamily,
        isBold: Boolean,
        isItalic: Boolean,
        customFontPath: String? = null
    ): Typeface {
        val style = when {
            isBold && isItalic -> Typeface.BOLD_ITALIC
            isBold -> Typeface.BOLD
            isItalic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val customBase = if (!customFontPath.isNullOrBlank()) {
            loadCustomTypeface(customFontPath)
        } else {
            null
        }
        val base = customBase ?: when (fontFamily) {
            EditorFontFamily.SANS_SERIF -> Typeface.SANS_SERIF
            EditorFontFamily.SERIF -> Typeface.SERIF
            EditorFontFamily.MONOSPACE -> Typeface.MONOSPACE
        }
        return Typeface.create(base, style)
    }

    /**
     * Scales text size proportionally between the Compose preview canvas and the 72-DPI PdfDocument space:
     * - On preview canvas: uiTextSize = fontSizePt * (canvasWidth / pdfPageWidthPt)
     * - On PdfDocument (width == pdfPageWidthPt): pdfTextSize = uiTextSize * (pdfPageWidthPt / canvasWidth) == fontSizePt
     */
    fun resolveTextSizePx(
        fontSizePt: Float,
        targetCanvasWidth: Float,
        pdfPageWidthPt: Float
    ): Float {
        val safePdfW = pdfPageWidthPt.coerceAtLeast(1f)
        val safeCanvasW = targetCanvasWidth.coerceAtLeast(1f)
        return (fontSizePt * (safeCanvasW / safePdfW)).coerceAtLeast(4f)
    }

    /**
     * Samples the dominant local background color around (normX, normY) on the rendered page bitmap
     * so Text Edit whiteout masks seamlessly match off-white, cream, pastel, or dark backgrounds
     * without picking up foreground glyph ink.
     */
    fun sampleBackgroundColor(
        bitmap: Bitmap?,
        normX: Float,
        normY: Float
    ): Int {
        if (bitmap == null || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return Color.WHITE
        }
        val cx = (normX.coerceIn(0f, 1f) * (bitmap.width - 1)).roundToInt()
        val cy = (normY.coerceIn(0f, 1f) * (bitmap.height - 1)).roundToInt()
        val radius = max(12, (min(bitmap.width, bitmap.height) * 0.048f).roundToInt())

        val buckets = HashMap<Int, MutableList<Int>>()
        val gridSteps = 3 // 7x7 = 49 samples
        for (gx in -gridSteps..gridSteps) {
            for (gy in -gridSteps..gridSteps) {
                val sx = (cx + (gx * radius) / gridSteps).coerceIn(0, bitmap.width - 1)
                val sy = (cy + (gy * radius) / gridSteps).coerceIn(0, bitmap.height - 1)
                val pixel = bitmap.getPixel(sx, sy)
                val r = Color.red(pixel)
                val g = Color.green(pixel)
                val b = Color.blue(pixel)
                val key = ((r ushr 3) shl 10) or ((g ushr 3) shl 5) or (b ushr 3)
                buckets.getOrPut(key) { mutableListOf() }.add(pixel)
            }
        }

        // Prefer a substantial paper-bright cluster (>= 20% of samples and luminance >= 230)
        // so dragging tightly over dense dark text still picks clean paper background instead of ink.
        val paperBucket = buckets.values
            .filter { it.size >= 10 }
            .maxByOrNull { cluster ->
                val avgLum = cluster.map { px ->
                    0.299 * Color.red(px) + 0.587 * Color.green(px) + 0.114 * Color.blue(px)
                }.average()
                if (avgLum >= 230.0) cluster.size else -1
            }
            ?.takeIf { cluster ->
                val avgLum = cluster.map { px ->
                    0.299 * Color.red(px) + 0.587 * Color.green(px) + 0.114 * Color.blue(px)
                }.average()
                avgLum >= 230.0
            }

        val chosen = paperBucket ?: buckets.values.maxByOrNull { it.size } ?: return Color.WHITE
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        for (px in chosen) {
            sumR += Color.red(px)
            sumG += Color.green(px)
            sumB += Color.blue(px)
        }
        val count = chosen.size.coerceAtLeast(1)
        return Color.argb(
            255,
            (sumR / count).toInt().coerceIn(0, 255),
            (sumG / count).toInt().coerceIn(0, 255),
            (sumB / count).toInt().coerceIn(0, 255)
        )
    }

    /**
     * Computes the exact padded bounding box of a [PageAnnotation.TextBox] on a canvas of size
     * [canvasWidth] x [canvasHeight], shared identically by rendering, whiteout masking,
     * bounding box overlay drawing, and pointer hit-testing.
     */
    fun measureTextBoxRect(
        annotation: PageAnnotation.TextBox,
        canvasWidth: Float,
        canvasHeight: Float,
        pdfPageWidthPt: Float
    ): RectF {
        val lines = annotation.text.ifEmpty { " " }.split("\n")
        val textSizePx = resolveTextSizePx(annotation.fontSizePt, canvasWidth, pdfPageWidthPt)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = textSizePx
            typeface = resolveTypeface(
                fontFamily = annotation.fontFamily,
                isBold = annotation.isBold,
                isItalic = annotation.isItalic,
                customFontPath = annotation.customFontPath
            )
        }
        val fm = paint.fontMetrics
        val lineHeight = (fm.descent - fm.ascent) * 1.18f
        val maxLineWidth = (lines.maxOfOrNull { paint.measureText(it) } ?: 0f).coerceAtLeast(textSizePx * 1.2f)
        val totalHeight = (lineHeight * lines.size).coerceAtLeast(textSizePx * 1.2f)

        val originX = annotation.x * canvasWidth
        val originY = annotation.y * canvasHeight
        val padX = textSizePx * 0.35f
        val padY = textSizePx * 0.25f

        return RectF(
            originX - padX,
            originY - padY,
            originX + maxLineWidth + padX,
            originY + totalHeight + padY
        )
    }

    /**
     * Draws all annotations onto the given Android Canvas using normalized 0..1 page coordinates.
     * Shared identically by both the interactive Compose preview and the 72-DPI PdfDocument flattener.
     */
    /**
     * Draws all annotations onto the given Android Canvas using normalized 0..1 page coordinates
     * with strict layer Z-index ordering:
     *   1. Base PDF page bitmap (already drawn underneath)
     *   2. Whiteout masks (rectangles & strokes) — drawn FIRST
     *   3. Pen & Highlighter strokes — drawn SECOND
     *   4. Text Edit & Add Text boxes — drawn LAST (highest Z-index, never buried under Whiteout)
     */
    fun drawAnnotationsOnCanvas(
        canvas: Canvas,
        width: Float,
        height: Float,
        annotations: List<PageAnnotation>,
        pdfPageWidthPt: Float = 595f
    ) {
        if (width <= 0f || height <= 0f) return
        // Layer 2: Whiteout masks
        for (annotation in annotations) {
            if (annotation is PageAnnotation.WhiteoutRect || annotation is PageAnnotation.WhiteoutStroke) {
                drawSingleAnnotation(canvas, width, height, annotation, pdfPageWidthPt)
            }
        }
        // Layer 3: Pen & Highlighter strokes
        for (annotation in annotations) {
            if (annotation is PageAnnotation.Stroke) {
                drawSingleAnnotation(canvas, width, height, annotation, pdfPageWidthPt)
            }
        }
        // Layer 4: Text boxes (always top-most)
        for (annotation in annotations) {
            if (annotation is PageAnnotation.TextBox) {
                drawSingleAnnotation(canvas, width, height, annotation, pdfPageWidthPt)
            }
        }
    }

    fun drawSingleAnnotation(
        canvas: Canvas,
        width: Float,
        height: Float,
        annotation: PageAnnotation,
        pdfPageWidthPt: Float = 595f
    ) {
        if (width <= 0f || height <= 0f) return
        val unit = width / 1000f

        when (annotation) {
            is PageAnnotation.WhiteoutRect -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = annotation.backgroundColorArgb or (0xFF shl 24)
                    alpha = 255
                    style = Paint.Style.FILL
                }
                canvas.drawRect(
                    annotation.left * width,
                    annotation.top * height,
                    annotation.right * width,
                    annotation.bottom * height,
                    paint
                )
            }

            is PageAnnotation.WhiteoutStroke -> {
                if (annotation.points.isEmpty()) return
                val strokePx = (annotation.widthRef * unit * 2.4f).coerceAtLeast(4f)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = annotation.backgroundColorArgb or (0xFF shl 24)
                    alpha = 255
                    style = Paint.Style.STROKE
                    strokeWidth = strokePx
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                if (annotation.points.size == 1) {
                    val pt = annotation.points[0]
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(pt.x * width, pt.y * height, strokePx / 2f, paint)
                } else {
                    val path = Path()
                    val first = annotation.points[0]
                    path.moveTo(first.x * width, first.y * height)
                    for (i in 1 until annotation.points.size) {
                        val prev = annotation.points[i - 1]
                        val curr = annotation.points[i]
                        val midX = ((prev.x + curr.x) / 2f) * width
                        val midY = ((prev.y + curr.y) / 2f) * height
                        path.quadTo(prev.x * width, prev.y * height, midX, midY)
                    }
                    val last = annotation.points.last()
                    path.lineTo(last.x * width, last.y * height)
                    canvas.drawPath(path, paint)
                }
            }

            is PageAnnotation.Stroke -> {
                if (annotation.points.isEmpty()) return
                val strokePx = if (annotation.isHighlighter) {
                    annotation.widthRef * unit * 3.0f
                } else {
                    annotation.widthRef * unit
                }
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = annotation.colorArgb
                    alpha = if (annotation.isHighlighter) 90 else 255
                    style = Paint.Style.STROKE
                    strokeWidth = strokePx.coerceAtLeast(1f)
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }

                if (annotation.points.size == 1) {
                    val pt = annotation.points[0]
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(pt.x * width, pt.y * height, strokePx / 2f, paint)
                } else {
                    val path = Path()
                    val first = annotation.points[0]
                    path.moveTo(first.x * width, first.y * height)
                    for (i in 1 until annotation.points.size) {
                        val prev = annotation.points[i - 1]
                        val curr = annotation.points[i]
                        val midX = ((prev.x + curr.x) / 2f) * width
                        val midY = ((prev.y + curr.y) / 2f) * height
                        path.quadTo(prev.x * width, prev.y * height, midX, midY)
                    }
                    val last = annotation.points.last()
                    path.lineTo(last.x * width, last.y * height)
                    canvas.drawPath(path, paint)
                }
            }

            is PageAnnotation.TextBox -> {
                if (annotation.text.isEmpty()) return
                val lines = annotation.text.split("\n")
                val textSizePx = resolveTextSizePx(annotation.fontSizePt, width, pdfPageWidthPt)
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = annotation.colorArgb
                    alpha = 255
                    textSize = textSizePx
                    typeface = resolveTypeface(
                        fontFamily = annotation.fontFamily,
                        isBold = annotation.isBold,
                        isItalic = annotation.isItalic,
                        customFontPath = annotation.customFontPath
                    )
                }
                val fm = textPaint.fontMetrics
                val lineHeight = (fm.descent - fm.ascent) * 1.18f

                val originX = annotation.x * width
                val originY = annotation.y * height

                if (annotation.hasWhiteoutBackground) {
                    val maskRect = measureTextBoxRect(annotation, width, height, pdfPageWidthPt)
                    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = annotation.backgroundColorArgb or (0xFF shl 24)
                        alpha = 255
                        style = Paint.Style.FILL
                    }
                    canvas.drawRect(maskRect, bgPaint)
                }

                lines.forEachIndexed { idx, line ->
                    val baselineY = originY - fm.ascent + idx * lineHeight
                    canvas.drawText(line, originX, baselineY, textPaint)
                }
            }
        }
    }

    /**
     * Checks if a normalized tap/touch position intersects an existing TextBox annotation (top-most first).
     */
    fun findHitTextBox(
        annotations: List<PageAnnotation>,
        nx: Float,
        ny: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        pdfPageWidthPt: Float = 595f,
        extraHitSlopPx: Float = 16f
    ): PageAnnotation.TextBox? {
        if (canvasWidth <= 0f || canvasHeight <= 0f) return null
        val tapX = nx * canvasWidth
        val tapY = ny * canvasHeight

        for (annotation in annotations.asReversed()) {
            if (annotation !is PageAnnotation.TextBox) continue
            val rect = measureTextBoxRect(annotation, canvasWidth, canvasHeight, pdfPageWidthPt)
            if (tapX in (rect.left - extraHitSlopPx)..(rect.right + extraHitSlopPx) &&
                tapY in (rect.top - extraHitSlopPx)..(rect.bottom + extraHitSlopPx)
            ) {
                return annotation
            }
        }
        return null
    }

    /**
     * Checks if a normalized touch position hits the bottom-right corner resize handle of [textBox].
     */
    fun isHitResizeHandle(
        textBox: PageAnnotation.TextBox,
        nx: Float,
        ny: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        pdfPageWidthPt: Float,
        handleHitRadiusPx: Float
    ): Boolean {
        if (canvasWidth <= 0f || canvasHeight <= 0f) return false
        val rect = measureTextBoxRect(textBox, canvasWidth, canvasHeight, pdfPageWidthPt)
        val dx = nx * canvasWidth - rect.right
        val dy = ny * canvasHeight - rect.bottom
        return (dx * dx + dy * dy) <= (handleHitRadiusPx * handleHitRadiusPx)
    }

    /**
     * Flattens annotations onto the target page at full export resolution and writes a new PDF
     * containing all document pages via android.graphics.pdf.PdfDocument.
     */
    suspend fun applyAnnotationsAndWritePdf(
        sourcePdf: File,
        pages: List<EditablePage>,
        targetPagePosition: Int,
        annotations: List<PageAnnotation>,
        dpi: Int,
        preserveAspectRatio: Boolean,
        outputFile: File,
        onProgress: (Float, String) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        require(pages.isNotEmpty()) { "Document must contain at least one page." }
        require(targetPagePosition in pages.indices) { "Target page is out of range." }

        val effectiveDpi = dpi.coerceIn(150, 300)
        val document = PdfDocument()
        val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

        try {
            ParcelFileDescriptor.open(sourcePdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    var defaultWidth = 595
                    var defaultHeight = 842
                    if (renderer.pageCount > 0) {
                        renderer.openPage(0).use { first ->
                            defaultWidth = first.width
                            defaultHeight = first.height
                        }
                    }

                    pages.forEachIndexed { idx, editable ->
                        coroutineContext.ensureActive()
                        onProgress(
                            (idx + 1).toFloat() / pages.size,
                            "Flattening page ${idx + 1}/${pages.size}"
                        )
                        val isTarget = idx == targetPagePosition
                        val normRot = ((editable.rotationDegrees % 360) + 360) % 360

                        val (outW, outH, pageBitmap) = renderFullResPageBitmap(
                            renderer = renderer,
                            pages = pages,
                            index = idx,
                            editable = editable,
                            normRot = normRot,
                            dpi = effectiveDpi,
                            preserveAspectRatio = preserveAspectRatio,
                            defaultWidth = defaultWidth,
                            defaultHeight = defaultHeight
                        )

                        try {
                            val pageInfo = PdfDocument.PageInfo.Builder(outW, outH, idx + 1).create()
                            val outPage = document.startPage(pageInfo)
                            outPage.canvas.drawColor(Color.WHITE)
                            outPage.canvas.drawBitmap(
                                pageBitmap,
                                Rect(0, 0, pageBitmap.width, pageBitmap.height),
                                Rect(0, 0, outW, outH),
                                bitmapPaint
                            )
                            if (isTarget && annotations.isNotEmpty()) {
                                // Flatten annotations directly onto 72-DPI PdfDocument vector canvas
                                // using exact normalized relative coordinates & proportional text sizing.
                                drawAnnotationsOnCanvas(
                                    canvas = outPage.canvas,
                                    width = outW.toFloat(),
                                    height = outH.toFloat(),
                                    annotations = annotations,
                                    pdfPageWidthPt = outW.toFloat()
                                )
                            }
                            document.finishPage(outPage)
                        } finally {
                            if (!pageBitmap.isRecycled) pageBitmap.recycle()
                        }
                    }
                }
            }

            outputFile.parentFile?.mkdirs()
            FileOutputStream(outputFile).use { fos ->
                document.writeTo(fos)
                fos.flush()
            }
            pages.size
        } finally {
            document.close()
        }
    }

    private fun renderFullResPageBitmap(
        renderer: PdfRenderer,
        pages: List<EditablePage>,
        index: Int,
        editable: EditablePage,
        normRot: Int,
        dpi: Int,
        preserveAspectRatio: Boolean,
        defaultWidth: Int,
        defaultHeight: Int
    ): Triple<Int, Int, Bitmap> {
        val scale = (dpi / 72f).coerceIn(1.5f, 4.2f)
        val maxPixels = 2600

        return when {
            editable.isBlank -> {
                val (nw, nh) = resolveNeighborDimensions(renderer, pages, index, defaultWidth, defaultHeight)
                val swap = normRot == 90 || normRot == 270
                val outW = if (swap) nh else nw
                val outH = if (swap) nw else nh
                val (bmpW, bmpH) = computeBitmapSize(outW, outH, scale, maxPixels)
                val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(Color.WHITE)
                }
                Triple(outW, outH, bmp)
            }

            editable.insertedImagePath != null -> {
                val (outW, outH) = resolveNeighborDimensions(renderer, pages, index, defaultWidth, defaultHeight)
                val (bmpW, bmpH) = computeBitmapSize(outW, outH, scale, maxPixels)
                val canvasBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(Color.WHITE)
                }
                val imgFile = File(editable.insertedImagePath)
                val decoded = decodeOrientedBitmap(imgFile, maxPixels)
                if (decoded != null) {
                    val oriented = rotateIfNeeded(decoded, normRot)
                    try {
                        val canvas = Canvas(canvasBmp)
                        val marginPx = 24f * (bmpW.toFloat() / max(1, outW))
                        val dest = RectF(marginPx, marginPx, bmpW - marginPx, bmpH - marginPx)
                        val drawRect = if (preserveAspectRatio) {
                            fitCenterRect(oriented.width.toFloat(), oriented.height.toFloat(), dest)
                        } else {
                            dest
                        }
                        canvas.drawBitmap(oriented, null, drawRect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
                    } finally {
                        oriented.recycle()
                    }
                }
                Triple(outW, outH, canvasBmp)
            }

            editable.sourcePageIndex in 0 until renderer.pageCount -> {
                renderer.openPage(editable.sourcePageIndex).use { srcPage ->
                    val swap = normRot == 90 || normRot == 270
                    val outW = if (swap) srcPage.height else srcPage.width
                    val outH = if (swap) srcPage.width else srcPage.height
                    val (bmpW, bmpH) = computeBitmapSize(srcPage.width, srcPage.height, scale, maxPixels)
                    val rendered = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                    rendered.eraseColor(Color.WHITE)
                    val renderMatrix = Matrix().apply {
                        setScale(
                            bmpW.toFloat() / max(1, srcPage.width),
                            bmpH.toFloat() / max(1, srcPage.height)
                        )
                    }
                    srcPage.render(rendered, null, renderMatrix, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                    val rotated = rotateIfNeeded(rendered, normRot)
                    Triple(outW, outH, rotated)
                }
            }

            else -> {
                val (bmpW, bmpH) = computeBitmapSize(defaultWidth, defaultHeight, scale, maxPixels)
                val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(Color.WHITE)
                }
                Triple(defaultWidth, defaultHeight, bmp)
            }
        }
    }

    private fun computeBitmapSize(
        pageWidthPt: Int,
        pageHeightPt: Int,
        scale: Float,
        maxPixels: Int
    ): Pair<Int, Int> {
        var bmpW = max(1, (pageWidthPt * scale).roundToInt())
        var bmpH = max(1, (pageHeightPt * scale).roundToInt())
        if (bmpW > maxPixels || bmpH > maxPixels) {
            val down = maxPixels.toFloat() / max(bmpW, bmpH).toFloat()
            bmpW = max(1, (bmpW * down).roundToInt())
            bmpH = max(1, (bmpH * down).roundToInt())
        }
        return bmpW to bmpH
    }

    private fun resolveNeighborDimensions(
        renderer: PdfRenderer,
        pages: List<EditablePage>,
        index: Int,
        defaultWidth: Int,
        defaultHeight: Int
    ): Pair<Int, Int> {
        for (distance in 1 until pages.size) {
            for (candidateIdx in listOf(index - distance, index + distance)) {
                if (candidateIdx !in pages.indices) continue
                val neighbor = pages[candidateIdx]
                if (!neighbor.isBlank && neighbor.sourcePageIndex in 0 until renderer.pageCount) {
                    renderer.openPage(neighbor.sourcePageIndex).use { src ->
                        val rot = ((neighbor.rotationDegrees % 360) + 360) % 360
                        val swap = rot == 90 || rot == 270
                        return if (swap) src.height to src.width else src.width to src.height
                    }
                }
            }
        }
        return defaultWidth to defaultHeight
    }

    private fun rotateIfNeeded(source: Bitmap, normRot: Int): Bitmap {
        if (normRot == 0) return source
        val matrix = Matrix().apply { postRotate(normRot.toFloat()) }
        val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (rotated != source) source.recycle()
        return rotated
    }

    private fun fitCenterRect(srcW: Float, srcH: Float, bounds: RectF): RectF {
        if (srcW <= 0f || srcH <= 0f) return bounds
        val scale = min(bounds.width() / srcW, bounds.height() / srcH)
        val w = srcW * scale
        val h = srcH * scale
        val left = bounds.left + (bounds.width() - w) / 2f
        val top = bounds.top + (bounds.height() - h) / 2f
        return RectF(left, top, left + w, top + h)
    }

    private fun decodeOrientedBitmap(file: File, maxDimension: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        var sampleSize = 1
        var w = boundsOpts.outWidth
        var h = boundsOpts.outHeight
        while (max(w, h) / 2 >= maxDimension) {
            sampleSize *= 2
            w /= 2
            h /= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null

        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return decoded
        }

        val oriented = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (oriented != decoded) decoded.recycle()
        return oriented
    }
}
