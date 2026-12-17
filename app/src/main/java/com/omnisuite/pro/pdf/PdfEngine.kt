package com.omnisuite.pro.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class AnnotationTool(val labelVi: String) {
    NONE("Xem"),
    PEN("Bút vẽ"),
    HIGHLIGHT("Đánh dấu"),
    NOTE("Ghi chú"),
    SIGNATURE("Ký tên")
}

data class NormalizedPoint(val x: Float, val y: Float)

data class PdfStrokeAnnotation(
    val points: List<NormalizedPoint>,
    val colorArgb: Int,
    val widthRatio: Float,
    val isHighlighter: Boolean
)

data class PdfTextNoteAnnotation(
    val xRatio: Float,
    val yRatio: Float,
    val text: String,
    val colorArgb: Int
)

data class PdfSignaturePlacement(
    val strokes: List<List<NormalizedPoint>>, // normalized 0..1 inside signature box
    val xRatio: Float,
    val yRatio: Float,
    val widthRatio: Float = 0.28f,
    val heightRatio: Float = 0.10f,
    val colorArgb: Int = Color.parseColor("#0F172A")
)

data class PageAnnotations(
    val strokes: List<PdfStrokeAnnotation> = emptyList(),
    val notes: List<PdfTextNoteAnnotation> = emptyList(),
    val signatures: List<PdfSignaturePlacement> = emptyList()
)

object PdfEngine {

