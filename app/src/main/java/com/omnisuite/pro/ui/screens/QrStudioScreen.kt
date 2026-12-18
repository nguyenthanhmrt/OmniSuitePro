package com.omnisuite.pro.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.omnisuite.pro.data.QrTools
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LocalLiquidGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@Composable
fun QrStudioScreen(
    initialText: String = "",
    onBack: () -> Unit
) {
    val g = LocalLiquidGlass.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var inputText by remember { mutableStateOf(initialText.ifBlank { "https://github.com/nguyenthanhmrt/OmniSuitePro" }) }
    val qrBitmap = remember(inputText) { QrTools.generateQrBitmap(inputText.trim(), 560) }

    var scannedResult by remember { mutableStateOf<String?>(null) }
    var scanStatus by remember { mutableStateOf("Chụp ảnh bằng Camera hoặc chọn ảnh chứa mã QR / Mã vạch từ thư viện.") }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    fun decodeImageFile(file: File) {
        scope.launch {
            scanStatus = "Đang giải mã QR / Mã vạch..."
            val text = withContext(Dispatchers.IO) {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, opts)
                val maxSide = maxOf(opts.outWidth, opts.outHeight)
                val sample = if (maxSide > 1400) (maxSide / 1000).coerceAtLeast(2) else 1
                val bmp = BitmapFactory.decodeFile(
                    file.absolutePath,
                    BitmapFactory.Options().apply { inSampleSize = sample }
                ) ?: return@withContext null
                val decoded = QrTools.decodeFromBitmap(bmp)
                bmp.recycle()
                decoded
            }
            if (text != null) {
                scannedResult = text
                scanStatus = "Đã giải mã thành công!"
            } else {
                scannedResult = null
                scanStatus = "Không tìm thấy mã QR/Mã vạch rõ nét trong ảnh. Hãy chụp gần và đủ sáng hơn."
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = pendingCameraFile
        if (ok && file != null && file.exists()) {
            decodeImageFile(file)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val temp = withContext(Dispatchers.IO) {
                    val out = File(context.cacheDir, "qr_pick_${System.currentTimeMillis()}.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(out).use { input.copyTo(it) }
                    }
                    out
                }
                decodeImageFile(temp)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(g.bgBase)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Quay lại", tint = g.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("QR Code Studio Pro", style = MaterialTheme.typography.titleLarge, color = g.textPrimary)
                Text("Tạo mã QR chất lượng cao • Quét QR/Mã vạch", style = MaterialTheme.typography.labelMedium, color = g.accentCyan)
            }
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color.Transparent,
            contentColor = g.accentCyan
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Tạo mã QR") },
                icon = { Icon(Icons.Rounded.QrCode2, contentDescription = null) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Quét QR / Mã vạch") },
                icon = { Icon(Icons.Rounded.QrCodeScanner, contentDescription = null) }
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (selectedTab == 0) {
                GlassCard(cornerRadius = 20.dp, strong = true) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Nội dung mã hóa (Liên kết, Văn bản, Wi-Fi...)", style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            maxLines = 4,
                            placeholder = { Text("Nhập URL, số điện thoại hoặc ghi chú...") }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "Wi-Fi" to "WIFI:T:WPA;S:TenWifi;P:MatKhau;;",
                                "Danh thiếp" to "BEGIN:VCARD\nFN:Nguyen Thanh\nTEL:0900000000\nEND:VCARD"
                            ).forEach { (label, tpl) ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(g.accentCyan.copy(alpha = 0.16f))
                                        .clickable { inputText = tpl }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("Mẫu $label", fontSize = 11.sp, color = g.accentCyan, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                if (qrBitmap != null) {
                    GlassCard(cornerRadius = 24.dp, strong = true, accentGlow = g.accentCyan) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.White)
                                    .padding(14.dp)
                            ) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "Mã QR",
                                    modifier = Modifier.size(220.dp)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            val saved = withContext(Dispatchers.IO) {
                                                val dir = File(
                                                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
                                                    "OmniSuitePro/QR"
                                                ).apply { mkdirs() }
                                                val out = File(dir, "QR_${System.currentTimeMillis()}.png")
                                                FileOutputStream(out).use { qrBitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                                                out
                                            }
                                            Toast.makeText(context, "Đã lưu mã QR: ${saved.name}", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = g.accentCyan, contentColor = Color(0xFF04101B))
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Lưu PNG")
                                }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val file = withContext(Dispatchers.IO) {
                                                val out = File(context.cacheDir, "share_qr_${System.currentTimeMillis()}.png")
                                                FileOutputStream(out).use { qrBitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                                                out
                                            }
                                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "image/png"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Chia sẻ mã QR"))
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Chia sẻ")
                                }
                            }
                        }
                    }
                }
            } else {
                // Scanner Tab
                GlassCard(cornerRadius = 20.dp, strong = true, accentGlow = g.accentViolet) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Quét mã QR / Mã vạch đa định dạng", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                        Text(scanStatus, style = MaterialTheme.typography.bodyMedium, color = g.textSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    val tmp = File(context.cacheDir, "qr_cam_${System.currentTimeMillis()}.jpg")
                                    pendingCameraFile = tmp
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tmp)
                                    cameraLauncher.launch(uri)
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = g.accentCyan, contentColor = Color(0xFF04101B))
                            ) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Chụp Camera")
                            }
                            OutlinedButton(
                                onClick = { galleryLauncher.launch(arrayOf("image/*")) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Từ Thư viện")
                            }
                        }
                    }
                }

                if (!scannedResult.isNullOrBlank()) {
                    val res = scannedResult!!
                    GlassCard(cornerRadius = 20.dp, strong = true, accentGlow = g.accentEmerald) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Kết quả quét được:", style = MaterialTheme.typography.labelLarge, color = g.accentEmerald)
                            Text(
                                text = res,
                                style = MaterialTheme.typography.bodyLarge,
                                color = g.textPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(g.glassSurface)
                                    .border(1.dp, g.glassBorderBottom, RoundedCornerShape(12.dp))
                                    .padding(12.dp)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("QR", res))
                                        Toast.makeText(context, "Đã sao chép nội dung QR", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Sao chép")
                                }
                                if (res.startsWith("http://", true) || res.startsWith("https://", true)) {
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(res)))
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Mở liên kết")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
