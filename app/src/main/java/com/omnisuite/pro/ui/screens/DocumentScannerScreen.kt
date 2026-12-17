package com.omnisuite.pro.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.omnisuite.pro.data.FileRepository
import com.omnisuite.pro.pdf.PdfProTools
import com.omnisuite.pro.pdf.ScanFilterMode
import com.omnisuite.pro.pdf.ScannedPageItem
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LiquidGlassBackdrop
import com.omnisuite.pro.ui.theme.LocalLiquidGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@Composable
fun DocumentScannerScreen(
    repo: FileRepository,
    onPdfCreated: (File) -> Unit,
    onClose: () -> Unit,
    onMessage: (String) -> Unit
) {
    val ctx = LocalContext.current
    val g = LocalLiquidGlass.current
    val scope = rememberCoroutineScope()

    val pages = remember { mutableStateListOf<ScannedPageItem>() }
    var activeIdx by remember { mutableIntStateOf(0) }
    var pdfName by remember { mutableStateOf("Scan_TaiLieu_${System.currentTimeMillis() % 10000}") }
    var isExporting by remember { mutableStateOf(false) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val captured = pendingCameraFile
        if (success && captured != null && captured.exists()) {
            pages.add(ScannedPageItem(file = captured, filter = ScanFilterMode.MAGIC_ENHANCE))
            activeIdx = pages.lastIndex
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                val scanDir = File(ctx.cacheDir, "scanner_pages").apply { mkdirs() }
                val added = mutableListOf<ScannedPageItem>()
                uris.forEachIndexed { i, uri ->
                    val out = File(scanDir, "import_${System.currentTimeMillis()}_$i.jpg")
                    runCatching {
                        ctx.contentResolver.openInputStream(uri)?.use { inp ->
                            FileOutputStream(out).use { fos -> inp.copyTo(fos) }
                        }
                        if (out.exists()) added.add(ScannedPageItem(file = out, filter = ScanFilterMode.MAGIC_ENHANCE))
                    }
                }
                withContext(Dispatchers.Main) {
                    pages.addAll(added)
                    if (pages.isNotEmpty()) activeIdx = pages.lastIndex
                }
            }
        }
    }

    val currentItem = pages.getOrNull(activeIdx)

    LaunchedEffect(currentItem?.file?.absolutePath, currentItem?.filter, currentItem?.rotationDeg) {
        val item = currentItem
        if (item == null) {
            previewBmp = null
            return@LaunchedEffect
        }
        previewBmp = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(item.file.absolutePath, opts)
                val sample = (maxOf(opts.outWidth, opts.outHeight) / 1000).coerceAtLeast(1)
                var bmp = BitmapFactory.decodeFile(item.file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                    ?: return@runCatching null
                if (item.rotationDeg % 360 != 0) {
                    val m = Matrix().apply { postRotate(item.rotationDeg.toFloat()) }
                    val rot = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                    bmp.recycle()
                    bmp = rot
                }
                val filtered = PdfProTools.applyScanFilter(bmp, item.filter)
                if (filtered !== bmp) bmp.recycle()
                filtered
            }.getOrNull()
        }
    }

    fun launchCameraCapture() {
        runCatching {
            val scanDir = File(ctx.cacheDir, "scanner_pages").apply { mkdirs() }
            val photoFile = File(scanDir, "scan_${System.currentTimeMillis()}.jpg")
            pendingCameraFile = photoFile
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", photoFile)
            cameraLauncher.launch(uri)
        }.onFailure {
            onMessage("Không thể mở Camera: ${it.message}")
        }
    }

    LiquidGlassBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Đóng", tint = g.textPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Quét Tài Liệu → PDF A4", style = MaterialTheme.typography.titleLarge, color = g.textPrimary)
                    Text("${pages.size} trang đã quét • Lọc trắng đen sắc nét", style = MaterialTheme.typography.labelMedium, color = g.textMuted)
                }
                IconButton(onClick = { galleryLauncher.launch(arrayOf("image/*")) }) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Thêm ảnh", tint = g.accentViolet)
                }
                IconButton(onClick = { launchCameraCapture() }) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = "Chụp mới", tint = g.accentCyan)
                }
            }

            // Preview area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(g.glassSurface)
                    .border(1.dp, g.glassBorderTop, RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (currentItem == null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = g.accentCyan, modifier = Modifier.size(56.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("Chụp hóa đơn, giấy tờ hoặc hợp đồng", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { launchCameraCapture() }) { Text("Chụp bằng Camera") }
                            Button(onClick = { galleryLauncher.launch(arrayOf("image/*")) }) { Text("Chọn ảnh có sẵn") }
                        }
                    }
                } else if (previewBmp != null) {
                    Image(
                        bitmap = previewBmp!!.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(10.dp)
                    )
                } else {
                    CircularProgressIndicator(color = g.accentCyan)
                }
            }

            Spacer(Modifier.height(10.dp))

            if (currentItem != null) {
                // Filter selector + Rotate + Delete
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScanFilterMode.entries.forEach { mode ->
                        val active = currentItem.filter == mode
                        Text(
                            text = mode.labelVi,
                            fontSize = 12.sp,
                            color = if (active) g.accentCyan else g.textSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) g.accentCyan.copy(alpha = 0.22f) else g.glassSurface)
                                .clickable { pages[activeIdx] = currentItem.copy(filter = mode) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    IconButton(onClick = {
                        pages[activeIdx] = currentItem.copy(rotationDeg = (currentItem.rotationDeg + 90) % 360)
                    }) {
                        Icon(Icons.Rounded.RotateRight, contentDescription = "Xoay", tint = g.textPrimary)
                    }
                    IconButton(onClick = {
                        pages.removeAt(activeIdx)
                        activeIdx = (activeIdx - 1).coerceAtLeast(0)
                    }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Xóa trang", tint = g.accentRose)
                    }
                }

                // Page pills
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pages.forEachIndexed { idx, _ ->
                        val active = idx == activeIdx
                        GlassCard(
                            cornerRadius = 10.dp,
                            accentGlow = if (active) g.accentCyan else null,
                            onClick = { activeIdx = idx }
                        ) {
                            Text(
                                "Trang ${idx + 1}",
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                color = if (active) g.accentCyan else g.textSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Output PDF name & Export Button
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = pdfName,
                        onValueChange = { pdfName = it },
                        label = { Text("Tên PDF") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = !isExporting && pages.isNotEmpty(),
                        onClick = {
                            scope.launch {
                                isExporting = true
                                val safe = pdfName.trim().ifBlank { "Scan_PDF" }
                                val outFile = File(repo.getWorkspaceDir(), "$safe.pdf")
                                PdfProTools.compileScannedPdf(pages.toList(), outFile)
                                    .onSuccess { pdf -> onPdfCreated(pdf) }
                                    .onFailure { err -> onMessage("Lỗi tạo PDF: ${err.message}") }
                                isExporting = false
                            }
                        }
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Xuất PDF")
                        }
                    }
                }
            }
        }
    }
}
