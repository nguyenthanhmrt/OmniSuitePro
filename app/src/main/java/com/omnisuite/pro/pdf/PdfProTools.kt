package com.omnisuite.pro.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

enum class PdfCompressLevel(val labelVi: String, val scale: Float, val jpegQuality: Int) {
    LIGHT("Nhẹ (Giữ nét cao)", 1.5f, 82),
    MEDIUM("Vừa (Cân bằng Zalo/Email)", 1.15f, 65),
    HIGH("Nén sâu (Siêu nhẹ)", 0.85f, 45)
}

data class PdfPageOp(
    val sourceIndex: Int,
    val rotationDeg: Int = 0
)

enum class ScanFilterMode(val labelVi: String) {
    ORIGINAL("Ảnh gốc"),
    MAGIC_ENHANCE("Tăng nét Magic"),
    BW_DOCUMENT("Trắng đen Scan"),
    GRAYSCALE("Xám tài liệu")
}

data class ScannedPageItem(
    val file: File,
    val filter: ScanFilterMode = ScanFilterMode.MAGIC_ENHANCE,
    val rotationDeg: Int = 0
)

object PdfProTools {

    /**
     * Chèn Watermark bản quyền chéo trang lên toàn bộ các trang PDF.
     */
    suspend fun addWatermark(
        sourcePdf: File,
        watermarkText: String,
        alphaPercent: Int,
        colorHex: String,
        outputPdf: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanText = watermarkText.trim().ifBlank { "OMNISUITE PRO" }
            outputPdf.parentFile?.mkdirs()
            val outDoc = PdfDocument()
            val wmColor = runCatching { Color.parseColor(colorHex) }.getOrDefault(Color.parseColor("#EF4444"))
            val alpha = (alphaPercent.coerceIn(10, 80) * 255) / 100

            ParcelFileDescriptor.open(sourcePdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { src ->
                            val bmpW = (src.width * 2).coerceIn(595, 1600)
                            val bmpH = (src.height * 2).coerceIn(595, 2200)
                            val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(Color.WHITE)
                            src.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                            val outPage = outDoc.startPage(PdfDocument.PageInfo.Builder(src.width, src.height, i + 1).create())
                            val canvas = outPage.canvas
                            canvas.drawBitmap(bmp, null, RectF(0f, 0f, src.width.toFloat(), src.height.toFloat()), null)
                            bmp.recycle()

                            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = wmColor
                                this.alpha = alpha
                                textSize = (src.width * 0.085f).coerceIn(28f, 64f)
                                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                                textAlign = Paint.Align.CENTER
                            }
                            canvas.save()
                            canvas.translate(src.width / 2f, src.height / 2f)
                            canvas.rotate(-35f)
                            canvas.drawText(cleanText, 0f, -src.height * 0.22f, paint)
                            canvas.drawText(cleanText, 0f, 0f, paint)
                            canvas.drawText(cleanText, 0f, src.height * 0.22f, paint)
                            canvas.restore()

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

    /**
     * Nén giảm dung lượng PDF theo 3 cấp độ.
     */
    suspend fun compressPdf(
        sourcePdf: File,
        level: PdfCompressLevel,
        outputPdf: File
    ): Result<Pair<File, String>> = withContext(Dispatchers.IO) {
        runCatching {
            outputPdf.parentFile?.mkdirs()
            val outDoc = PdfDocument()
            ParcelFileDescriptor.open(sourcePdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { src ->
                            val w = (src.width * level.scale).toInt().coerceIn(360, 1400)
                            val h = (src.height * level.scale).toInt().coerceIn(480, 1900)
                            val rawBmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
                            Canvas(rawBmp).drawColor(Color.WHITE)
                            src.render(rawBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val baos = ByteArrayOutputStream()
                            rawBmp.compress(Bitmap.CompressFormat.JPEG, level.jpegQuality, baos)
                            rawBmp.recycle()
                            val compressedBytes = baos.toByteArray()
                            val jpegBmp = BitmapFactory.decodeByteArray(compressedBytes, 0, compressedBytes.size)

                            val outPage = outDoc.startPage(PdfDocument.PageInfo.Builder(src.width, src.height, i + 1).create())
                            if (jpegBmp != null) {
                                outPage.canvas.drawBitmap(jpegBmp, null, RectF(0f, 0f, src.width.toFloat(), src.height.toFloat()), null)
                                jpegBmp.recycle()
                            }
                            outDoc.finishPage(outPage)
                        }
                    }
                }
            }
            FileOutputStream(outputPdf).use { outDoc.writeTo(it) }
            outDoc.close()
            val savedPct = if (sourcePdf.length() > 0L) {
                (((sourcePdf.length() - outputPdf.length()).toDouble() / sourcePdf.length()) * 100.0).toInt()
            } else 0
            val summary = if (savedPct > 0) "Giảm ~$savedPct%" else "Đã tối ưu hóa"
            outputPdf to summary
        }
    }

    /**
     * Sắp xếp lại thứ tự, xoay 90°/180°/270° và xóa trang PDF.
     */
    suspend fun rebuildPages(
        sourcePdf: File,
        ops: List<PdfPageOp>,
        outputPdf: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(ops.isNotEmpty()) { "Tài liệu phải còn ít nhất 1 trang" }
            outputPdf.parentFile?.mkdirs()
            val outDoc = PdfDocument()
            var outPageNo = 1
            ParcelFileDescriptor.open(sourcePdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (op in ops) {
                        if (op.sourceIndex !in 0 until renderer.pageCount) continue
                        renderer.openPage(op.sourceIndex).use { src ->
                            val bmpW = (src.width * 2).coerceIn(595, 1600)
                            val bmpH = (src.height * 2).coerceIn(595, 2200)
                            val raw = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                            Canvas(raw).drawColor(Color.WHITE)
                            src.render(raw, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                            val rot = ((op.rotationDeg % 360) + 360) % 360
                            val finalBmp = if (rot != 0) {
                                val m = Matrix().apply { postRotate(rot.toFloat()) }
                                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true).also { raw.recycle() }
                            } else raw

                            val swap = rot == 90 || rot == 270
                            val pw = if (swap) src.height else src.width
                            val ph = if (swap) src.width else src.height
                            val outPage = outDoc.startPage(PdfDocument.PageInfo.Builder(pw, ph, outPageNo++).create())
                            outPage.canvas.drawBitmap(finalBmp, null, RectF(0f, 0f, pw.toFloat(), ph.toFloat()), null)
                            finalBmp.recycle()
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

    /**
     * Áp bộ lọc máy quét tài liệu (Magic Enhance / Trắng Đen Scan / Xám) và xuất PDF A4 nhiều trang.
     */
    suspend fun compileScannedPdf(
        pages: List<ScannedPageItem>,
        outputPdf: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(pages.isNotEmpty()) { "Chưa có trang quét nào" }
            outputPdf.parentFile?.mkdirs()
            val pdf = PdfDocument()
            val pageW = 595
            val pageH = 842
            val margin = 20f
            var num = 1

            for (scan in pages) {
                if (!scan.file.exists()) continue
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(scan.file.absolutePath, bounds)
                val sample = (maxOf(bounds.outWidth, bounds.outHeight) / 1800).coerceAtLeast(1)
                var bmp = BitmapFactory.decodeFile(scan.file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                    ?: continue

                if (scan.rotationDeg % 360 != 0) {
                    val m = Matrix().apply { postRotate(scan.rotationDeg.toFloat()) }
                    val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                    bmp.recycle()
                    bmp = rotated
                }

                val filtered = applyScanFilter(bmp, scan.filter)
                if (filtered !== bmp) bmp.recycle()

                val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, num++).create())
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                val availW = pageW - margin * 2
                val availH = pageH - margin * 2
                val ratio = minOf(availW / filtered.width, availH / filtered.height)
                val dw = filtered.width * ratio
                val dh = filtered.height * ratio
                val left = (pageW - dw) / 2f
                val top = (pageH - dh) / 2f
                canvas.drawBitmap(filtered, null, RectF(left, top, left + dw, top + dh), null)

                pdf.finishPage(page)
                filtered.recycle()
            }

            FileOutputStream(outputPdf).use { pdf.writeTo(it) }
            pdf.close()
            outputPdf
        }
    }

    fun applyScanFilter(src: Bitmap, mode: ScanFilterMode): Bitmap {
        if (mode == ScanFilterMode.ORIGINAL) return src
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cm = when (mode) {
            ScanFilterMode.ORIGINAL -> ColorMatrix()
            ScanFilterMode.GRAYSCALE -> ColorMatrix().apply { setSaturation(0f) }
            ScanFilterMode.MAGIC_ENHANCE -> {
                val c = 1.45f
                val t = (-0.5f * c + 0.5f) * 255f + 16f
                ColorMatrix(
                    floatArrayOf(
                        c, 0f, 0f, 0f, t,
                        0f, c, 0f, 0f, t,
                        0f, 0f, c, 0f, t,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
            ScanFilterMode.BW_DOCUMENT -> {
                val gray = ColorMatrix().apply { setSaturation(0f) }
                val c = 2.6f
                val t = (-0.5f * c + 0.5f) * 255f + 22f
                val contrast = ColorMatrix(
                    floatArrayOf(
                        c, 0f, 0f, 0f, t,
                        0f, c, 0f, 0f, t,
                        0f, 0f, c, 0f, t,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                gray.postConcat(contrast)
                gray
            }
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { colorFilter = ColorMatrixColorFilter(cm) }
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }
}
