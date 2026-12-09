package com.halil.pdfstudiogo.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.exifinterface.media.ExifInterface
import com.halil.pdfstudiogo.model.CompressionPreset
import com.halil.pdfstudiogo.model.EditablePage
import com.halil.pdfstudiogo.model.ImageMargin
import com.halil.pdfstudiogo.model.ImagePageSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class PdfEngine {

    private val maxCacheKb = (Runtime.getRuntime().maxMemory() / 1024L / 8L).toInt().coerceIn(8192, 32768)
    private val thumbnailCache = object : LruCache<String, Bitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }
    private val fileLocks = ConcurrentHashMap<String, Any>()

    private fun lockFor(path: String): Any = fileLocks.computeIfAbsent(path) { Any() }

    fun clearThumbnailCache() {
        thumbnailCache.evictAll()
    }

    suspend fun getPageCount(pdfFile: File): Int = withContext(Dispatchers.IO) {
        synchronized(lockFor(pdfFile.absolutePath)) {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    renderer.pageCount
                }
            }
        }
    }

    suspend fun renderThumbnail(
        pdfFile: File,
        pageIndex: Int,
        targetWidthPx: Int = 380,
        rotationDegrees: Int = 0
    ): Bitmap? = withContext(Dispatchers.IO) {
        val normRot = ((rotationDegrees % 360) + 360) % 360
        val cacheKey = "${pdfFile.absolutePath}|${pdfFile.lastModified()}|$pageIndex|$targetWidthPx|$normRot"
        thumbnailCache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return@withContext it }

        synchronized(lockFor(pdfFile.absolutePath)) {
            thumbnailCache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return@synchronized it }
            runCatching {
                ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (pageIndex < 0 || pageIndex >= renderer.pageCount) return@use null
                        renderer.openPage(pageIndex).use { page ->
                            val aspect = page.height.toFloat() / max(1, page.width).toFloat()
                            val w = targetWidthPx.coerceIn(160, 720)
                            val h = max(1, (w * aspect).roundToInt())
                            val raw = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            var result: Bitmap? = null
                            try {
                                raw.eraseColor(Color.WHITE)
                                page.render(raw, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                result = if (normRot != 0) {
                                    val matrix = Matrix().apply { postRotate(normRot.toFloat()) }
                                    val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
                                    if (rotated !== raw) raw.recycle()
                                    rotated
                                } else {
                                    raw
                                }
                                thumbnailCache.put(cacheKey, result)
                                result
                            } catch (t: Throwable) {
                                if (result != null && result !== raw && !result.isRecycled) {
                                    result.recycle()
                                }
                                if (!raw.isRecycled) raw.recycle()
                                throw t
                            }
                        }
                    }
                }
            }.getOrNull()
        }
    }

    suspend fun renderImageThumbnail(
        imageFile: File,
        targetWidthPx: Int = 380,
        rotationDegrees: Int = 0
    ): Bitmap? = withContext(Dispatchers.IO) {
        val normRot = ((rotationDegrees % 360) + 360) % 360
        val cacheKey = "img|${imageFile.absolutePath}|${imageFile.lastModified()}|$targetWidthPx|$normRot"
        thumbnailCache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return@withContext it }

        runCatching {
            val decoded = decodeOrientedBitmap(imageFile, maxDimension = targetWidthPx) ?: return@runCatching null
            var result: Bitmap? = null
            try {
                result = if (normRot != 0) {
                    val matrix = Matrix().apply { postRotate(normRot.toFloat()) }
                    val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                    if (rotated !== decoded) decoded.recycle()
                    rotated
                } else {
                    decoded
                }
                thumbnailCache.put(cacheKey, result)
                result
            } catch (t: Throwable) {
                if (result != null && result !== decoded && !result.isRecycled) {
                    result.recycle()
                }
                if (!decoded.isRecycled) decoded.recycle()
                throw t
            }
        }.getOrNull()
    }

    suspend fun mergePdfs(
        inputFiles: List<File>,
        dpi: Int,
        outputFile: File,
        onProgress: (Float, String) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        require(inputFiles.isNotEmpty()) { "Select at least one PDF file." }

        val counts = inputFiles.map { getPageCount(it) }
        val totalPages = counts.sum().coerceAtLeast(1)
        var donePages = 0

        val document = PdfDocument()
        try {
            var outputPageNumber = 1
            for ((fileIdx, pdfFile) in inputFiles.withIndex()) {
                coroutineContext.ensureActive()
                ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        for (pageIdx in 0 until renderer.pageCount) {
                            coroutineContext.ensureActive()
                            donePages++
                            onProgress(
                                donePages.toFloat() / totalPages,
                                "${fileIdx + 1}/${inputFiles.size} • ${pageIdx + 1}/${renderer.pageCount}"
                            )
                            renderer.openPage(pageIdx).use { srcPage ->
                                appendRenderedPage(
                                    document = document,
                                    srcPage = srcPage,
                                    pageNumber = outputPageNumber++,
                                    dpi = dpi,
                                    jpegQuality = null,
                                    rotationDegrees = 0
                                )
                            }
                        }
                    }
                }
            }
            writePdfDocument(document, outputFile)
            outputPageNumber - 1
        } finally {
            document.close()
        }
    }

    suspend fun splitPdfByRange(
        inputFile: File,
        zeroBasedPages: List<Int>,
        dpi: Int,
        outputFile: File,
        onProgress: (Float, String) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        require(zeroBasedPages.isNotEmpty()) { "No pages selected to extract." }

        val document = PdfDocument()
        try {
            ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val total = zeroBasedPages.size
                    zeroBasedPages.forEachIndexed { idx, srcIdx ->
                        coroutineContext.ensureActive()
                        onProgress(
                            (idx + 1).toFloat() / total,
                            "${idx + 1}/$total"
                        )
                        renderer.openPage(srcIdx).use { srcPage ->
                            appendRenderedPage(
                                document = document,
                                srcPage = srcPage,
                                pageNumber = idx + 1,
                                dpi = dpi,
                                jpegQuality = null,
                                rotationDegrees = 0
                            )
                        }
                    }
                }
            }
            writePdfDocument(document, outputFile)
            zeroBasedPages.size
        } finally {
            document.close()
        }
    }

    suspend fun splitPdfIntoChunks(
        inputFile: File,
        pagesPerChunk: Int,
        dpi: Int,
        outputDir: File,
        baseName: String,
        onProgress: (Float, String) -> Unit
    ): List<Pair<File, Int>> = withContext(Dispatchers.IO) {
        val chunk = pagesPerChunk.coerceAtLeast(1)
        val outputs = mutableListOf<Pair<File, Int>>()
        outputDir.mkdirs()

        ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val totalPages = renderer.pageCount
                require(totalPages > 0) { "PDF has no pages." }
                var partIndex = 1
                var processed = 0
                var start = 0
                while (start < totalPages) {
                    val end = min(start + chunk, totalPages)
                    val partFile = File(outputDir, "${baseName}_part${partIndex}.pdf")
                    val doc = PdfDocument()
                    try {
                        var pageNum = 1
                        for (srcIdx in start until end) {
                            coroutineContext.ensureActive()
                            processed++
                            onProgress(
                                processed.toFloat() / totalPages,
                                "$partIndex • ${srcIdx + 1}/$totalPages"
                            )
                            renderer.openPage(srcIdx).use { srcPage ->
                                appendRenderedPage(
                                    document = doc,
                                    srcPage = srcPage,
                                    pageNumber = pageNum++,
                                    dpi = dpi,
                                    jpegQuality = null,
                                    rotationDegrees = 0
                                )
                            }
                        }
                        writePdfDocument(doc, partFile)
                        outputs.add(partFile to (end - start))
                    } finally {
                        doc.close()
                    }
                    partIndex++
                    start = end
                }
            }
        }
        outputs
    }

    suspend fun compressPdf(
        inputFile: File,
        preset: CompressionPreset,
        outputFile: File,
        onProgress: (Float, String) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        val document = PdfDocument()
        try {
            ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val total = renderer.pageCount.coerceAtLeast(1)
                    for (pageIdx in 0 until renderer.pageCount) {
                        coroutineContext.ensureActive()
                        onProgress(
                            (pageIdx + 1).toFloat() / total,
                            "${pageIdx + 1}/$total • ${preset.dpi} DPI"
                        )
                        renderer.openPage(pageIdx).use { srcPage ->
                            appendRenderedPage(
                                document = document,
                                srcPage = srcPage,
                                pageNumber = pageIdx + 1,
                                dpi = preset.dpi,
                                jpegQuality = preset.jpegQuality,
                                rotationDegrees = 0
                            )
                        }
                    }
                    writePdfDocument(document, outputFile)
                    renderer.pageCount
                }
            }
        } finally {
            document.close()
        }
    }

    suspend fun imagesToPdf(
        imageFiles: List<File>,
        pageSize: ImagePageSize,
        margin: ImageMargin,
        preserveAspectRatio: Boolean,
        dpi: Int,
        outputFile: File,
        onProgress: (Float, String) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        require(imageFiles.isNotEmpty()) { "Select at least one image." }
        val maxImageSide = ((dpi / 72f) * 842f).roundToInt().coerceIn(1000, 2600)
        val document = PdfDocument()
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        try {
            imageFiles.forEachIndexed { idx, file ->
                coroutineContext.ensureActive()
                onProgress(
                    (idx + 1).toFloat() / imageFiles.size,
                    "${idx + 1}/${imageFiles.size}"
                )
                val bitmap = decodeOrientedBitmap(file, maxDimension = maxImageSide)
                    ?: throw IllegalStateException("Could not decode image: ${file.name}")
                try {
                    val (pageW, pageH) = when (pageSize) {
                        ImagePageSize.FIT_IMAGE -> {
                            val scale = 72f / dpi.coerceAtLeast(72)
                            val w = (bitmap.width * scale).roundToInt().coerceIn(200, 1440)
                            val h = (bitmap.height * scale).roundToInt().coerceIn(200, 1440)
                            w to h
                        }
                        else -> pageSize.widthPt to pageSize.heightPt
                    }
                    val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
                    val page = document.startPage(pageInfo)
                    try {
                        page.canvas.drawColor(Color.WHITE)

                        val m = margin.marginPt.toFloat().coerceAtMost(min(pageW, pageH) / 4f)
                        val destArea = RectF(m, m, pageW - m, pageH - m)
                        val drawRect = if (preserveAspectRatio) {
                            fitCenterRect(bitmap.width.toFloat(), bitmap.height.toFloat(), destArea)
                        } else {
                            destArea
                        }
                        page.canvas.drawBitmap(bitmap, null, drawRect, paint)
                    } finally {
                        document.finishPage(page)
                    }
                } finally {
                    if (!bitmap.isRecycled) bitmap.recycle()
                }
            }
            writePdfDocument(document, outputFile)
            imageFiles.size
        } finally {
            document.close()
        }
    }

    suspend fun rebuildPdfPages(
        sourcePdf: File,
        pages: List<EditablePage>,
        dpi: Int,
        preserveAspectRatio: Boolean,
        outputFile: File,
        onProgress: (Float, String) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        require(pages.isNotEmpty()) { "Document must contain at least one page." }

        val document = PdfDocument()
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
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
                            "${idx + 1}/${pages.size}"
                        )
                        val normRot = ((editable.rotationDegrees % 360) + 360) % 360
                        when {
                            editable.isBlank -> {
                                val (neighborW, neighborH) = resolveNeighborDimensions(
                                    renderer = renderer,
                                    pages = pages,
                                    index = idx,
                                    defaultWidth = defaultWidth,
                                    defaultHeight = defaultHeight
                                )
                                val swap = normRot == 90 || normRot == 270
                                val w = if (swap) neighborH else neighborW
                                val h = if (swap) neighborW else neighborH
                                val pageInfo = PdfDocument.PageInfo.Builder(w, h, idx + 1).create()
                                val page = document.startPage(pageInfo)
                                try {
                                    page.canvas.drawColor(Color.WHITE)
                                } finally {
                                    document.finishPage(page)
                                }
                            }
                            editable.insertedImagePath != null -> {
                                val (neighborW, neighborH) = resolveNeighborDimensions(
                                    renderer = renderer,
                                    pages = pages,
                                    index = idx,
                                    defaultWidth = defaultWidth,
                                    defaultHeight = defaultHeight
                                )
                                val imgFile = File(editable.insertedImagePath)
                                val rawBitmap = decodeOrientedBitmap(imgFile, maxDimension = 2000)
                                    ?: throw IllegalStateException("Inserted image is missing.")
                                var bitmap: Bitmap = rawBitmap
                                try {
                                    if (normRot != 0) {
                                        val m = Matrix().apply { postRotate(normRot.toFloat()) }
                                        val rot = Bitmap.createBitmap(
                                            rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, m, true
                                        )
                                        if (rot !== rawBitmap) rawBitmap.recycle()
                                        bitmap = rot
                                    }
                                    val pageInfo = PdfDocument.PageInfo.Builder(neighborW, neighborH, idx + 1).create()
                                    val page = document.startPage(pageInfo)
                                    try {
                                        page.canvas.drawColor(Color.WHITE)
                                        val destArea = RectF(24f, 24f, neighborW - 24f, neighborH - 24f)
                                        val drawRect = if (preserveAspectRatio) {
                                            fitCenterRect(bitmap.width.toFloat(), bitmap.height.toFloat(), destArea)
                                        } else {
                                            destArea
                                        }
                                        page.canvas.drawBitmap(bitmap, null, drawRect, paint)
                                    } finally {
                                        document.finishPage(page)
                                    }
                                } finally {
                                    if (!bitmap.isRecycled) bitmap.recycle()
                                    if (!rawBitmap.isRecycled) rawBitmap.recycle()
                                }
                            }
                            editable.sourcePageIndex in 0 until renderer.pageCount -> {
                                renderer.openPage(editable.sourcePageIndex).use { srcPage ->
                                    appendRenderedPage(
                                        document = document,
                                        srcPage = srcPage,
                                        pageNumber = idx + 1,
                                        dpi = dpi,
                                        jpegQuality = null,
                                        rotationDegrees = normRot
                                    )
                                }
                            }
                        }
                    }
                }
            }
            writePdfDocument(document, outputFile)
            pages.size
        } finally {
            document.close()
        }
    }

    /**
     * Extracts a single EditablePage (including its rotation, blank neighbor size, or inserted image)
     * as a standalone one-page PDF using android.graphics.pdf.PdfDocument.
     */
    suspend fun extractSinglePage(
        sourcePdf: File,
        pages: List<EditablePage>,
        pagePosition: Int,
        dpi: Int,
        preserveAspectRatio: Boolean,
        outputFile: File,
        onProgress: (Float, String) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        require(pagePosition in pages.indices) { "Selected page is out of range." }
        val editable = pages[pagePosition]
        val document = PdfDocument()
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        try {
            onProgress(0.3f, "${pagePosition + 1}/${pages.size}")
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

                    val normRot = ((editable.rotationDegrees % 360) + 360) % 360
                    when {
                        editable.isBlank -> {
                            val (neighborW, neighborH) = resolveNeighborDimensions(
                                renderer = renderer,
                                pages = pages,
                                index = pagePosition,
                                defaultWidth = defaultWidth,
                                defaultHeight = defaultHeight
                            )
                            val swap = normRot == 90 || normRot == 270
                            val w = if (swap) neighborH else neighborW
                            val h = if (swap) neighborW else neighborH
                            val pageInfo = PdfDocument.PageInfo.Builder(w, h, 1).create()
                            val page = document.startPage(pageInfo)
                            try {
                                page.canvas.drawColor(Color.WHITE)
                            } finally {
                                document.finishPage(page)
                            }
                        }
                        editable.insertedImagePath != null -> {
                            val (neighborW, neighborH) = resolveNeighborDimensions(
                                renderer = renderer,
                                pages = pages,
                                index = pagePosition,
                                defaultWidth = defaultWidth,
                                defaultHeight = defaultHeight
                            )
                            val imgFile = File(editable.insertedImagePath)
                            val rawBitmap = decodeOrientedBitmap(imgFile, maxDimension = 2000)
                                ?: throw IllegalStateException("Inserted image is missing.")
                            var bitmap: Bitmap = rawBitmap
                            try {
                                if (normRot != 0) {
                                    val m = Matrix().apply { postRotate(normRot.toFloat()) }
                                    val rot = Bitmap.createBitmap(
                                        rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, m, true
                                    )
                                    if (rot !== rawBitmap) rawBitmap.recycle()
                                    bitmap = rot
                                }
                                val pageInfo = PdfDocument.PageInfo.Builder(neighborW, neighborH, 1).create()
                                val page = document.startPage(pageInfo)
                                try {
                                    page.canvas.drawColor(Color.WHITE)
                                    val destArea = RectF(24f, 24f, neighborW - 24f, neighborH - 24f)
                                    val drawRect = if (preserveAspectRatio) {
                                        fitCenterRect(bitmap.width.toFloat(), bitmap.height.toFloat(), destArea)
                                    } else {
                                        destArea
                                    }
                                    page.canvas.drawBitmap(bitmap, null, drawRect, paint)
                                } finally {
                                    document.finishPage(page)
                                }
                            } finally {
                                if (!bitmap.isRecycled) bitmap.recycle()
                                if (!rawBitmap.isRecycled) rawBitmap.recycle()
                            }
                        }
                        editable.sourcePageIndex in 0 until renderer.pageCount -> {
                            renderer.openPage(editable.sourcePageIndex).use { srcPage ->
                                appendRenderedPage(
                                    document = document,
                                    srcPage = srcPage,
                                    pageNumber = 1,
                                    dpi = dpi,
                                    jpegQuality = null,
                                    rotationDegrees = normRot
                                )
                            }
                        }
                        else -> throw IllegalStateException("Selected page cannot be extracted.")
                    }
                }
            }
            onProgress(0.85f, "1/1")
            writePdfDocument(document, outputFile)
            onProgress(1f, "1/1")
            1
        } finally {
            document.close()
        }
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

    private fun appendRenderedPage(
        document: PdfDocument,
        srcPage: PdfRenderer.Page,
        pageNumber: Int,
        dpi: Int,
        jpegQuality: Int?,
        rotationDegrees: Int
    ) {
        val normRot = ((rotationDegrees % 360) + 360) % 360
        val swapDimensions = normRot == 90 || normRot == 270
        val outWidthPt = if (swapDimensions) srcPage.height else srcPage.width
        val outHeightPt = if (swapDimensions) srcPage.width else srcPage.height

        val scale = (dpi / 72f).coerceIn(1f, 4.2f)
        val maxPixels = 2600
        var bmpW = max(1, (srcPage.width * scale).roundToInt())
        var bmpH = max(1, (srcPage.height * scale).roundToInt())
        if (bmpW > maxPixels || bmpH > maxPixels) {
            val down = maxPixels.toFloat() / max(bmpW, bmpH).toFloat()
            bmpW = max(1, (bmpW * down).roundToInt())
            bmpH = max(1, (bmpH * down).roundToInt())
        }

        val rendered = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        var currentBitmap: Bitmap = rendered
        try {
            rendered.eraseColor(Color.WHITE)
            val renderMatrix = Matrix().apply {
                setScale(bmpW.toFloat() / max(1, srcPage.width), bmpH.toFloat() / max(1, srcPage.height))
            }
            srcPage.render(rendered, null, renderMatrix, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

            if (normRot != 0) {
                val m = Matrix().apply { postRotate(normRot.toFloat()) }
                val rotated = Bitmap.createBitmap(rendered, 0, 0, rendered.width, rendered.height, m, true)
                if (rotated !== rendered) rendered.recycle()
                currentBitmap = rotated
            }

            if (jpegQuality != null) {
                val bytes = ByteArrayOutputStream().use { baos ->
                    currentBitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(30, 95), baos)
                    baos.toByteArray()
                }
                val compressed = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (compressed != null) {
                    currentBitmap.recycle()
                    currentBitmap = compressed
                }
            }

            val pageInfo = PdfDocument.PageInfo.Builder(outWidthPt, outHeightPt, pageNumber).create()
            val outPage = document.startPage(pageInfo)
            try {
                outPage.canvas.drawColor(Color.WHITE)
                val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
                outPage.canvas.drawBitmap(
                    currentBitmap,
                    Rect(0, 0, currentBitmap.width, currentBitmap.height),
                    Rect(0, 0, outWidthPt, outHeightPt),
                    paint
                )
            } finally {
                document.finishPage(outPage)
            }
        } finally {
            if (!currentBitmap.isRecycled) currentBitmap.recycle()
            if (!rendered.isRecycled) rendered.recycle()
        }
    }

    private fun writePdfDocument(document: PdfDocument, outputFile: File) {
        outputFile.parentFile?.mkdirs()
        FileOutputStream(outputFile).use { fos ->
            document.writeTo(fos)
            fos.flush()
        }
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

        return try {
            val oriented = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (oriented !== decoded) decoded.recycle()
            oriented
        } catch (t: Throwable) {
            if (!decoded.isRecycled) decoded.recycle()
            throw t
        }
    }
}