    suspend fun getPageCount(pdfFile: File): Int = withContext(Dispatchers.IO) {
        runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { it.pageCount }
            }
        }.getOrDefault(0)
    }

    suspend fun renderPage(pdfFile: File, pageIndex: Int, targetWidthPx: Int = 1440): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        if (pageIndex !in 0 until renderer.pageCount) return@runCatching null
                        renderer.openPage(pageIndex).use { page ->
                            val scale = targetWidthPx.toFloat() / page.width.coerceAtLeast(1)
                            val w = (page.width * scale).toInt().coerceIn(200, 2400)
                            val h = (page.height * scale).toInt().coerceIn(200, 3400)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(bmp)
                            canvas.drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bmp
                        }
                    }
                }
            }.getOrNull()
        }

    /**
     * Xuất PDF mới đã gộp nét vẽ, highlight, ghi chú và chữ ký lên các trang gốc.
     */
    suspend fun saveAnnotatedPdf(
        sourcePdf: File,
        annotationsByPage: Map<Int, PageAnnotations>,
        outputPdf: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            outputPdf.parentFile?.mkdirs()
            val outDoc = PdfDocument()
            ParcelFileDescriptor.open(sourcePdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { srcPage ->
                            val renderScale = 2f
                            val bmpW = (srcPage.width * renderScale).toInt().coerceIn(595, 1800)
                            val bmpH = (srcPage.height * renderScale).toInt().coerceIn(595, 2500)
                            val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(Color.WHITE)
                            srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                            val pageInfo = PdfDocument.PageInfo.Builder(srcPage.width, srcPage.height, i + 1).create()
                            val outPage = outDoc.startPage(pageInfo)
                            val canvas = outPage.canvas
                            canvas.drawBitmap(bmp, null, RectF(0f, 0f, srcPage.width.toFloat(), srcPage.height.toFloat()), null)
                            bmp.recycle()

                            annotationsByPage[i]?.let { ann ->
                                drawAnnotationsOnCanvas(canvas, srcPage.width.toFloat(), srcPage.height.toFloat(), ann)
                            }
                            outDoc.finishPage(outPage)
                        }
                    }
                }
            }
            FileOutputStream(outputPdf).use { outDoc.writeTo(it) }
            outDoc.close()
            outputPdf
        }
    }

    private fun drawAnnotationsOnCanvas(canvas: Canvas, w: Float, h: Float, ann: PageAnnotations) {
        for (stroke in ann.strokes) {
            if (stroke.points.size < 2) continue
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = stroke.colorArgb
                alpha = if (stroke.isHighlighter) 95 else 255
                style = Paint.Style.STROKE
                strokeWidth = (stroke.widthRatio * w).coerceAtLeast(1.5f)
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val path = Path().apply {
                moveTo(stroke.points.first().x * w, stroke.points.first().y * h)
                for (pt in stroke.points.drop(1)) lineTo(pt.x * w, pt.y * h)
            }
            canvas.drawPath(path, paint)
        }

        for (note in ann.notes) {
            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FEF08A") }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = note.colorArgb
                textSize = (w * 0.022f).coerceIn(10f, 18f)
            }
            val x = note.xRatio * w
            val y = note.yRatio * h
            val tw = textPaint.measureText(note.text)
            canvas.drawRoundRect(x - 6f, y - textPaint.textSize - 4f, x + tw + 8f, y + 6f, 6f, 6f, bg)
            canvas.drawText(note.text, x, y, textPaint)
        }

        for (sig in ann.signatures) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = sig.colorArgb
                style = Paint.Style.STROKE
                strokeWidth = (w * 0.0045f).coerceAtLeast(1.8f)
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val left = sig.xRatio * w
            val top = sig.yRatio * h
            val boxW = sig.widthRatio * w
            val boxH = sig.heightRatio * h
            for (stroke in sig.strokes) {
                if (stroke.size < 2) continue
                val path = Path().apply {
                    moveTo(left + stroke.first().x * boxW, top + stroke.first().y * boxH)
                    for (pt in stroke.drop(1)) lineTo(left + pt.x * boxW, top + pt.y * boxH)
                }
                canvas.drawPath(path, paint)
            }
        }
    }

    /**
     * Ghép nhiều tệp PDF thành 1 tệp PDF duy nhất.
     */
    suspend fun mergePdfs(inputFiles: List<File>, outputPdf: File): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(inputFiles.size >= 2) { "Cần chọn ít nhất 2 tệp PDF để ghép" }
            outputPdf.parentFile?.mkdirs()
            val outDoc = PdfDocument()
            var pageNo = 1
            for (file in inputFiles) {
                if (!file.exists()) continue
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        for (i in 0 until renderer.pageCount) {
                            renderer.openPage(i).use { src ->
                                val bmpW = (src.width * 2).coerceIn(595, 1600)
                                val bmpH = (src.height * 2).coerceIn(595, 2200)
                                val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                                Canvas(bmp).drawColor(Color.WHITE)
                                src.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                                val outPage = outDoc.startPage(PdfDocument.PageInfo.Builder(src.width, src.height, pageNo++).create())
                                outPage.canvas.drawBitmap(bmp, null, RectF(0f, 0f, src.width.toFloat(), src.height.toFloat()), null)
                                outDoc.finishPage(outPage)
                                bmp.recycle()
                            }
                        }
                    }
                }
            }
            FileOutputStream(outputPdf).use { outDoc.writeTo(it) }
            outDoc.close()
            outputPdf
        }
    }

    /**
     * Tách trang PDF theo chuỗi ví dụ: "1-3, 5, 7-9" (1-based).
     */
    suspend fun splitPdf(sourcePdf: File, rangeSpec: String, outputPdf: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                outputPdf.parentFile?.mkdirs()
                val outDoc = PdfDocument()
                ParcelFileDescriptor.open(sourcePdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val pages = parsePageRanges(rangeSpec, renderer.pageCount)
                        require(pages.isNotEmpty()) { "Dải trang không hợp lệ (tổng ${renderer.pageCount} trang)" }
                        var pageNo = 1
                        for (idx in pages) {
                            renderer.openPage(idx).use { src ->
                                val bmpW = (src.width * 2).coerceIn(595, 1600)
                                val bmpH = (src.height * 2).coerceIn(595, 2200)
                                val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                                Canvas(bmp).drawColor(Color.WHITE)
                                src.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                val outPage = outDoc.startPage(PdfDocument.PageInfo.Builder(src.width, src.height, pageNo++).create())
                                outPage.canvas.drawBitmap(bmp, null, RectF(0f, 0f, src.width.toFloat(), src.height.toFloat()), null)
                                outDoc.finishPage(outPage)
                                bmp.recycle()
                            }
                        }
                    }
                }
                FileOutputStream(outputPdf).use { outDoc.writeTo(it) }
                outDoc.close()
                outputPdf
            }
        }

    fun parsePageRanges(spec: String, totalPages: Int): List<Int> {
        val result = linkedSetOf<Int>()
        for (token in spec.split(",", ";")) {
            val part = token.trim()
            if (part.isEmpty()) continue
            if (part.contains("-")) {
                val bounds = part.split("-")
                val s = (bounds.getOrNull(0)?.trim()?.toIntOrNull() ?: continue).coerceIn(1, totalPages)
                val e = (bounds.getOrNull(1)?.trim()?.toIntOrNull() ?: continue).coerceIn(1, totalPages)
                val range = if (s <= e) s..e else e..s
                range.forEach { result.add(it - 1) }
            } else {
                val p = part.toIntOrNull() ?: continue
                if (p in 1..totalPages) result.add(p - 1)
            }
        }
        return result.toList()
    }

    /**
     * Chuyển danh sách ảnh sang tệp PDF chuẩn A4.
     */
    suspend fun imagesToPdf(imageFiles: List<File>, outputPdf: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(imageFiles.isNotEmpty()) { "Vui lòng chọn ít nhất 1 ảnh" }
                outputPdf.parentFile?.mkdirs()
                val pdf = PdfDocument()
                val pageW = 595
                val pageH = 842
                val margin = 24f
                var pageNo = 1

                for (img in imageFiles) {
                    if (!img.exists()) continue
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(img.absolutePath, opts)
                    val sample = calculateInSampleSize(opts.outWidth, opts.outHeight, 1600, 2200)
                    val bmp = BitmapFactory.decodeFile(img.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                        ?: continue

                    val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo++).create())
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)

                    val availW = pageW - margin * 2
                    val availH = pageH - margin * 2
                    val ratio = minOf(availW / bmp.width, availH / bmp.height)
                    val drawW = bmp.width * ratio
                    val drawH = bmp.height * ratio
                    val left = (pageW - drawW) / 2f
                    val top = (pageH - drawH) / 2f
                    canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), null)

                    pdf.finishPage(page)
                    bmp.recycle()
                }
                FileOutputStream(outputPdf).use { pdf.writeTo(it) }
                pdf.close()
                outputPdf
            }
        }

    /**
     * Xuất trang PDF ra ảnh PNG sắc nét.
     */
    suspend fun exportPageToPng(sourcePdf: File, pageIndex: Int, outPng: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bmp = renderPage(sourcePdf, pageIndex, targetWidthPx = 1800)
                    ?: error("Không thể xuất ảnh từ trang ${pageIndex + 1}")
                outPng.parentFile?.mkdirs()
                FileOutputStream(outPng).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
                bmp.recycle()
                outPng
            }
        }

    private fun calculateInSampleSize(rawW: Int, rawH: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (rawH > reqH || rawW > reqW) {
            val halfH = rawH / 2
            val halfW = rawW / 2
            while (halfH / inSampleSize >= reqH && halfW / inSampleSize >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}
