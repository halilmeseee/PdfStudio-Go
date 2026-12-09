package com.halil.pdfstudiogo.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class PptxEngine {

    companion object {
        private const val SLIDE_WIDTH_EMU = 12192000L
        private const val SLIDE_HEIGHT_EMU = 6858000L
    }

    suspend fun pdfToPptx(
        pdfFile: File,
        dpi: Int,
        preserveAspectRatio: Boolean,
        outputFile: File,
        onProgress: (Float, String) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        outputFile.parentFile?.mkdirs()

        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val pageCount = renderer.pageCount
                require(pageCount > 0) { "PDF has no pages to convert." }

                ZipOutputStream(FileOutputStream(outputFile)).use { zos ->
                    zos.putXml("[Content_Types].xml", buildContentTypesXml(pageCount))
                    zos.putXml("_rels/.rels", buildRootRelsXml())
                    zos.putXml("ppt/presentation.xml", buildPresentationXml(pageCount))
                    zos.putXml("ppt/_rels/presentation.xml.rels", buildPresentationRelsXml(pageCount))
                    zos.putXml("ppt/slideMasters/slideMaster1.xml", buildSlideMasterXml())
                    zos.putXml("ppt/slideMasters/_rels/slideMaster1.xml.rels", buildSlideMasterRelsXml())
                    zos.putXml("ppt/slideLayouts/slideLayout1.xml", buildSlideLayoutXml())
                    zos.putXml("ppt/slideLayouts/_rels/slideLayout1.xml.rels", buildSlideLayoutRelsXml())
                    zos.putXml("ppt/theme/theme1.xml", buildThemeXml())

                    val scale = (dpi / 72f).coerceIn(1f, 4.2f)
                    val maxSide = 2560

                    for (index in 0 until pageCount) {
                        coroutineContext.ensureActive()
                        val slideNum = index + 1
                        onProgress(
                            slideNum.toFloat() / pageCount,
                            "Rendering slide $slideNum/$pageCount at $dpi DPI"
                        )

                        renderer.openPage(index).use { page ->
                            var w = max(1, (page.width * scale).roundToInt())
                            var h = max(1, (page.height * scale).roundToInt())
                            if (w > maxSide || h > maxSide) {
                                val down = maxSide.toFloat() / max(w, h).toFloat()
                                w = max(1, (w * down).roundToInt())
                                h = max(1, (h * down).roundToInt())
                            }

                            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            val pngBytes = try {
                                bitmap.eraseColor(Color.WHITE)
                                val matrix = Matrix().apply {
                                    setScale(w.toFloat() / max(1, page.width), h.toFloat() / max(1, page.height))
                                }
                                page.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                                ByteArrayOutputStream().use { baos ->
                                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
                                    baos.toByteArray()
                                }
                            } finally {
                                if (!bitmap.isRecycled) bitmap.recycle()
                            }

                            val (offX, offY, extCx, extCy) = computeImagePlacementEmu(
                                imgWidth = w,
                                imgHeight = h,
                                preserveAspectRatio = preserveAspectRatio
                            )

                            zos.putBytes("ppt/media/image$slideNum.png", pngBytes)
                            zos.putXml(
                                "ppt/slides/slide$slideNum.xml",
                                buildSlideXml(slideNum, offX, offY, extCx, extCy)
                            )
                            zos.putXml(
                                "ppt/slides/_rels/slide$slideNum.xml.rels",
                                buildSlideRelsXml(slideNum)
                            )
                        }
                    }
                }
                pageCount
            }
        }
    }

    suspend fun pptxToPdf(
        pptxFile: File,
        outputFile: File,
        onProgress: (Float, String) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        outputFile.parentFile?.mkdirs()

        ZipFile(pptxFile).use { zip ->
            val (slideWEmus, slideHEmus, orderedSlidePaths) = readPresentationStructure(zip)
            require(orderedSlidePaths.isNotEmpty()) { "No slides found inside PPTX archive." }

            val aspect = slideHEmus.toFloat() / max(1L, slideWEmus).toFloat()
            val pageW = 792
            val pageH = (pageW * aspect).roundToInt().coerceIn(360, 1200)
            val scaleX = pageW.toFloat() / slideWEmus.toFloat()
            val scaleY = pageH.toFloat() / slideHEmus.toFloat()

            val pdfDocument = PdfDocument()
            try {
                orderedSlidePaths.forEachIndexed { idx, slidePath ->
                    coroutineContext.ensureActive()
                    onProgress(
                        (idx + 1).toFloat() / orderedSlidePaths.size,
                        "Converting slide ${idx + 1}/${orderedSlidePaths.size} to PDF"
                    )

                    val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
                    val page = pdfDocument.startPage(pageInfo)
                    try {
                        renderSlideOntoCanvas(
                            zip = zip,
                            slidePath = slidePath,
                            canvas = page.canvas,
                            pageW = pageW,
                            pageH = pageH,
                            scaleX = scaleX,
                            scaleY = scaleY,
                            slideIndex = idx
                        )
                    } finally {
                        pdfDocument.finishPage(page)
                    }
                }

                FileOutputStream(outputFile).use { fos ->
                    pdfDocument.writeTo(fos)
                    fos.flush()
                }
                orderedSlidePaths.size
            } finally {
                pdfDocument.close()
            }
        }
    }

    private fun computeImagePlacementEmu(
        imgWidth: Int,
        imgHeight: Int,
        preserveAspectRatio: Boolean
    ): LongArray {
        if (!preserveAspectRatio || imgWidth <= 0 || imgHeight <= 0) {
            return longArrayOf(0L, 0L, SLIDE_WIDTH_EMU, SLIDE_HEIGHT_EMU)
        }
        val slideRatio = SLIDE_WIDTH_EMU.toDouble() / SLIDE_HEIGHT_EMU.toDouble()
        val imgRatio = imgWidth.toDouble() / imgHeight.toDouble()
        val cx: Long
        val cy: Long
        if (imgRatio > slideRatio) {
            cx = SLIDE_WIDTH_EMU
            cy = (SLIDE_WIDTH_EMU / imgRatio).toLong().coerceAtLeast(1L)
        } else {
            cy = SLIDE_HEIGHT_EMU
            cx = (SLIDE_HEIGHT_EMU * imgRatio).toLong().coerceAtLeast(1L)
        }
        val offX = (SLIDE_WIDTH_EMU - cx) / 2L
        val offY = (SLIDE_HEIGHT_EMU - cy) / 2L
        return longArrayOf(offX, offY, cx, cy)
    }

    private data class PresentationInfo(
        val widthEmu: Long,
        val heightEmu: Long,
        val slidePaths: List<String>
    )

    private fun readPresentationStructure(zip: ZipFile): PresentationInfo {
        var widthEmu = SLIDE_WIDTH_EMU
        var heightEmu = SLIDE_HEIGHT_EMU
        val orderedSlides = mutableListOf<String>()

        val presEntry = zip.getEntry("ppt/presentation.xml")
        val presRels = parseRelationships(zip, "ppt/_rels/presentation.xml.rels", "ppt/")

        if (presEntry != null) {
            val doc = parseXml(zip, presEntry)
            val sldSz = doc.firstElementByLocalName("sldSz")
            if (sldSz != null) {
                widthEmu = sldSz.getAttribute("cx").toLongOrNull()?.takeIf { it > 0 } ?: widthEmu
                heightEmu = sldSz.getAttribute("cy").toLongOrNull()?.takeIf { it > 0 } ?: heightEmu
            }
            val sldIds = doc.elementsByLocalName("sldId")
            for (sldId in sldIds) {
                val rId = sldId.getAttributeByLocalName("id")
                val target = presRels[rId]
                if (target != null && zip.getEntry(target) != null) {
                    orderedSlides.add(target)
                }
            }
        }

        if (orderedSlides.isEmpty()) {
            val regex = Regex("""^ppt/slides/slide(\d+)\.xml$""")
            val discovered = zip.entries().asSequence()
                .mapNotNull { entry ->
                    val match = regex.matchEntire(entry.name)
                    if (match != null) match.groupValues[1].toInt() to entry.name else null
                }
                .sortedBy { it.first }
                .map { it.second }
                .toList()
            orderedSlides.addAll(discovered)
        }

        return PresentationInfo(widthEmu, heightEmu, orderedSlides)
    }

    private fun renderSlideOntoCanvas(
        zip: ZipFile,
        slidePath: String,
        canvas: Canvas,
        pageW: Int,
        pageH: Int,
        scaleX: Float,
        scaleY: Float,
        slideIndex: Int
    ) {
        val slideEntry = zip.getEntry(slidePath) ?: run {
            canvas.drawColor(Color.WHITE)
            return
        }
        val doc = parseXml(zip, slideEntry)
        val slideDir = slidePath.substringBeforeLast("/", "ppt/slides") + "/"
        val slideName = slidePath.substringAfterLast("/")
        val relsPath = "${slideDir}_rels/$slideName.rels"
        val rels = parseRelationships(zip, relsPath, slideDir)

        val bgColor = extractBackgroundColor(doc) ?: Color.WHITE
        canvas.drawColor(bgColor)

        val spTree = doc.firstElementByLocalName("spTree") ?: return
        val children = spTree.childElements()
        var fallbackY = pageH * 0.14f
        var drewAnything = false

        for (child in children) {
            when (child.localName) {
                "pic" -> {
                    if (drawPictureElement(zip, child, rels, canvas, scaleX, scaleY, pageW, pageH)) {
                        drewAnything = true
                    }
                }
                "sp" -> {
                    val consumedBottom = drawShapeElement(
                        shape = child,
                        canvas = canvas,
                        scaleX = scaleX,
                        scaleY = scaleY,
                        pageW = pageW,
                        pageH = pageH,
                        fallbackY = fallbackY
                    )
                    if (consumedBottom != null) {
                        fallbackY = max(fallbackY, consumedBottom + 14f)
                        drewAnything = true
                    }
                }
                "graphicFrame" -> {
                    if (drawTableElement(child, canvas, scaleX, scaleY, pageW, pageH)) {
                        drewAnything = true
                    }
                }
            }
        }

        if (!drewAnything) {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                textSize = 18f
            }
            canvas.drawText("Slide ${slideIndex + 1}", 48f, 64f, paint)
        }
    }

    private fun extractBackgroundColor(doc: org.w3c.dom.Document): Int? {
        val bg = doc.firstElementByLocalName("bg") ?: return null
        val srgb = bg.firstDescendantByLocalName("srgbClr") ?: return null
        return parseHexColor(srgb.getAttribute("val"))
    }

    private fun drawPictureElement(
        zip: ZipFile,
        pic: Element,
        rels: Map<String, String>,
        canvas: Canvas,
        scaleX: Float,
        scaleY: Float,
        pageW: Int,
        pageH: Int
    ): Boolean {
        val blip = pic.firstDescendantByLocalName("blip") ?: return false
        val embedId = blip.getAttributeByLocalName("embed") ?: return false
        val mediaPath = rels[embedId] ?: return false
        val mediaEntry = zip.getEntry(mediaPath) ?: return false

        val rect = extractTransformRect(pic, scaleX, scaleY)
            ?: RectF(0f, 0f, pageW.toFloat(), pageH.toFloat())

        val bitmap = zip.getInputStream(mediaEntry).use { input ->
            BitmapFactory.decodeStream(input)
        } ?: return false

        try {
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            canvas.drawBitmap(
                bitmap,
                Rect(0, 0, bitmap.width, bitmap.height),
                rect,
                paint
            )
            return true
        } finally {
            bitmap.recycle()
        }
    }

    private fun drawShapeElement(
        shape: Element,
        canvas: Canvas,
        scaleX: Float,
        scaleY: Float,
        pageW: Int,
        pageH: Int,
        fallbackY: Float
    ): Float? {
        val phType = shape.firstDescendantByLocalName("ph")?.getAttribute("type").orEmpty()
        val explicitRect = extractTransformRect(shape, scaleX, scaleY)
        val spPr = shape.firstDescendantByLocalName("spPr")
        val fillColor = spPr?.firstDirectChildByLocalName("solidFill")
            ?.firstDescendantByLocalName("srgbClr")
            ?.getAttribute("val")
            ?.let(::parseHexColor)

        val txBody = shape.firstDirectChildByLocalName("txBody")
        val paragraphs = txBody?.directChildrenByLocalName("p").orEmpty()
        val hasText = paragraphs.any { p ->
            p.descendantsByLocalName("t").any { it.textContent.isNotEmpty() }
        }

        if (fillColor == null && !hasText) return null

        val rect = explicitRect ?: when (phType) {
            "title", "ctrTitle" -> RectF(48f, pageH * 0.10f, pageW - 48f, pageH * 0.28f)
            "subTitle" -> RectF(48f, pageH * 0.30f, pageW - 48f, pageH * 0.48f)
            else -> RectF(48f, fallbackY.coerceAtMost(pageH - 96f), pageW - 48f, pageH - 36f)
        }

        if (fillColor != null) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = fillColor
            }
            canvas.drawRect(rect, fillPaint)
        }

        if (!hasText) return rect.bottom

        val defaultSizePt = when (phType) {
            "title", "ctrTitle" -> 28f
            "subTitle" -> 18f
            else -> 15f
        }
        val defaultBold = phType == "title" || phType == "ctrTitle"

        val padX = 8f
        val padY = 6f
        val availableWidth = max(40, (rect.width() - padX * 2).roundToInt())
        var cursorY = rect.top + padY

        canvas.save()
        canvas.clipRect(rect)
        for (p in paragraphs) {
            val runs = p.directChildrenByLocalName("r")
            val pPr = p.firstDirectChildByLocalName("pPr")
            val algn = pPr?.getAttribute("algn").orEmpty()
            val hasBullet = pPr?.firstDirectChildByLocalName("buChar") != null ||
                pPr?.firstDirectChildByLocalName("buAutoNum") != null
            val bulletChar = pPr?.firstDirectChildByLocalName("buChar")?.getAttribute("char") ?: "•"

            val sb = StringBuilder()
            if (hasBullet) sb.append("$bulletChar ")

            var fontSize = defaultSizePt
            var isBold = defaultBold
            var isItalic = false
            var textColor = Color.rgb(24, 28, 38)

            if (runs.isEmpty()) {
                p.descendantsByLocalName("t").forEach { sb.append(it.textContent) }
            } else {
                var styledCaptured = false
                for (run in runs) {
                    val rPr = run.firstDirectChildByLocalName("rPr")
                    if (!styledCaptured && rPr != null) {
                        rPr.getAttribute("sz").toIntOrNull()?.let { hundredthsPt ->
                            fontSize = (hundredthsPt / 100f).coerceIn(8f, 64f) * (pageW / 720f)
                        }
                        if (rPr.getAttribute("b") == "1" || rPr.getAttribute("b") == "true") {
                            isBold = true
                        }
                        if (rPr.getAttribute("i") == "1" || rPr.getAttribute("i") == "true") {
                            isItalic = true
                        }
                        rPr.firstDirectChildByLocalName("solidFill")
                            ?.firstDescendantByLocalName("srgbClr")
                            ?.getAttribute("val")
                            ?.let(::parseHexColor)
                            ?.let { textColor = it }
                        styledCaptured = true
                    }
                    run.directChildrenByLocalName("t").forEach { sb.append(it.textContent) }
                }
            }

            val lineText = sb.toString()
            if (lineText.isBlank()) {
                cursorY += fontSize * 0.7f
                continue
            }

            val style = when {
                isBold && isItalic -> Typeface.BOLD_ITALIC
                isBold -> Typeface.BOLD
                isItalic -> Typeface.ITALIC
                else -> Typeface.NORMAL
            }
            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = fontSize
                typeface = Typeface.create(Typeface.SANS_SERIF, style)
            }
            val alignment = when (algn) {
                "ctr" -> Layout.Alignment.ALIGN_CENTER
                "r" -> Layout.Alignment.ALIGN_OPPOSITE
                else -> Layout.Alignment.ALIGN_NORMAL
            }
            val staticLayout = StaticLayout.Builder
                .obtain(lineText, 0, lineText.length, textPaint, availableWidth)
                .setAlignment(alignment)
                .setLineSpacing(2f, 1.15f)
                .setIncludePad(false)
                .build()

            canvas.save()
            canvas.translate(rect.left + padX, cursorY)
            staticLayout.draw(canvas)
            canvas.restore()
            cursorY += staticLayout.height + fontSize * 0.35f
        }
        canvas.restore()
        return max(cursorY, rect.top + 32f)
    }

    private fun drawTableElement(
        graphicFrame: Element,
        canvas: Canvas,
        scaleX: Float,
        scaleY: Float,
        pageW: Int,
        pageH: Int
    ): Boolean {
        val tbl = graphicFrame.firstDescendantByLocalName("tbl") ?: return false
        val rows = tbl.directChildrenByLocalName("tr")
        if (rows.isEmpty()) return false

        val bounds = extractTransformRect(graphicFrame, scaleX, scaleY)
            ?: RectF(48f, pageH * 0.2f, pageW - 48f, pageH * 0.8f)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.rgb(190, 198, 212)
            strokeWidth = 1f
        }
        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.rgb(236, 240, 248)
        }

        val rowHeight = bounds.height() / rows.size.coerceAtLeast(1)
        rows.forEachIndexed { rowIdx, tr ->
            val cells = tr.directChildrenByLocalName("tc")
            val colCount = cells.size.coerceAtLeast(1)
            val colWidth = bounds.width() / colCount
            val top = bounds.top + rowIdx * rowHeight
            val bottom = top + rowHeight

            cells.forEachIndexed { colIdx, tc ->
                val left = bounds.left + colIdx * colWidth
                val right = left + colWidth
                val cellRect = RectF(left, top, right, bottom)
                if (rowIdx == 0) {
                    canvas.drawRect(cellRect, headerBgPaint)
                }
                canvas.drawRect(cellRect, borderPaint)

                val cellText = tc.descendantsByLocalName("t").joinToString(" ") { it.textContent }.trim()
                if (cellText.isNotEmpty()) {
                    val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(28, 32, 42)
                        textSize = 11f
                        typeface = Typeface.create(
                            Typeface.SANS_SERIF,
                            if (rowIdx == 0) Typeface.BOLD else Typeface.NORMAL
                        )
                    }
                    val layout = StaticLayout.Builder
                        .obtain(cellText, 0, cellText.length, tp, max(16, (colWidth - 8f).roundToInt()))
                        .setIncludePad(false)
                        .build()
                    canvas.save()
                    canvas.clipRect(cellRect)
                    canvas.translate(left + 4f, top + 4f)
                    layout.draw(canvas)
                    canvas.restore()
                }
            }
        }
        return true
    }

    private fun extractTransformRect(element: Element, scaleX: Float, scaleY: Float): RectF? {
        val xfrm = element.firstDescendantByLocalName("xfrm") ?: return null
        val off = xfrm.firstDirectChildByLocalName("off") ?: return null
        val ext = xfrm.firstDirectChildByLocalName("ext") ?: return null
        val x = off.getAttribute("x").toLongOrNull() ?: return null
        val y = off.getAttribute("y").toLongOrNull() ?: return null
        val cx = ext.getAttribute("cx").toLongOrNull() ?: return null
        val cy = ext.getAttribute("cy").toLongOrNull() ?: return null
        if (cx <= 0L || cy <= 0L) return null
        val left = x * scaleX
        val top = y * scaleY
        return RectF(left, top, left + cx * scaleX, top + cy * scaleY)
    }

    private fun parseRelationships(zip: ZipFile, relsPath: String, baseDir: String): Map<String, String> {
        val entry = zip.getEntry(relsPath) ?: return emptyMap()
        val doc = parseXml(zip, entry)
        val map = mutableMapOf<String, String>()
        for (rel in doc.elementsByLocalName("Relationship")) {
            val id = rel.getAttribute("Id")
            val target = rel.getAttribute("Target")
            if (id.isNotEmpty() && target.isNotEmpty()) {
                map[id] = resolveRelativePath(baseDir, target)
            }
        }
        return map
    }

    private fun resolveRelativePath(baseDir: String, target: String): String {
        val cleaned = target.replace("\\", "/")
        if (cleaned.startsWith("/")) return cleaned.removePrefix("/")
        val segments = (baseDir + cleaned).split("/").filter { it.isNotEmpty() && it != "." }
        val resolved = ArrayDeque<String>()
        for (seg in segments) {
            if (seg == "..") {
                if (resolved.isNotEmpty()) resolved.removeLast()
            } else {
                resolved.addLast(seg)
            }
        }
        return resolved.joinToString("/")
    }

    private fun parseXml(zip: ZipFile, entry: ZipEntry): org.w3c.dom.Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }
        return zip.getInputStream(entry).use { stream ->
            factory.newDocumentBuilder().parse(stream)
        }
    }

    private fun parseHexColor(hex: String?): Int? {
        val clean = hex?.trim()?.removePrefix("#") ?: return null
        if (clean.length != 6) return null
        return runCatching { Color.parseColor("#$clean") }.getOrNull()
    }

    private fun ZipOutputStream.putXml(entryName: String, xml: String) {
        putBytes(entryName, xml.toByteArray(StandardCharsets.UTF_8))
    }

    private fun ZipOutputStream.putBytes(entryName: String, bytes: ByteArray) {
        putNextEntry(ZipEntry(entryName))
        write(bytes)
        closeEntry()
    }

    private fun buildContentTypesXml(slideCount: Int): String {
        val overrides = buildString {
            for (i in 1..slideCount) {
                append("""<Override PartName="/ppt/slides/slide$i.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>""")
            }
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Default Extension="png" ContentType="image/png"/>
  <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
  <Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/>
  <Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/>
  <Override PartName="/ppt/theme/theme1.xml" ContentType="application/vnd.openxmlformats-officedocument.theme+xml"/>
  $overrides
</Types>"""
    }

    private fun buildRootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""

    private fun buildPresentationXml(slideCount: Int): String {
        val slideIdList = buildString {
            for (i in 1..slideCount) {
                val id = 255 + i
                val relId = "rId${i + 1}"
                append("""<p:sldId id="$id" r:id="$relId"/>""")
            }
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
                xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                saveSubsetFonts="1">
  <p:sldMasterIdLst>
    <p:sldMasterId id="2147483648" r:id="rId1"/>
  </p:sldMasterIdLst>
  <p:sldIdLst>$slideIdList</p:sldIdLst>
  <p:sldSz cx="$SLIDE_WIDTH_EMU" cy="$SLIDE_HEIGHT_EMU" type="screen16x9"/>
  <p:notesSz cx="6858000" cy="9144000"/>
</p:presentation>"""
    }

    private fun buildPresentationRelsXml(slideCount: Int): String {
        val slideRels = buildString {
            for (i in 1..slideCount) {
                append("""<Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide$i.xml"/>""")
            }
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/>
  $slideRels
</Relationships>"""
    }

    private fun buildSlideMasterXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldMaster xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
             xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
             xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld>
    <p:bg>
      <p:bgPr>
        <a:solidFill><a:srgbClr val="FFFFFF"/></a:solidFill>
        <a:effectLst/>
      </p:bgPr>
    </p:bg>
    <p:spTree>
      <p:nvGrpSpPr>
        <p:cNvPr id="1" name=""/>
        <p:cNvGrpSpPr/>
        <p:nvPr/>
      </p:nvGrpSpPr>
      <p:grpSpPr>
        <a:xfrm>
          <a:off x="0" y="0"/>
          <a:ext cx="0" cy="0"/>
          <a:chOff x="0" y="0"/>
          <a:chExt cx="0" cy="0"/>
        </a:xfrm>
      </p:grpSpPr>
    </p:spTree>
  </p:cSld>
  <p:clrMap bg1="lt1" tx1="dk1" bg2="lt2" tx2="dk2" accent1="accent1" accent2="accent2" accent3="accent3" accent4="accent4" accent5="accent5" accent6="accent6" hlink="hlink" folHlink="folHlink"/>
  <p:sldLayoutIdLst>
    <p:sldLayoutId id="2147483649" r:id="rId1"/>
  </p:sldLayoutIdLst>
</p:sldMaster>"""

    private fun buildSlideMasterRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="../theme/theme1.xml"/>
</Relationships>"""

    private fun buildSlideLayoutXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldLayout xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
             xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
             xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
             type="blank" preserve="1">
  <p:cSld name="Blank">
    <p:spTree>
      <p:nvGrpSpPr>
        <p:cNvPr id="1" name=""/>
        <p:cNvGrpSpPr/>
        <p:nvPr/>
      </p:nvGrpSpPr>
      <p:grpSpPr>
        <a:xfrm>
          <a:off x="0" y="0"/>
          <a:ext cx="0" cy="0"/>
          <a:chOff x="0" y="0"/>
          <a:chExt cx="0" cy="0"/>
        </a:xfrm>
      </p:grpSpPr>
    </p:spTree>
  </p:cSld>
  <p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr>
</p:sldLayout>"""

    private fun buildSlideLayoutRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/>
</Relationships>"""

    private fun buildThemeXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" name="PdfStudio Theme">
  <a:themeElements>
    <a:clrScheme name="PdfStudio">
      <a:dk1><a:srgbClr val="12151C"/></a:dk1>
      <a:lt1><a:srgbClr val="FFFFFF"/></a:lt1>
      <a:dk2><a:srgbClr val="1A1E28"/></a:dk2>
      <a:lt2><a:srgbClr val="F4F6FA"/></a:lt2>
      <a:accent1><a:srgbClr val="E13A4B"/></a:accent1>
      <a:accent2><a:srgbClr val="6366F1"/></a:accent2>
      <a:accent3><a:srgbClr val="14B8A6"/></a:accent3>
      <a:accent4><a:srgbClr val="F59E0B"/></a:accent4>
      <a:accent5><a:srgbClr val="F06A4B"/></a:accent5>
      <a:accent6><a:srgbClr val="3B82F6"/></a:accent6>
      <a:hlink><a:srgbClr val="6366F1"/></a:hlink>
      <a:folHlink><a:srgbClr val="94A0B8"/></a:folHlink>
    </a:clrScheme>
    <a:fontScheme name="Standard">
      <a:majorFont><a:latin typeface="Calibri"/><a:ea typeface=""/><a:cs typeface=""/></a:majorFont>
      <a:minorFont><a:latin typeface="Calibri"/><a:ea typeface=""/><a:cs typeface=""/></a:minorFont>
    </a:fontScheme>
    <a:fmtScheme name="Standard">
      <a:fillStyleLst>
        <a:solidFill><a:schemeClr val="phClr"/></a:solidFill>
        <a:solidFill><a:schemeClr val="phClr"/></a:solidFill>
        <a:solidFill><a:schemeClr val="phClr"/></a:solidFill>
      </a:fillStyleLst>
      <a:lnStyleLst>
        <a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln>
        <a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln>
        <a:ln w="9525"><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln>
      </a:lnStyleLst>
      <a:effectStyleLst>
        <a:effectStyle><a:effectLst/></a:effectStyle>
        <a:effectStyle><a:effectLst/></a:effectStyle>
        <a:effectStyle><a:effectLst/></a:effectStyle>
      </a:effectStyleLst>
      <a:bgFillStyleLst>
        <a:solidFill><a:schemeClr val="phClr"/></a:solidFill>
        <a:solidFill><a:schemeClr val="phClr"/></a:solidFill>
        <a:solidFill><a:schemeClr val="phClr"/></a:solidFill>
      </a:bgFillStyleLst>
    </a:fmtScheme>
  </a:themeElements>
</a:theme>"""

    private fun buildSlideXml(
        slideNumber: Int,
        offX: Long,
        offY: Long,
        extCx: Long,
        extCy: Long
    ): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
       xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
       xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld>
    <p:bg>
      <p:bgPr>
        <a:solidFill><a:srgbClr val="FFFFFF"/></a:solidFill>
        <a:effectLst/>
      </p:bgPr>
    </p:bg>
    <p:spTree>
      <p:nvGrpSpPr>
        <p:cNvPr id="1" name=""/>
        <p:cNvGrpSpPr/>
        <p:nvPr/>
      </p:nvGrpSpPr>
      <p:grpSpPr>
        <a:xfrm>
          <a:off x="0" y="0"/>
          <a:ext cx="0" cy="0"/>
          <a:chOff x="0" y="0"/>
          <a:chExt cx="0" cy="0"/>
        </a:xfrm>
      </p:grpSpPr>
      <p:pic>
        <p:nvPicPr>
          <p:cNvPr id="2" name="Page $slideNumber"/>
          <p:cNvPicPr><a:picLocks noChangeAspect="1"/></p:cNvPicPr>
          <p:nvPr/>
        </p:nvPicPr>
        <p:blipFill>
          <a:blip r:embed="rId2"/>
          <a:stretch><a:fillRect/></a:stretch>
        </p:blipFill>
        <p:spPr>
          <a:xfrm>
            <a:off x="$offX" y="$offY"/>
            <a:ext cx="$extCx" cy="$extCy"/>
          </a:xfrm>
          <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
        </p:spPr>
      </p:pic>
    </p:spTree>
  </p:cSld>
  <p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr>
</p:sld>"""

    private fun buildSlideRelsXml(slideNumber: Int): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/image$slideNumber.png"/>
</Relationships>"""
}

private fun org.w3c.dom.Document.firstElementByLocalName(name: String): Element? {
    val list = getElementsByTagNameNS("*", name)
    if (list.length > 0) return list.item(0) as? Element
    val plain = getElementsByTagName(name)
    return if (plain.length > 0) plain.item(0) as? Element else null
}

private fun org.w3c.dom.Document.elementsByLocalName(name: String): List<Element> {
    val list = getElementsByTagNameNS("*", name)
    val result = ArrayList<Element>(list.length)
    for (i in 0 until list.length) {
        (list.item(i) as? Element)?.let { result.add(it) }
    }
    return result
}

private fun Element.childElements(): List<Element> {
    val result = mutableListOf<Element>()
    var node = firstChild
    while (node != null) {
        if (node.nodeType == Node.ELEMENT_NODE) {
            result.add(node as Element)
        }
        node = node.nextSibling
    }
    return result
}

private fun Element.directChildrenByLocalName(name: String): List<Element> =
    childElements().filter { (it.localName ?: it.tagName.substringAfter(":")) == name }

private fun Element.firstDirectChildByLocalName(name: String): Element? =
    directChildrenByLocalName(name).firstOrNull()

private fun Element.descendantsByLocalName(name: String): List<Element> {
    val list = getElementsByTagNameNS("*", name)
    val result = ArrayList<Element>(list.length)
    for (i in 0 until list.length) {
        (list.item(i) as? Element)?.let { result.add(it) }
    }
    return result
}

private fun Element.firstDescendantByLocalName(name: String): Element? =
    descendantsByLocalName(name).firstOrNull()

private fun Element.getAttributeByLocalName(local: String): String? {
    val attrs = attributes ?: return null
    for (i in 0 until attrs.length) {
        val attr = attrs.item(i)
        val n = attr.localName ?: attr.nodeName.substringAfter(":")
        if (n == local) return attr.nodeValue
    }
    return null
}
