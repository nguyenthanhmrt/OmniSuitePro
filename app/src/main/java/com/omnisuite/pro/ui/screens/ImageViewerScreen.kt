package com.omnisuite.pro.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnisuite.pro.data.FileRepository
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.model.formatFileSize
import com.omnisuite.pro.model.formatShortDate
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LocalLiquidGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private enum class ImageFilterPreset(val labelVi: String) {
    ORIGINAL("Gốc"),
    BW("Đen trắng"),
    VINTAGE("Cổ điển"),
    VIVID("Sống động"),
    COOL("Mát lạnh")
}

private enum class ImageCropPreset(val labelVi: String, val ratio: Float?) {
    NONE("Gốc", null),
    SQUARE_1_1("Cắt 1:1", 1f),
    RATIO_4_3("Cắt 4:3", 4f / 3f),
    RATIO_16_9("Cắt 16:9", 16f / 9f),
    A4_PORTRAIT("Cắt A4", 0.707f)
}

@Composable
fun ImageViewerScreen(
    initialItem: OmniFileItem,
    gallery: List<OmniFileItem>,
    repo: FileRepository,
    onClose: () -> Unit,
    onMessage: (String) -> Unit
) {
    val ctx = LocalContext.current
    val g = LocalLiquidGlass.current
    val scope = rememberCoroutineScope()

    val safeGallery = remember(gallery, initialItem) { gallery.ifEmpty { listOf(initialItem) } }
    var currentIndex by remember(initialItem.id) {
        mutableIntStateOf(safeGallery.indexOfFirst { it.id == initialItem.id }.coerceAtLeast(0))
    }
    val item = safeGallery[currentIndex]

    var bitmap by remember(item.id) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(item.id) { mutableStateOf(true) }
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }
    var rotationDeg by remember(item.id) { mutableFloatStateOf(0f) }
    var flippedX by remember(item.id) { mutableStateOf(false) }
    var activeFilter by remember(item.id) { mutableStateOf(ImageFilterPreset.ORIGINAL) }
    var activeCrop by remember(item.id) { mutableStateOf(ImageCropPreset.NONE) }
    var showInfo by remember { mutableStateOf(false) }

    LaunchedEffect(item.id) {
        isLoading = true
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                val localFile = if (item.path.isNotBlank() && File(item.path).exists()) File(item.path) else null
                if (localFile != null) {
                    BitmapFactory.decodeFile(localFile.absolutePath, opts)
                    val sample = (maxOf(opts.outWidth, opts.outHeight) / 2048).coerceAtLeast(1)
                    BitmapFactory.decodeFile(localFile.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                } else if (!item.uriString.isNullOrBlank()) {
                    val uri = Uri.parse(item.uriString)
                    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                    val sample = (maxOf(opts.outWidth, opts.outHeight) / 2048).coerceAtLeast(1)
                    ctx.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
                    }
                } else null
            }.getOrNull()
        }
        isLoading = false
    }

    val colorFilter = remember(activeFilter) {
        when (activeFilter) {
            ImageFilterPreset.ORIGINAL -> null
            ImageFilterPreset.BW -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
            ImageFilterPreset.VINTAGE -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.9f, 0.2f, 0.1f, 0f, 10f,
                        0.1f, 0.85f, 0.1f, 0f, 5f,
                        0.1f, 0.1f, 0.65f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            ImageFilterPreset.VIVID -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.55f) })
            ImageFilterPreset.COOL -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.9f, 0f, 0f, 0f, 0f,
                        0f, 1.0f, 0f, 0f, 5f,
                        0f, 0f, 1.2f, 0f, 18f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
    }

    fun saveEditedCopy() {
        val src = bitmap ?: return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val m = Matrix().apply {
                    if (rotationDeg != 0f) postRotate(rotationDeg)
                    if (flippedX) postScale(-1f, 1f)
                }
                val rotated = Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
                val cropped = if (activeCrop.ratio != null) {
                    val targetRatio = activeCrop.ratio!!
                    val curRatio = rotated.width.toFloat() / rotated.height.coerceAtLeast(1)
                    val (cw, ch) = if (curRatio > targetRatio) {
                        (rotated.height * targetRatio).toInt().coerceAtLeast(1) to rotated.height
                    } else {
                        rotated.width to (rotated.width / targetRatio).toInt().coerceAtLeast(1)
                    }
                    val cx = ((rotated.width - cw) / 2).coerceAtLeast(0)
                    val cy = ((rotated.height - ch) / 2).coerceAtLeast(0)
                    Bitmap.createBitmap(rotated, cx, cy, cw.coerceAtMost(rotated.width - cx), ch.coerceAtMost(rotated.height - cy)).also {
                        if (rotated !== src && it !== rotated) rotated.recycle()
                    }
                } else {
                    rotated
                }
                val finalBmp = if (activeFilter == ImageFilterPreset.ORIGINAL) {
                    cropped
                } else {
                    val filtered = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
                    val canvas = android.graphics.Canvas(filtered)
                    val cm = when (activeFilter) {
                        ImageFilterPreset.BW -> android.graphics.ColorMatrix().apply { setSaturation(0f) }
                        ImageFilterPreset.VINTAGE -> android.graphics.ColorMatrix(
                            floatArrayOf(
                                0.9f, 0.2f, 0.1f, 0f, 10f,
                                0.1f, 0.85f, 0.1f, 0f, 5f,
                                0.1f, 0.1f, 0.65f, 0f, 0f,
                                0f, 0f, 0f, 1f, 0f
                            )
                        )
                        ImageFilterPreset.VIVID -> android.graphics.ColorMatrix().apply { setSaturation(1.55f) }
                        ImageFilterPreset.COOL -> android.graphics.ColorMatrix(
                            floatArrayOf(
                                0.9f, 0f, 0f, 0f, 0f,
                                0f, 1.0f, 0f, 0f, 5f,
                                0f, 0f, 1.2f, 0f, 18f,
                                0f, 0f, 0f, 1f, 0f
                            )
                        )
                        ImageFilterPreset.ORIGINAL -> android.graphics.ColorMatrix()
                    }
                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        setColorFilter(android.graphics.ColorMatrixColorFilter(cm))
                    }
                    canvas.drawBitmap(cropped, 0f, 0f, paint)
                    if (cropped !== src) cropped.recycle()
                    filtered
                }
                val out = File(repo.getWorkspaceDir(), "${item.name.substringBeforeLast('.')}_edited.jpg")
                FileOutputStream(out).use { finalBmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                if (finalBmp !== src) finalBmp.recycle()
                out
            }.onSuccess { out ->
                withContext(Dispatchers.Main) { onMessage("Đã lưu bản sao ảnh (kèm bộ lọc): ${out.name}") }
            }.onFailure { err ->
                withContext(Dispatchers.Main) { onMessage("Lỗi lưu ảnh: ${err.message}") }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Zoomable Photo Canvas
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(item.id) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 5f)
                        offset = if (scale > 1f) offset + pan else Offset.Zero
                    }
                }
                .pointerInput(item.id) {
                    detectTapGestures(onDoubleTap = {
                        if (scale > 1.2f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    })
                },
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(color = g.accentCyan)
            } else if (bitmap != null) {
                val cropRatio = activeCrop.ratio
                val imgModifier = if (cropRatio != null) {
                    Modifier
                        .fillMaxWidth(0.9f)
                        .aspectRatio(cropRatio)
                        .clip(RoundedCornerShape(8.dp))
                        .border(2.dp, g.accentCyan, RoundedCornerShape(8.dp))
                } else {
                    Modifier.fillMaxSize()
                }
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = item.name,
                    contentScale = if (cropRatio != null) ContentScale.Crop else ContentScale.Fit,
                    colorFilter = colorFilter,
                    modifier = imgModifier
                        .graphicsLayer(
                            scaleX = if (flippedX) -scale else scale,
                            scaleY = scale,
                            rotationZ = rotationDeg,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                )
            } else {
                Text("Không thể tải ảnh", color = Color.White)
            }
        }

        // Top Translucent Glass Bar
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(Color(0x8804060B))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Đóng", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${currentIndex + 1} / ${safeGallery.size} • ${formatFileSize(item.sizeBytes)}", color = Color(0xFFCBD5E1), fontSize = 11.sp)
            }
            IconButton(onClick = { showInfo = true }) {
                Icon(Icons.Rounded.Info, contentDescription = "Thông tin", tint = Color.White)
            }
            IconButton(onClick = { repo.shareFile(item) }) {
                Icon(Icons.Rounded.Share, contentDescription = "Chia sẻ", tint = Color.White)
            }
            IconButton(onClick = { saveEditedCopy() }) {
                Icon(Icons.Rounded.Save, contentDescription = "Lưu bản sao", tint = g.accentCyan)
            }
        }

        // Bottom Controls & Filters
        GlassCard(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(12.dp),
            cornerRadius = 20.dp,
            strong = true
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ImageCropPreset.entries.forEach { cp ->
                        val active = cp == activeCrop
                        Text(
                            text = cp.labelVi,
                            fontSize = 11.5.sp,
                            color = if (active) g.accentAmber else Color(0xFFCBD5E1),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) g.accentAmber.copy(alpha = 0.25f) else Color(0x28FFFFFF))
                                .clickable { activeCrop = cp }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ImageFilterPreset.entries.forEach { preset ->
                        val active = preset == activeFilter
                        Text(
                            text = preset.labelVi,
                            fontSize = 12.sp,
                            color = if (active) g.accentCyan else Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) g.accentCyan.copy(alpha = 0.25f) else Color(0x33FFFFFF))
                                .clickable { activeFilter = preset }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(enabled = currentIndex > 0, onClick = { currentIndex-- }) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Ảnh trước", tint = Color.White)
                    }
                    IconButton(onClick = { rotationDeg = (rotationDeg + 90f) % 360f }) {
                        Icon(Icons.Rounded.RotateRight, contentDescription = "Xoay 90°", tint = Color.White)
                    }
                    IconButton(onClick = { flippedX = !flippedX }) {
                        Icon(Icons.Rounded.Flip, contentDescription = "Lật ngang", tint = Color.White)
                    }
                    IconButton(enabled = currentIndex < safeGallery.lastIndex, onClick = { currentIndex++ }) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Ảnh sau", tint = Color.White)
                    }
                }
            }
        }
    }

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text("Chi tiết hình ảnh") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Tên tệp: ${item.name}")
                    Text("Kích thước: ${bitmap?.width ?: item.width} × ${bitmap?.height ?: item.height} px")
                    Text("Dung lượng: ${formatFileSize(item.sizeBytes)}")
                    Text("Định dạng: ${item.extension.uppercase()}")
                    Text("Ngày sửa: ${formatShortDate(item.lastModified)}")
                    if (item.path.isNotBlank()) Text("Đường dẫn: ${item.path}", fontSize = 12.sp)
                }
            },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text("Đóng") } }
        )
    }
}
