package com.omnisuite.pro.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.media.MediaScannerConnection
import android.os.Build
import androidx.compose.ui.graphics.ColorFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

enum class PhotoFilterPreset(val labelVi: String) {
    ORIGINAL("Gốc"),
    VIVID("Sống động"),
    HDR("HDR Sắc nét"),
    FILM("Phim cổ"),
    WARM("Ấm áp"),
    COOL("Mát lạnh"),
    PASTEL("Pastel dịu"),
    CYBERPUNK("Cyberpunk"),
    BW("Đen trắng"),
    BW_DRAMATIC("B&W Kịch tính")
}

data class PhotoAdjustments(
    val brightness: Float = 0f,    // -0.5 .. +0.5
    val contrast: Float = 1f,      // 0.5 .. 1.8
    val saturation: Float = 1f,    // 0.0 .. 2.0
    val warmth: Float = 0f,        // -0.4 .. +0.4
    val exposure: Float = 0f       // -0.5 .. +0.5
) {
    fun isDefault(): Boolean =
        brightness == 0f && contrast == 1f && saturation == 1f && warmth == 0f && exposure == 0f
}

/**
 * Khung cắt ảnh chuẩn hóa 0..1 trên toàn ảnh đã xoay/lật.
 */
data class PhotoCropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    fun isFull(): Boolean = left <= 0.005f && top <= 0.005f && right >= 0.995f && bottom >= 0.995f
    fun normalized(): PhotoCropRect {
        val l = left.coerceIn(0f, 0.9f)
        val t = top.coerceIn(0f, 0.9f)
        val r = right.coerceIn((l + 0.08f).coerceAtMost(1f), 1f)
        val b = bottom.coerceIn((t + 0.08f).coerceAtMost(1f), 1f)
        return PhotoCropRect(l, t, r, b)
    }
}

enum class PhotoMarkupKind(val labelVi: String) {
    FREEHAND("Bút vẽ"),
    ARROW("Mũi tên"),
    RECT("Khung vuông"),
    OVAL("Khoanh tròn"),
    MOSAIC_BLUR("Che mờ CCCD")
}

data class PhotoMarkupStroke(
    val id: String = UUID.randomUUID().toString(),
    val kind: PhotoMarkupKind,
    val points: List<Pair<Float, Float>>, // normalized 0..1 relative to displayed image
    val colorArgb: Int,
    val widthRatio: Float = 0.008f
)

data class PhotoTextOverlay(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val xRatio: Float = 0.5f,
    val yRatio: Float = 0.5f,
    val colorArgb: Int = Color.WHITE,
    val bgArgb: Int? = Color.parseColor("#B30F172A"),
    val sizeRatio: Float = 0.045f
)

enum class CollageLayout(val labelVi: String) {
    GRID("Lưới cân đối"),
    HORIZONTAL("Xếp ngang"),
    VERTICAL("Xếp dọc"),
    HERO_LEFT("1 Lớn + Phụ")
}

/**
 * Động cơ chỉnh sửa ảnh chuyên sâu & Ghép ảnh (Collage) thuần Kotlin + Android Graphics.
 */
object PhotoEditorEngine {

