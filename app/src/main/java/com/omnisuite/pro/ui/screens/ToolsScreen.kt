package com.omnisuite.pro.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BrandingWatermark
import androidx.compose.material.icons.rounded.CallMerge
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicVideo
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnisuite.pro.ai.AiConfig
import com.omnisuite.pro.ai.AiProvider
import com.omnisuite.pro.ai.OmniTtsController
import com.omnisuite.pro.data.QrTools
import com.omnisuite.pro.data.TrashEntry
import com.omnisuite.pro.data.WifiLanServer
import com.omnisuite.pro.media.ImageBatchFormat
import com.omnisuite.pro.media.ImageExportFormat
import com.omnisuite.pro.model.AppThemeMode
import com.omnisuite.pro.model.FileCategory
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.model.formatFileSize
import com.omnisuite.pro.office.WordTemplateType
import com.omnisuite.pro.pdf.PdfCompressLevel
import com.omnisuite.pro.ui.OmniUiState
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LocalLiquidGlass

@Composable
fun ToolsScreen(
    state: OmniUiState,
    onCreateOfficeDoc: (FileCategory) -> Unit,
    onCreateWordTemplate: (WordTemplateType, String) -> Unit,
    onOpenScanner: () -> Unit,
    onOpenMediaConverter: (Int) -> Unit,
    onOpenQrStudio: (String) -> Unit = {},
    onOpenPhotoCollage: () -> Unit = {},
    onOpenSystemPicker: () -> Unit,
    onMergePdfs: (List<OmniFileItem>, String) -> Unit,
    onSplitPdf: (OmniFileItem, String, String) -> Unit,
    onImagesToPdf: (List<OmniFileItem>, String) -> Unit,
    onWatermarkPdf: (OmniFileItem, String, Int) -> Unit,
    onCompressPdf: (OmniFileItem, PdfCompressLevel) -> Unit,
    onConvertImage: (OmniFileItem, ImageExportFormat, Int) -> Unit,
    onBatchConvertImages: (List<OmniFileItem>, ImageBatchFormat, Int, Int) -> Unit = { _, _, _, _ -> },
    onExportAppBackup: () -> Unit = {},
    onImportAppBackup: () -> Unit = {},
    onCreateZip: (List<OmniFileItem>, String) -> Unit,
    onScanDuplicates: () -> Unit,
    onDeleteDuplicateFile: (OmniFileItem) -> Unit,
    onRestoreTrash: (TrashEntry) -> Unit,
    onDeleteTrashPermanent: (TrashEntry) -> Unit,
    onEmptyTrash: () -> Unit,
    onToggleWifiShare: () -> Unit,
    onSaveAiConfig: (AiConfig) -> Unit,
    onSelectTheme: (AppThemeMode) -> Unit,
    onToggleHighRefresh: (Boolean) -> Unit,
    onRequestFullStorage: () -> Unit,
    onCheckForUpdate: () -> Unit,
    onToggleAutoUpdate: (Boolean) -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 110.dp)
) {
    val g = LocalLiquidGlass.current
    val wifiState by WifiLanServer.state.collectAsState()
    val ttsState by OmniTtsController.state.collectAsState()
    val pdfFiles = remember(state.allFiles) { state.allFiles.filter { it.category == FileCategory.PDF } }
    val imageFiles = remember(state.allFiles) { state.allFiles.filter { it.category == FileCategory.IMAGE } }

    var showMergeDialog by remember { mutableStateOf(false) }
    var showSplitDialog by remember { mutableStateOf(false) }
    var showImgToPdfDialog by remember { mutableStateOf(false) }
    var showWatermarkDialog by remember { mutableStateOf(false) }
    var showCompressPdfDialog by remember { mutableStateOf(false) }
    var showTemplatesDialog by remember { mutableStateOf(false) }
    var showImgConvertDialog by remember { mutableStateOf(false) }
    var showBatchImgDialog by remember { mutableStateOf(false) }
    var showCreateZipDialog by remember { mutableStateOf(false) }
    var showCleanerDialog by remember { mutableStateOf(false) }
    var showTrashDialog by remember { mutableStateOf(false) }
    var showAiConfigDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Công cụ Pro & Cài đặt", style = MaterialTheme.typography.headlineMedium, color = g.textPrimary)
            Text("Bộ tạo Office, Công cụ PDF toàn năng & Tinh chỉnh giao diện", style = MaterialTheme.typography.labelMedium, color = g.textMuted)
        }

        // Media Converter & MP3 Cutter Pro
        item {
            Text("Chuyển Đổi Video • MP3 • Cắt & Ghép Nhạc", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniToolCard(Modifier.weight(1f), Icons.Rounded.SwapHoriz, g.accentCyan, "Đổi đuôi Video", "MP4/WEBM/Cắt") {
                    onOpenMediaConverter(0)
                }
                MiniToolCard(Modifier.weight(1f), Icons.Rounded.AudioFile, g.accentViolet, "Sang MP3", "MP3/M4A/WAV") {
                    onOpenMediaConverter(1)
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniToolCard(Modifier.weight(1f), Icons.Rounded.ContentCut, g.accentRose, "Cắt MP3", "Nhạc chuông/Fade") {
                    onOpenMediaConverter(2)
                }
                MiniToolCard(Modifier.weight(1f), Icons.Rounded.LibraryMusic, g.accentEmerald, "Ghép Nhạc", "Gộp nhiều MP3") {
                    onOpenMediaConverter(3)
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniToolCard(Modifier.weight(1f), Icons.Rounded.Movie, g.accentIndigo, "Ghép Video", "Nối nhiều MP4") {
                    onOpenMediaConverter(4)
                }
                MiniToolCard(Modifier.weight(1f), Icons.Rounded.MusicVideo, g.accentAmber, "Nhạc→Video", "Lồng MP3 vào Video") {
                    onOpenMediaConverter(5)
                }
            }
        }

        // PDF & Scanner Pro Tools
        item {
            Text("Quét Tài Liệu & Công Cụ PDF Pro", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
        }
        item {
            ToolRowCard(
                icon = Icons.Rounded.DocumentScanner,
                accent = g.accentCyan,
                title = "Quét Tài Liệu Camera → PDF A4",
                subtitle = "Chụp giấy tờ, lọc Magic/Trắng đen sắc nét, ghép nhiều trang thành PDF",
                onClick = onOpenScanner
            )
        }
        item {
            ToolRowCard(
                icon = Icons.Rounded.CallMerge,
                accent = Color(0xFFEF4444),
                title = "Ghép nhiều tệp PDF",
                subtitle = "Chọn 2+ file PDF để gộp thành 1 tài liệu liền mạch",
                onClick = { showMergeDialog = true }
            )
        }
        item {
            ToolRowCard(
                icon = Icons.Rounded.ContentCut,
                accent = Color(0xFFF97316),
                title = "Tách trang PDF",
                subtitle = "Trích xuất trang tùy chọn (VD: 1-3, 5, 8-10) ra file mới",
                onClick = { showSplitDialog = true }
            )
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniToolCard(Modifier.weight(1f), Icons.Rounded.BrandingWatermark, Color(0xFFF43F5E), "Watermark", "Đóng dấu PDF") {
                    showWatermarkDialog = true
                }
                MiniToolCard(Modifier.weight(1f), Icons.Rounded.Compress, Color(0xFF10B981), "Nén PDF", "Giảm dung lượng") {
                    showCompressPdfDialog = true
                }
            }
        }
        item {
            ToolRowCard(
                icon = Icons.Rounded.Image,
                accent = Color(0xFFEC4899),
                title = "Chuyển Ảnh sang PDF",
                subtitle = "Biến ảnh tài liệu / hóa đơn thành PDF chuẩn A4 sắc nét",
                onClick = { showImgToPdfDialog = true }
            )
        }

        // Wi-Fi Transfer, ZIP & Cleaner Pro
        item {
            Spacer(Modifier.height(4.dp))
            Text("Truyền Tệp Wi-Fi • Nén ZIP • Dọn Bộ Nhớ", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
        }
        item {
            val wifiQr = remember(wifiState.isRunning, wifiState.url) {
                if (wifiState.isRunning && wifiState.url.isNotBlank()) QrTools.generateQrBitmap(wifiState.url, 320) else null
            }
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                strong = wifiState.isRunning,
                accentGlow = if (wifiState.isRunning) g.accentEmerald else g.accentCyan,
                onClick = onToggleWifiShare
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Wifi, contentDescription = null, tint = if (wifiState.isRunning) g.accentEmerald else g.accentCyan, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (wifiState.isRunning) "Wi-Fi Share ĐANG BẬT: ${wifiState.url}" else "Truyền Tệp Wi-Fi LAN (PC ↔ Điện thoại)",
                                style = MaterialTheme.typography.titleMedium,
                                color = g.textPrimary
                            )
                            Text(
                                if (wifiState.isRunning) "${wifiState.lastEvent} (Đã nhận ${wifiState.uploadedCount} tệp)"
                                else "Bật Web Server cục bộ gửi/tải tài liệu qua trình duyệt không cần dây cáp",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (wifiState.isRunning) g.accentEmerald else g.textMuted
                            )
                        }
                        Switch(checked = wifiState.isRunning, onCheckedChange = { onToggleWifiShare() })
                    }
                    if (wifiQr != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .padding(6.dp)
                            ) {
                                Image(
                                    bitmap = wifiQr.asImageBitmap(),
                                    contentDescription = "QR Wi-Fi Share",
                                    modifier = Modifier.size(92.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Quét mã QR bằng điện thoại khác hoặc máy tính để mở ngay trang truyền tệp.", fontSize = 12.sp, color = g.textSecondary)
                                OutlinedButton(onClick = { onOpenQrStudio(wifiState.url) }) {
                                    Text("Phóng to QR")
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            ToolRowCard(
                icon = Icons.Rounded.AutoAwesomeMosaic,
                accent = g.accentViolet,
                title = "Ghép Ảnh Collage Studio (2–6 ảnh)",
                subtitle = "Ghép lưới / ngang / dọc, chỉnh viền & bo góc, xuất ảnh sắc nét",
                onClick = onOpenPhotoCollage
            )
        }
        item {
            ToolRowCard(
                icon = Icons.Rounded.QrCode2,
                accent = g.accentCyan,
                title = "QR Code Studio Pro (Tạo & Quét QR / Mã vạch)",
                subtitle = "Tạo mã QR Wi-Fi/Link/Danh thiếp, quét QR qua Camera hoặc ảnh thư viện",
                onClick = { onOpenQrStudio("") }
            )
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniToolCard(Modifier.weight(1f), Icons.Rounded.Archive, Color(0xFFEAB308), "Tạo ZIP", "Nén nhiều tệp") {
                    showCreateZipDialog = true
                }
                MiniToolCard(Modifier.weight(1f), Icons.Rounded.Transform, Color(0xFFEC4899), "Nén ảnh loạt", "WebP/JPG/PNG") {
                    showBatchImgDialog = true
                }
            }
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, accentGlow = g.accentIndigo) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Backup, contentDescription = null, tint = g.accentIndigo, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sao lưu & Khôi phục gói .omni_backup", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                            Text("Lưu trọn Yêu thích, Playlist, Cấu hình AI & Kho ẩn AES-256 khi đổi máy", style = MaterialTheme.typography.labelMedium, color = g.textMuted)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = onExportAppBackup, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Xuất Backup")
                        }
                        OutlinedButton(onClick = onImportAppBackup, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Khôi phục")
                        }
                    }
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniToolCard(Modifier.weight(1f), Icons.Rounded.CleaningServices, g.accentCyan, "Quét trùng lặp", "${state.duplicateGroups.size} nhóm") {
                    onScanDuplicates()
                    showCleanerDialog = true
                }
                MiniToolCard(Modifier.weight(1f), Icons.Rounded.DeleteSweep, g.accentRose, "Thùng rác", "${state.trashEntries.size} mục (30 ngày)") {
                    showTrashDialog = true
                }
            }
        }

        // AI & TTS Settings
        item {
            Spacer(Modifier.height(4.dp))
            Text("Trợ Lý AI & Đọc To Tài Liệu (TTS)", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
        }
        item {
            ToolRowCard(
                icon = Icons.Rounded.AutoAwesome,
                accent = g.accentViolet,
                title = "Cấu hình Trợ Lý AI (${state.aiConfig.provider.labelVi})",
                subtitle = "Model: ${state.aiConfig.model} • Hỗ trợ Gemini, OpenAI & Local Ollama",
                onClick = { showAiConfigDialog = true }
            )
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = g.accentEmerald)
                        Spacer(Modifier.width(8.dp))
                        Text("Tốc độ đọc to TTS: ${"%.1f".format(ttsState.speechRate)}x", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                    }
                    Slider(
                        value = ttsState.speechRate,
                        onValueChange = { OmniTtsController.setSpeechRate(it) },
                        valueRange = 0.6f..2.0f
                    )
                }
            }
        }

        // Office Creators & Templates
        item {
            Spacer(Modifier.height(4.dp))
            Text("Kho Mẫu & Tạo Mới Bộ Office", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
        }
        item {
            ToolRowCard(
                icon = Icons.Rounded.Style,
                accent = Color(0xFF3B82F6),
                title = "Kho Mẫu Word Dựng Sẵn (CV • Hợp đồng • Biên bản)",
                subtitle = "Tạo tài liệu chuyên nghiệp chuẩn định dạng chỉ với 1 chạm",
                onClick = { showTemplatesDialog = true }
            )
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniToolCard(Modifier.weight(1f), Icons.Rounded.Description, Color(0xFF3B82F6), "Tạo Word", ".docx") {
                    onCreateOfficeDoc(FileCategory.WORD)
                }
                MiniToolCard(Modifier.weight(1f), Icons.Rounded.TableChart, Color(0xFF10B981), "Tạo Excel", ".xlsx") {
                    onCreateOfficeDoc(FileCategory.EXCEL)
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniToolCard(Modifier.weight(1f), Icons.Rounded.Slideshow, Color(0xFFF97316), "Tạo Slide", ".pptx") {
                    onCreateOfficeDoc(FileCategory.PPT)
                }
                MiniToolCard(Modifier.weight(1f), Icons.Rounded.TextSnippet, Color(0xFF8B5CF6), "Ghi chú", ".md / .txt") {
                    onCreateOfficeDoc(FileCategory.TEXT)
                }
            }
        }
        item {
            ToolRowCard(
                icon = Icons.Rounded.FolderOpen,
                accent = g.accentCyan,
                title = "Mở tệp bất kỳ (Office / PDF / ZIP / Media)",
                subtitle = "Duyệt qua trình chọn tệp hệ thống Android",
                onClick = onOpenSystemPicker
            )
        }

        // Appearance & Performance Settings
        item {
            Spacer(Modifier.height(4.dp))
            Text("Giao diện Kính Lỏng & Hiệu năng", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = g.accentViolet)
                        Spacer(Modifier.width(8.dp))
                        Text("Chủ đề Kính Lỏng (Glassmorphism)", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            val selected = state.themeMode == mode
                            GlassCard(
                                modifier = Modifier.weight(1f),
                                cornerRadius = 12.dp,
                                accentGlow = if (selected) g.accentCyan else null,
                                onClick = { onSelectTheme(mode) }
                            ) {
                                Text(
                                    text = mode.labelVi,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) g.accentCyan else g.textSecondary,
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp).align(Alignment.Center)
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = g.accentEmerald)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Ưu tiên tần số quét 120Hz", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                        Text("Cuộn tài liệu, bảng tính và chuyển trang siêu mượt", style = MaterialTheme.typography.labelMedium, color = g.textMuted)
                    }
                    Switch(checked = state.highRefreshRate, onCheckedChange = onToggleHighRefresh)
                }
            }
        }
        if (!state.hasFullStoragePermission) {
            item {
                ToolRowCard(
                    icon = Icons.Rounded.FolderOpen,
                    accent = g.accentAmber,
                    title = "Cấp quyền quản lý toàn bộ tệp",
                    subtitle = "Cho phép quét tự động mọi file DOCX/XLSX/PPTX/PDF/ZIP",
                    onClick = onRequestFullStorage
                )
            }
        }

        // Auto-Update Section (GitHub Releases)
        item {
            Spacer(Modifier.height(4.dp))
            Text("Cập Nhật Tự Động (GitHub Releases)", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
        }
        item {
            val upd = state.updateState
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                accentGlow = if (upd.availableUpdate != null) g.accentEmerald else g.accentCyan
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = g.accentCyan, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("OmniSuite Pro v${upd.currentVersion}", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                            Text(upd.lastStatusText, style = MaterialTheme.typography.labelMedium, color = g.textMuted)
                        }
                        Button(
                            enabled = !upd.isChecking && !upd.isDownloading,
                            onClick = onCheckForUpdate
                        ) {
                            Text(if (upd.isChecking) "Đang kiểm..." else "Kiểm tra")
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Tự động kiểm tra bản mới khi mở app", style = MaterialTheme.typography.bodyMedium, color = g.textSecondary, modifier = Modifier.weight(1f))
                        Switch(checked = upd.autoCheckEnabled, onCheckedChange = onToggleAutoUpdate)
                    }
                }
            }
        }
    }

    // Merge PDFs Dialog
    if (showMergeDialog) {
        val selected = remember { mutableStateListOf<OmniFileItem>() }
        var outName by remember { mutableStateOf("TaiLieu_DaGhep") }
        AlertDialog(
            onDismissRequest = { showMergeDialog = false },
            title = { Text("Ghép nhiều PDF (${selected.size} đã chọn)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = outName, onValueChange = { outName = it }, label = { Text("Tên tệp đầu ra") }, singleLine = true)
                    if (pdfFiles.isEmpty()) {
                        Text("Chưa có tệp PDF nào trên máy.")
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                            items(pdfFiles, key = { it.id }) { pdf ->
                                val checked = pdf in selected
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { if (checked) selected.remove(pdf) else selected.add(pdf) }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(checked = checked, onCheckedChange = {
                                        if (it) selected.add(pdf) else selected.remove(pdf)
                                    })
                                    Text(pdf.name, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = selected.size >= 2,
                    onClick = {
                        onMergePdfs(selected.toList(), outName)
                        showMergeDialog = false
                    }
                ) { Text("Ghép ngay") }
            },
            dismissButton = { TextButton(onClick = { showMergeDialog = false }) { Text("Hủy") } }
        )
    }

    // Split PDF Dialog
    if (showSplitDialog) {
        var picked by remember { mutableStateOf(pdfFiles.firstOrNull()) }
        var rangeSpec by remember { mutableStateOf("1-2") }
        var outName by remember { mutableStateOf("TaiLieu_DaTach") }
        AlertDialog(
            onDismissRequest = { showSplitDialog = false },
            title = { Text("Tách trang PDF") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (pdfFiles.isEmpty()) {
                        Text("Chưa có tệp PDF nào trên máy.")
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 160.dp)) {
                            items(pdfFiles, key = { it.id }) { pdf ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable { picked = pdf },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = picked?.id == pdf.id, onClick = { picked = pdf })
                                    Text(pdf.name, maxLines = 1)
                                }
                            }
                        }
                        OutlinedTextField(value = rangeSpec, onValueChange = { rangeSpec = it }, label = { Text("Dải trang (VD: 1-3, 5)") }, singleLine = true)
                        OutlinedTextField(value = outName, onValueChange = { outName = it }, label = { Text("Tên tệp đầu ra") }, singleLine = true)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = picked != null && rangeSpec.isNotBlank(),
                    onClick = {
                        picked?.let { onSplitPdf(it, rangeSpec, outName) }
                        showSplitDialog = false
                    }
                ) { Text("Tách PDF") }
            },
            dismissButton = { TextButton(onClick = { showSplitDialog = false }) { Text("Hủy") } }
        )
    }

    // Images to PDF Dialog
    if (showImgToPdfDialog) {
        val selectedImgs = remember { mutableStateListOf<OmniFileItem>() }
        var outName by remember { mutableStateOf("Scan_AnhSangPDF") }
        AlertDialog(
            onDismissRequest = { showImgToPdfDialog = false },
            title = { Text("Ảnh sang PDF (${selectedImgs.size} ảnh)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = outName, onValueChange = { outName = it }, label = { Text("Tên tệp PDF") }, singleLine = true)
                    if (imageFiles.isEmpty()) {
                        Text("Chưa tìm thấy ảnh trên thiết bị.")
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                            items(imageFiles.take(60), key = { it.id }) { img ->
                                val checked = img in selectedImgs
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { if (checked) selectedImgs.remove(img) else selectedImgs.add(img) }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(checked = checked, onCheckedChange = {
                                        if (it) selectedImgs.add(img) else selectedImgs.remove(img)
                                    })
                                    Text(img.name, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = selectedImgs.isNotEmpty(),
                    onClick = {
                        onImagesToPdf(selectedImgs.toList(), outName)
                        showImgToPdfDialog = false
                    }
                ) { Text("Tạo PDF") }
            },
            dismissButton = { TextButton(onClick = { showImgToPdfDialog = false }) { Text("Hủy") } }
        )
    }

    // Watermark PDF Dialog
    if (showWatermarkDialog) {
        var picked by remember { mutableStateOf(pdfFiles.firstOrNull()) }
        var wmText by remember { mutableStateOf("BẢN QUYỀN • OMNISUITE") }
        var alpha by remember { mutableFloatStateOf(28f) }
        AlertDialog(
            onDismissRequest = { showWatermarkDialog = false },
            title = { Text("Chèn Watermark lên PDF") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (pdfFiles.isEmpty()) Text("Chưa có tệp PDF.") else {
                        LazyColumn(modifier = Modifier.heightIn(max = 140.dp)) {
                            items(pdfFiles, key = { it.id }) { pdf ->
                                Row(Modifier.fillMaxWidth().clickable { picked = pdf }, verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = picked?.id == pdf.id, onClick = { picked = pdf })
                                    Text(pdf.name, maxLines = 1)
                                }
                            }
                        }
                        OutlinedTextField(value = wmText, onValueChange = { wmText = it }, label = { Text("Chữ Watermark") }, singleLine = true)
                        Text("Độ đậm: ${alpha.toInt()}%", fontSize = 12.sp)
                        Slider(value = alpha, onValueChange = { alpha = it }, valueRange = 10f..70f)
                    }
                }
            },
            confirmButton = {
                Button(enabled = picked != null, onClick = {
                    picked?.let { onWatermarkPdf(it, wmText, alpha.toInt()) }
                    showWatermarkDialog = false
                }) { Text("Đóng dấu") }
            },
            dismissButton = { TextButton(onClick = { showWatermarkDialog = false }) { Text("Hủy") } }
        )
    }

    // Compress PDF Dialog
    if (showCompressPdfDialog) {
        var picked by remember { mutableStateOf(pdfFiles.firstOrNull()) }
        var level by remember { mutableStateOf(PdfCompressLevel.MEDIUM) }
        AlertDialog(
            onDismissRequest = { showCompressPdfDialog = false },
            title = { Text("Nén giảm dung lượng PDF") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (pdfFiles.isEmpty()) Text("Chưa có tệp PDF.") else {
                        LazyColumn(modifier = Modifier.heightIn(max = 140.dp)) {
                            items(pdfFiles, key = { it.id }) { pdf ->
                                Row(Modifier.fillMaxWidth().clickable { picked = pdf }, verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = picked?.id == pdf.id, onClick = { picked = pdf })
                                    Text("${pdf.name} (${formatFileSize(pdf.sizeBytes)})", maxLines = 1)
                                }
                            }
                        }
                        PdfCompressLevel.entries.forEach { lv ->
                            Row(Modifier.fillMaxWidth().clickable { level = lv }, verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = level == lv, onClick = { level = lv })
                                Text(lv.labelVi)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(enabled = picked != null, onClick = {
                    picked?.let { onCompressPdf(it, level) }
                    showCompressPdfDialog = false
                }) { Text("Nén ngay") }
            },
            dismissButton = { TextButton(onClick = { showCompressPdfDialog = false }) { Text("Hủy") } }
        )
    }

    // Word Templates Dialog
    if (showTemplatesDialog) {
        var pickedTpl by remember { mutableStateOf(WordTemplateType.CV) }
        var title by remember { mutableStateOf("CV_UngTuyen") }
        AlertDialog(
            onDismissRequest = { showTemplatesDialog = false },
            title = { Text("Kho Mẫu Word Dựng Sẵn") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Tên tệp .docx") }, singleLine = true)
                    WordTemplateType.entries.forEach { tpl ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                pickedTpl = tpl
                                title = tpl.labelVi.replace(" ", "_")
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = pickedTpl == tpl, onClick = {
                                pickedTpl = tpl
                                title = tpl.labelVi.replace(" ", "_")
                            })
                            Column {
                                Text(tpl.labelVi, style = MaterialTheme.typography.titleMedium)
                                Text(tpl.subtitleVi, fontSize = 11.sp, color = g.textMuted)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCreateWordTemplate(pickedTpl, title)
                    showTemplatesDialog = false
                }) { Text("Tạo & Mở") }
            },
            dismissButton = { TextButton(onClick = { showTemplatesDialog = false }) { Text("Đóng") } }
        )
    }

    // Image Convert / Compress Dialog
    if (showImgConvertDialog) {
        var picked by remember { mutableStateOf(imageFiles.firstOrNull()) }
        var fmt by remember { mutableStateOf(ImageExportFormat.WEBP) }
        var quality by remember { mutableFloatStateOf(80f) }
        AlertDialog(
            onDismissRequest = { showImgConvertDialog = false },
            title = { Text("Chuyển đổi & Nén Ảnh") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (imageFiles.isEmpty()) Text("Chưa có ảnh.") else {
                        LazyColumn(modifier = Modifier.heightIn(max = 140.dp)) {
                            items(imageFiles.take(40), key = { it.id }) { img ->
                                Row(Modifier.fillMaxWidth().clickable { picked = img }, verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = picked?.id == img.id, onClick = { picked = img })
                                    Text("${img.name} (${formatFileSize(img.sizeBytes)})", maxLines = 1)
                                }
                            }
                        }
                        ImageExportFormat.entries.forEach { f ->
                            Row(Modifier.fillMaxWidth().clickable { fmt = f }, verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = fmt == f, onClick = { fmt = f })
                                Text(f.label)
                            }
                        }
                        Text("Chất lượng nén: ${quality.toInt()}%", fontSize = 12.sp)
                        Slider(value = quality, onValueChange = { quality = it }, valueRange = 30f..100f)
                    }
                }
            },
            confirmButton = {
                Button(enabled = picked != null, onClick = {
                    picked?.let { onConvertImage(it, fmt, quality.toInt()) }
                    showImgConvertDialog = false
                }) { Text("Chuyển đổi") }
            },
            dismissButton = { TextButton(onClick = { showImgConvertDialog = false }) { Text("Hủy") } }
        )
    }

    // Batch Image Compress / Convert Dialog
    if (showBatchImgDialog) {
        val selectedBatch = remember { mutableStateListOf<OmniFileItem>() }
        var batchFmt by remember { mutableStateOf(ImageBatchFormat.WEBP) }
        var batchQuality by remember { mutableFloatStateOf(82f) }
        var maxDim by remember { mutableIntStateOf(1920) }
        AlertDialog(
            onDismissRequest = { showBatchImgDialog = false },
            title = { Text("Nén & Đổi đuôi Ảnh hàng loạt (${selectedBatch.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (imageFiles.isEmpty()) {
                        Text("Chưa có ảnh nào trên máy.")
                    } else {
                        LazyColumn(modifier = Modifier.heightIn(max = 170.dp)) {
                            items(imageFiles.take(60), key = { "b_${it.id}" }) { img ->
                                val checked = img in selectedBatch
                                Row(
                                    Modifier.fillMaxWidth().clickable {
                                        if (checked) selectedBatch.remove(img) else selectedBatch.add(img)
                                    },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(checked = checked, onCheckedChange = {
                                        if (it) selectedBatch.add(img) else selectedBatch.remove(img)
                                    })
                                    Text("${img.name} (${formatFileSize(img.sizeBytes)})", maxLines = 1, fontSize = 12.sp)
                                }
                            }
                        }
                        ImageBatchFormat.entries.forEach { f ->
                            Row(Modifier.fillMaxWidth().clickable { batchFmt = f }, verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = batchFmt == f, onClick = { batchFmt = f })
                                Text(f.labelVi, fontSize = 13.sp)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0 to "Gốc", 1920 to "Full HD", 1280 to "HD nhẹ").forEach { (dim, lbl) ->
                                val act = maxDim == dim
                                Text(
                                    lbl,
                                    fontSize = 11.5.sp,
                                    color = if (act) g.accentCyan else g.textSecondary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (act) g.accentCyan.copy(alpha = 0.22f) else g.glassSurface)
                                        .clickable { maxDim = dim }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text("Chất lượng nén: ${batchQuality.toInt()}%", fontSize = 12.sp)
                        Slider(value = batchQuality, onValueChange = { batchQuality = it }, valueRange = 40f..100f)
                    }
                }
            },
            confirmButton = {
                Button(enabled = selectedBatch.isNotEmpty(), onClick = {
                    onBatchConvertImages(selectedBatch.toList(), batchFmt, batchQuality.toInt(), maxDim)
                    showBatchImgDialog = false
                }) { Text("Nén ${selectedBatch.size} ảnh") }
            },
            dismissButton = { TextButton(onClick = { showBatchImgDialog = false }) { Text("Hủy") } }
        )
    }

    // Create ZIP Dialog
    if (showCreateZipDialog) {
        val selected = remember { mutableStateListOf<OmniFileItem>() }
        var zipName by remember { mutableStateOf("GoiTaiLieu") }
        AlertDialog(
            onDismissRequest = { showCreateZipDialog = false },
            title = { Text("Nén thành tệp .ZIP (${selected.size} tệp)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = zipName, onValueChange = { zipName = it }, label = { Text("Tên gói .zip") }, singleLine = true)
                    LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                        items(state.allFiles.take(60), key = { it.id }) { f ->
                            val checked = f in selected
                            Row(Modifier.fillMaxWidth().clickable { if (checked) selected.remove(f) else selected.add(f) }, verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = checked, onCheckedChange = { if (it) selected.add(f) else selected.remove(f) })
                                Text(f.name, maxLines = 1)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(enabled = selected.isNotEmpty(), onClick = {
                    onCreateZip(selected.toList(), zipName)
                    showCreateZipDialog = false
                }) { Text("Nén ZIP") }
            },
            dismissButton = { TextButton(onClick = { showCreateZipDialog = false }) { Text("Hủy") } }
        )
    }

    // Duplicate & Large Files Cleaner Dialog
    if (showCleanerDialog) {
        AlertDialog(
            onDismissRequest = { showCleanerDialog = false },
            title = { Text("Quét Trùng Lặp & Tệp Nặng") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Text("Nhóm tệp trùng lặp (${state.duplicateGroups.size}):", style = MaterialTheme.typography.titleMedium)
                    }
                    if (state.duplicateGroups.isEmpty()) {
                        item { Text("Không phát hiện tệp trùng lặp.", fontSize = 12.sp, color = g.textMuted) }
                    } else {
                        items(state.duplicateGroups, key = { it.hashKey }) { grp ->
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("${grp.items.size} bản giống nhau • Dư ${formatFileSize(grp.reclaimableBytes)}", color = g.accentAmber, fontSize = 12.sp)
                                    grp.items.drop(1).forEach { dup ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(dup.name, modifier = Modifier.weight(1f), maxLines = 1, fontSize = 12.sp)
                                            IconButton(onClick = { onDeleteDuplicateFile(dup) }) {
                                                Icon(Icons.Rounded.Delete, contentDescription = "Xóa bản thừa", tint = g.accentRose)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text("Tệp dung lượng lớn >= 10MB (${state.largeFiles.size}):", style = MaterialTheme.typography.titleMedium)
                    }
                    items(state.largeFiles.take(15), key = { "lg_${it.id}" }) { lf ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("${lf.name} (${formatFileSize(lf.sizeBytes)})", modifier = Modifier.weight(1f), maxLines = 1, fontSize = 12.sp)
                            IconButton(onClick = { onDeleteDuplicateFile(lf) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Chuyển thùng rác", tint = g.accentRose)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCleanerDialog = false }) { Text("Đóng") } }
        )
    }

    // Recycle Bin (30 days) Dialog
    if (showTrashDialog) {
        AlertDialog(
            onDismissRequest = { showTrashDialog = false },
            title = { Text("Thùng rác (${state.trashEntries.size} mục)") },
            text = {
                if (state.trashEntries.isEmpty()) {
                    Text("Thùng rác trống. Các tệp xóa trong OmniSuite Pro sẽ được lưu an toàn 30 ngày tại đây.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.trashEntries, key = { it.id }) { entry ->
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp) {
                                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(entry.originalName, maxLines = 1, color = g.textPrimary)
                                        Text(formatFileSize(entry.sizeBytes), fontSize = 11.sp, color = g.textMuted)
                                    }
                                    IconButton(onClick = { onRestoreTrash(entry) }) {
                                        Icon(Icons.Rounded.RestoreFromTrash, contentDescription = "Khôi phục", tint = g.accentEmerald)
                                    }
                                    IconButton(onClick = { onDeleteTrashPermanent(entry) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Xóa hẳn", tint = g.accentRose)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (state.trashEntries.isNotEmpty()) {
                    TextButton(onClick = { onEmptyTrash() }) { Text("Dọn sạch", color = g.accentRose) }
                }
            },
            dismissButton = { TextButton(onClick = { showTrashDialog = false }) { Text("Đóng") } }
        )
    }

    // AI Config Dialog
    if (showAiConfigDialog) {
        var prov by remember { mutableStateOf(state.aiConfig.provider) }
        var apiKey by remember { mutableStateOf(state.aiConfig.apiKey) }
        var baseUrl by remember { mutableStateOf(state.aiConfig.baseUrl) }
        var model by remember { mutableStateOf(state.aiConfig.model) }
        AlertDialog(
            onDismissRequest = { showAiConfigDialog = false },
            title = { Text("Cấu hình Trợ Lý AI") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AiProvider.entries.forEach { p ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                prov = p
                                baseUrl = p.defaultBaseUrl
                                model = p.defaultModel
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = prov == p, onClick = {
                                prov = p
                                baseUrl = p.defaultBaseUrl
                                model = p.defaultModel
                            })
                            Text(p.labelVi)
                        }
                    }
                    if (prov != AiProvider.LOCAL_OLLAMA) {
                        OutlinedTextField(value = apiKey, onValueChange = { apiKey = it }, label = { Text("API Key") }, singleLine = true)
                    }
                    OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Tên Model") }, singleLine = true)
                    OutlinedTextField(value = baseUrl, onValueChange = { baseUrl = it }, label = { Text("Endpoint URL") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveAiConfig(AiConfig(prov, apiKey, baseUrl, model))
                    showAiConfigDialog = false
                }) { Text("Lưu cấu hình") }
            },
            dismissButton = { TextButton(onClick = { showAiConfigDialog = false }) { Text("Hủy") } }
        )
    }
}

@Composable
private fun ToolRowCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val g = LocalLiquidGlass.current
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        accentGlow = accent,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = g.textMuted)
            }
        }
    }
}

@Composable
private fun MiniToolCard(
    modifier: Modifier,
    icon: ImageVector,
    accent: Color,
    title: String,
    ext: String,
    onClick: () -> Unit
) {
    val g = LocalLiquidGlass.current
    GlassCard(modifier = modifier, cornerRadius = 18.dp, accentGlow = accent, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                Text(ext, style = MaterialTheme.typography.labelMedium, color = g.textMuted)
            }
        }
    }
}