    fun buildAndroidColorMatrix(filter: PhotoFilterPreset, adj: PhotoAdjustments): ColorMatrix {
        val result = ColorMatrix()

        // 1. Filter preset matrix
        val presetMatrix = when (filter) {
            PhotoFilterPreset.ORIGINAL -> ColorMatrix()
            PhotoFilterPreset.VIVID -> ColorMatrix().apply { setSaturation(1.48f) }
            PhotoFilterPreset.HDR -> ColorMatrix(
                floatArrayOf(
                    1.22f, 0f, 0f, 0f, -14f,
                    0f, 1.22f, 0f, 0f, -14f,
                    0f, 0f, 1.22f, 0f, -14f,
                    0f, 0f, 0f, 1f, 0f
                )
            ).apply { postConcat(ColorMatrix().apply { setSaturation(1.25f) }) }
            PhotoFilterPreset.FILM -> ColorMatrix(
                floatArrayOf(
                    0.96f, 0.16f, 0.08f, 0f, 10f,
                    0.06f, 0.90f, 0.08f, 0f, 6f,
                    0.06f, 0.10f, 0.72f, 0f, 4f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            PhotoFilterPreset.WARM -> ColorMatrix(
                floatArrayOf(
                    1.14f, 0f, 0f, 0f, 8f,
                    0f, 1.03f, 0f, 0f, 3f,
                    0f, 0f, 0.86f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            PhotoFilterPreset.COOL -> ColorMatrix(
                floatArrayOf(
                    0.88f, 0f, 0f, 0f, 0f,
                    0f, 1.01f, 0f, 0f, 4f,
                    0f, 0f, 1.22f, 0f, 14f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            PhotoFilterPreset.PASTEL -> ColorMatrix(
                floatArrayOf(
                    0.92f, 0.06f, 0.06f, 0f, 22f,
                    0.05f, 0.92f, 0.06f, 0f, 18f,
                    0.06f, 0.05f, 0.96f, 0f, 22f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            PhotoFilterPreset.CYBERPUNK -> ColorMatrix(
                floatArrayOf(
                    1.18f, 0f, 0.14f, 0f, -8f,
                    0f, 0.92f, 0.16f, 0f, 4f,
                    0.18f, 0f, 1.32f, 0f, 16f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            PhotoFilterPreset.BW -> ColorMatrix().apply { setSaturation(0f) }
            PhotoFilterPreset.BW_DRAMATIC -> ColorMatrix().apply {
                setSaturation(0f)
                postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.38f, 0f, 0f, 0f, -45f,
                            0f, 1.38f, 0f, 0f, -45f,
                            0f, 0f, 1.38f, 0f, -45f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
        }
        result.postConcat(presetMatrix)

        // 2. Saturation
        if (adj.saturation != 1f) {
            result.postConcat(ColorMatrix().apply { setSaturation(adj.saturation.coerceIn(0f, 2f)) })
        }

        // 3. Exposure + Contrast + Brightness
        val expScale = 1f + adj.exposure * 0.85f
        val c = adj.contrast.coerceIn(0.4f, 2.0f) * expScale
        val translate = (-0.5f * adj.contrast + 0.5f) * 255f + adj.brightness * 180f
        if (c != 1f || translate != 0f) {
            result.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        c, 0f, 0f, 0f, translate,
                        0f, c, 0f, 0f, translate,
                        0f, 0f, c, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        // 4. Warmth (shift R/B balance)
        if (adj.warmth != 0f) {
            val w = adj.warmth.coerceIn(-0.45f, 0.45f)
            result.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        1f + w * 0.45f, 0f, 0f, 0f, w * 22f,
                        0f, 1f + w * 0.1f, 0f, 0f, 0f,
                        0f, 0f, 1f - w * 0.45f, 0f, -w * 22f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        return result
    }

    fun buildComposeColorFilter(filter: PhotoFilterPreset, adj: PhotoAdjustments): ColorFilter? {
        if (filter == PhotoFilterPreset.ORIGINAL && adj.isDefault()) return null
        val cm = buildAndroidColorMatrix(filter, adj)
        return ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(cm.array))
    }

    /**
     * Kết xuất ảnh hoàn chỉnh: Xoay 90° + Xoay nghiêng mịn + Lật + Cắt 4 góc + Bộ lọc/Chỉnh màu
     * + Cọ Che mờ Mosaic thật + Vẽ tay/Mũi tên/Khung + Chèn chữ + Thu nhỏ kích thước (Resize).
     */
    fun renderEditedBitmap(
        src: Bitmap,
        rotation90: Float,
        straightenDeg: Float,
        flipH: Boolean,
        flipV: Boolean,
        crop: PhotoCropRect,
        filter: PhotoFilterPreset,
        adjustments: PhotoAdjustments,
        strokes: List<PhotoMarkupStroke>,
        texts: List<PhotoTextOverlay>,
        maxDimPx: Int = 0
    ): Bitmap {
        // Step 1: Rotate & Flip
        val totalAngle = rotation90 + straightenDeg
        val transformed = if (totalAngle != 0f || flipH || flipV) {
            val m = Matrix().apply {
                if (flipH || flipV) postScale(if (flipH) -1f else 1f, if (flipV) -1f else 1f)
                if (totalAngle != 0f) postRotate(totalAngle)
            }
            Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
        } else {
            src.copy(Bitmap.Config.ARGB_8888, true)
        }

        // Step 2: Color Matrix Filter + Adjustments (on full transformed frame before markup)
        val colored = Bitmap.createBitmap(transformed.width, transformed.height, Bitmap.Config.ARGB_8888)
        val cCanvas = Canvas(colored)
        val cPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (filter != PhotoFilterPreset.ORIGINAL || !adjustments.isDefault()) {
            cPaint.colorFilter = ColorMatrixColorFilter(buildAndroidColorMatrix(filter, adjustments))
        }
        cCanvas.drawBitmap(transformed, 0f, 0f, cPaint)
        if (transformed !== src) transformed.recycle()

        val w = colored.width.toFloat()
        val h = colored.height.toFloat()

        // Step 3: True Mosaic/Pixelate Blur Strokes (irreversibly hides sensitive info!)
        val mosaicStrokes = strokes.filter { it.kind == PhotoMarkupKind.MOSAIC_BLUR }
        if (mosaicStrokes.isNotEmpty()) {
            applyMosaicStrokes(colored, mosaicStrokes)
        }

        // Step 4: Draw Vector Markup Strokes (Freehand / Arrow / Rect / Oval)
        strokes.filter { it.kind != PhotoMarkupKind.MOSAIC_BLUR }.forEach { st ->
            if (st.points.size < 2) return@forEach
            val strokePx = (st.widthRatio * min(w, h)).coerceAtLeast(4f)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.colorArgb
                style = Paint.Style.STROKE
                strokeWidth = strokePx
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val p0 = st.points.first()
            val pLast = st.points.last()
            when (st.kind) {
                PhotoMarkupKind.FREEHAND -> {
                    val path = Path().apply {
                        moveTo(p0.first * w, p0.second * h)
                        st.points.drop(1).forEach { lineTo(it.first * w, it.second * h) }
                    }
                    cCanvas.drawPath(path, paint)
                }
                PhotoMarkupKind.RECT -> {
                    val r = RectF(
                        min(p0.first, pLast.first) * w,
                        min(p0.second, pLast.second) * h,
                        max(p0.first, pLast.first) * w,
                        max(p0.second, pLast.second) * h
                    )
                    cCanvas.drawRoundRect(r, strokePx, strokePx, paint)
                }
                PhotoMarkupKind.OVAL -> {
                    val r = RectF(
                        min(p0.first, pLast.first) * w,
                        min(p0.second, pLast.second) * h,
                        max(p0.first, pLast.first) * w,
                        max(p0.second, pLast.second) * h
                    )
                    cCanvas.drawOval(r, paint)
                }
                PhotoMarkupKind.ARROW -> {
                    val sx = p0.first * w
                    val sy = p0.second * h
                    val ex = pLast.first * w
                    val ey = pLast.second * h
                    cCanvas.drawLine(sx, sy, ex, ey, paint)
                    val angle = atan2((ey - sy).toDouble(), (ex - sx).toDouble())
                    val headLen = (strokePx * 4.2f).coerceAtLeast(24f)
                    val a1 = angle - Math.PI / 6.0
                    val a2 = angle + Math.PI / 6.0
                    cCanvas.drawLine(ex, ey, (ex - headLen * cos(a1)).toFloat(), (ey - headLen * sin(a1)).toFloat(), paint)
                    cCanvas.drawLine(ex, ey, (ex - headLen * cos(a2)).toFloat(), (ey - headLen * sin(a2)).toFloat(), paint)
                }
                PhotoMarkupKind.MOSAIC_BLUR -> Unit
            }
        }

        // Step 5: Draw Text Overlays
        texts.forEach { t ->
            if (t.text.isBlank()) return@forEach
            val textPx = (t.sizeRatio * min(w, h)).coerceIn(22f, 160f)
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = t.colorArgb
                textSize = textPx
                isFakeBoldText = true
                textAlign = Paint.Align.CENTER
            }
            val cx = t.xRatio * w
            val cy = t.yRatio * h
            val bounds = Rect()
            textPaint.getTextBounds(t.text, 0, t.text.length, bounds)
            val padX = textPx * 0.45f
            val padY = textPx * 0.30f
            if (t.bgArgb != null) {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = t.bgArgb
                    style = Paint.Style.FILL
                }
                val bgRect = RectF(
                    cx - bounds.width() / 2f - padX,
                    cy - bounds.height() / 2f - padY,
                    cx + bounds.width() / 2f + padX,
                    cy + bounds.height() / 2f + padY
                )
                cCanvas.drawRoundRect(bgRect, textPx * 0.28f, textPx * 0.28f, bgPaint)
            }
            cCanvas.drawText(t.text, cx, cy + bounds.height() / 2f - bounds.bottom * 0.4f, textPaint)
        }

        // Step 6: Crop (4-corner rect)
        val normCrop = crop.normalized()
        val cropped = if (!normCrop.isFull()) {
            val cl = (normCrop.left * colored.width).roundToInt().coerceIn(0, colored.width - 1)
            val ct = (normCrop.top * colored.height).roundToInt().coerceIn(0, colored.height - 1)
            val cw = ((normCrop.right - normCrop.left) * colored.width).roundToInt().coerceIn(1, colored.width - cl)
            val ch = ((normCrop.bottom - normCrop.top) * colored.height).roundToInt().coerceIn(1, colored.height - ct)
            Bitmap.createBitmap(colored, cl, ct, cw, ch).also {
                if (it !== colored) colored.recycle()
            }
        } else {
            colored
        }

        // Step 7: Optional Resize (maxDimPx)
        return if (maxDimPx > 0 && (cropped.width > maxDimPx || cropped.height > maxDimPx)) {
            val ratio = min(maxDimPx.toFloat() / cropped.width, maxDimPx.toFloat() / cropped.height)
            val nw = (cropped.width * ratio).roundToInt().coerceAtLeast(1)
            val nh = (cropped.height * ratio).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(cropped, nw, nh, true).also {
                if (it !== cropped) cropped.recycle()
            }
        } else {
            cropped
        }
    }

    /**
     * Pixelate / Mosaic vùng nét cọ để che thông tin nhạy cảm vĩnh viễn.
     */
    private fun applyMosaicStrokes(bitmap: Bitmap, strokes: List<PhotoMarkupStroke>) {
        val bw = bitmap.width
        val bh = bitmap.height
        val block = (min(bw, bh) / 36).coerceIn(12, 48)
        val canvas = Canvas(bitmap)
        val paint = Paint().apply { style = Paint.Style.FILL }

        strokes.forEach { st ->
            val radius = ((st.widthRatio * 3.4f) * min(bw, bh)).roundToInt().coerceAtLeast(block)
            st.points.forEach { (nx, ny) ->
                val cx = (nx * bw).roundToInt()
                val cy = (ny * bh).roundToInt()
                val minX = ((cx - radius).coerceAtLeast(0) / block) * block
                val maxX = (cx + radius).coerceAtMost(bw - 1)
                val minY = ((cy - radius).coerceAtLeast(0) / block) * block
                val maxY = (cy + radius).coerceAtMost(bh - 1)

                var y = minY
                while (y <= maxY) {
                    var x = minX
                    while (x <= maxX) {
                        val sx = (x + block / 2).coerceIn(0, bw - 1)
                        val sy = (y + block / 2).coerceIn(0, bh - 1)
                        paint.color = bitmap.getPixel(sx, sy)
                        canvas.drawRect(
                            x.toFloat(),
                            y.toFloat(),
                            min(x + block, bw).toFloat(),
                            min(y + block, bh).toFloat(),
                            paint
                        )
                        x += block
                    }
                    y += block
                }
            }
        }
    }

    suspend fun saveBitmapToFile(
        context: Context,
        bitmap: Bitmap,
        targetFile: File,
        format: ImageBatchFormat,
        quality: Int = 92
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            targetFile.parentFile?.mkdirs()
            val compressFmt = when (format) {
                ImageBatchFormat.JPEG -> Bitmap.CompressFormat.JPEG
                ImageBatchFormat.PNG -> Bitmap.CompressFormat.PNG
                ImageBatchFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
            }
            // Bitmap.compress outputs clean image bytes without GPS/EXIF metadata!
            FileOutputStream(targetFile).use { fos ->
                bitmap.compress(compressFmt, quality.coerceIn(40, 100), fos)
            }
            MediaScannerConnection.scanFile(context, arrayOf(targetFile.absolutePath), null, null)
            targetFile
        }
    }

    /**
     * Ghép 2–6 ảnh thành 1 bức ảnh Collage sắc nét (Grid / Ngang / Dọc / 1 Lớn + Phụ).
     */
    suspend fun createPhotoCollage(
        context: Context,
        sourceFiles: List<File>,
        layout: CollageLayout,
        spacingPx: Int,
        cornerRadiusPx: Float,
        bgColorArgb: Int,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val valid = sourceFiles.filter { it.exists() }.take(6)
            require(valid.size >= 2) { "Cần ít nhất 2 ảnh để ghép Collage" }

            val outW = when (layout) {
                CollageLayout.HORIZONTAL -> 2160
                CollageLayout.VERTICAL -> 1440
                else -> 1800
            }
            val outH = when (layout) {
                CollageLayout.HORIZONTAL -> 1200
                CollageLayout.VERTICAL -> 2400
                else -> 1800
            }

            val rects = computeCollageRects(valid.size, layout, outW.toFloat(), outH.toFloat(), spacingPx.toFloat())
            val outBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(outBmp)
            canvas.drawColor(bgColorArgb)

            val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            valid.forEachIndexed { idx, file ->
                val dstRect = rects.getOrNull(idx) ?: return@forEachIndexed
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, opts)
                val maxSide = max(opts.outWidth, opts.outHeight)
                val sample = if (maxSide > 1600) (maxSide / 1000).coerceAtLeast(2) else 1
                val bmp = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                    ?: return@forEachIndexed
                try {
                    val saveCount = canvas.save()
                    val clipPath = Path().apply {
                        addRoundRect(dstRect, cornerRadiusPx, cornerRadiusPx, Path.Direction.CW)
                    }
                    canvas.clipPath(clipPath)

                    // Center-crop source bitmap into dstRect
                    val srcRatio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1)
                    val dstRatio = dstRect.width() / dstRect.height().coerceAtLeast(1f)
                    val srcRect = if (srcRatio > dstRatio) {
                        val cropW = (bmp.height * dstRatio).roundToInt()
                        val left = ((bmp.width - cropW) / 2).coerceAtLeast(0)
                        Rect(left, 0, (left + cropW).coerceAtMost(bmp.width), bmp.height)
                    } else {
                        val cropH = (bmp.width / dstRatio).roundToInt()
                        val top = ((bmp.height - cropH) / 2).coerceAtLeast(0)
                        Rect(0, top, bmp.width, (top + cropH).coerceAtMost(bmp.height))
                    }
                    canvas.drawBitmap(bmp, srcRect, dstRect, imgPaint)
                    canvas.restoreToCount(saveCount)
                } finally {
                    bmp.recycle()
                }
            }

            outputFile.parentFile?.mkdirs()
            FileOutputStream(outputFile).use { fos ->
                outBmp.compress(Bitmap.CompressFormat.JPEG, 93, fos)
            }
            outBmp.recycle()
            MediaScannerConnection.scanFile(context, arrayOf(outputFile.absolutePath), null, null)
            outputFile
        }
    }

    private fun computeCollageRects(
        count: Int,
        layout: CollageLayout,
        w: Float,
        h: Float,
        gap: Float
    ): List<RectF> {
        val rects = mutableListOf<RectF>()
        when (layout) {
            CollageLayout.HORIZONTAL -> {
                val cellW = (w - gap * (count + 1)) / count
                for (i in 0 until count) {
                    val l = gap + i * (cellW + gap)
                    rects.add(RectF(l, gap, l + cellW, h - gap))
                }
            }
            CollageLayout.VERTICAL -> {
                val cellH = (h - gap * (count + 1)) / count
                for (i in 0 until count) {
                    val t = gap + i * (cellH + gap)
                    rects.add(RectF(gap, t, w - gap, t + cellH))
                }
            }
            CollageLayout.HERO_LEFT -> {
                val leftW = (w - gap * 3) * 0.56f
                val rightW = (w - gap * 3) - leftW
                rects.add(RectF(gap, gap, gap + leftW, h - gap))
                val rem = (count - 1).coerceAtLeast(1)
                val cellH = (h - gap * (rem + 1)) / rem
                for (i in 0 until rem) {
                    val t = gap + i * (cellH + gap)
                    rects.add(RectF(gap * 2 + leftW, t, gap * 2 + leftW + rightW, t + cellH))
                }
            }
            CollageLayout.GRID -> {
                val cols = if (count <= 2) 2 else if (count <= 4) 2 else 3
                val rows = ((count + cols - 1) / cols).coerceAtLeast(1)
                val cellH = (h - gap * (rows + 1)) / rows
                var idx = 0
                for (r in 0 until rows) {
                    val inThisRow = if (r == rows - 1) count - idx else cols
                    val cellW = (w - gap * (inThisRow + 1)) / inThisRow
                    val top = gap + r * (cellH + gap)
                    for (c in 0 until inThisRow) {
                        val left = gap + c * (cellW + gap)
                        rects.add(RectF(left, top, left + cellW, top + cellH))
                        idx++
                    }
                }
            }
        }
        return rects
    }
}
