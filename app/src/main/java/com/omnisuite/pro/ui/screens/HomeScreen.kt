package com.omnisuite.pro.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnisuite.pro.model.AppThemeMode
import com.omnisuite.pro.model.FileCategory
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.model.formatFileSize
import com.omnisuite.pro.ui.OmniUiState
import com.omnisuite.pro.ui.theme.CategoryIconBadge
import com.omnisuite.pro.ui.theme.FileListRow
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LocalLiquidGlass

@Composable
fun HomeScreen(
    state: OmniUiState,
    onRefresh: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSystemPicker: () -> Unit,
    onRequestFullStorage: () -> Unit,
    onSearchClick: () -> Unit,
    onCategoryClick: (FileCategory) -> Unit,
    onQuickCreate: (FileCategory) -> Unit,
    onFileClick: (OmniFileItem) -> Unit,
    onToggleFavorite: (OmniFileItem) -> Unit,
    onFileMoreClick: (OmniFileItem) -> Unit,
    onOpenUpdateDialog: () -> Unit = {},
    contentBottomPadding: PaddingValues = PaddingValues(bottom = 110.dp)
) {
    val g = LocalLiquidGlass.current
    val counts = state.allFiles.groupingBy { it.category }.eachCount()
    val categories = listOf(
        FileCategory.WORD,
        FileCategory.EXCEL,
        FileCategory.PPT,
        FileCategory.PDF,
        FileCategory.TEXT,
        FileCategory.EBOOK,
        FileCategory.IMAGE,
        FileCategory.VIDEO,
        FileCategory.AUDIO,
        FileCategory.ZIP
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = contentBottomPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "OmniSuite Pro",
                        style = MaterialTheme.typography.headlineLarge,
                        color = g.textPrimary
                    )
                    Text(
                        text = "Office • PDF • Media • Kho Bảo Mật",
                        style = MaterialTheme.typography.bodyMedium,
                        color = g.textSecondary
                    )
                }
                IconButton(onClick = onOpenSystemPicker) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = "Mở tệp ngoài", tint = g.accentCyan)
                }
                IconButton(onClick = onToggleTheme) {
                    Icon(
                        imageVector = if (state.themeMode == AppThemeMode.LIGHT_FROST) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                        contentDescription = "Đổi giao diện",
                        tint = g.textPrimary
                    )
                }
                IconButton(onClick = onRefresh) {
                    if (state.isScanning) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = g.accentCyan)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Quét lại", tint = g.textPrimary)
                    }
                }
            }
        }

        // Quick Search Glass Bar
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                onClick = onSearchClick
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = g.accentCyan, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Tìm nhanh Word, Excel, PDF, Ảnh, Video, Nhạc...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = g.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Update Available Banner (GitHub Releases Auto-Updater)
        state.updateState.availableUpdate?.let { upd ->
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    strong = true,
                    accentGlow = g.accentEmerald,
                    onClick = onOpenUpdateDialog
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = g.accentEmerald, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Có bản cập nhật mới v${upd.latestVersion}!",
                                style = MaterialTheme.typography.titleMedium,
                                color = g.textPrimary
                            )
                            Text(
                                text = "Chạm để xem chi tiết & tải cài đặt trực tiếp từ GitHub",
                                style = MaterialTheme.typography.bodyMedium,
                                color = g.accentEmerald
                            )
                        }
                    }
                }
            }
        }

        // Permission banner if All Files access is missing
        if (!state.hasFullStoragePermission) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    accentGlow = g.accentAmber,
                    onClick = onRequestFullStorage
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = g.accentAmber, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Cấp quyền đọc toàn bộ tệp Office & PDF",
                                style = MaterialTheme.typography.titleMedium,
                                color = g.textPrimary
                            )
                            Text(
                                text = "Chạm để mở Cài đặt → Cho phép quét DOCX, XLSX, PPTX, PDF & ZIP trên máy",
                                style = MaterialTheme.typography.bodyMedium,
                                color = g.textSecondary
                            )
                        }
                    }
                }
            }
        }

        // Storage & Stats Hero Card
        item {
            val stats = state.storageStats
            val ratio = if (stats.totalBytes > 0L) (stats.usedBytes.toFloat() / stats.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                strong = true,
                accentGlow = g.accentCyan
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Storage, contentDescription = null, tint = g.accentCyan, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Bộ nhớ thiết bị", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "Trống ${formatFileSize(stats.freeBytes)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = g.accentEmerald
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(g.textMuted.copy(alpha = 0.25f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(ratio)
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(Brush.horizontalGradient(listOf(g.accentCyan, g.accentIndigo, g.accentViolet)))
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatBadge("Tổng tệp", "${state.allFiles.size}", g.accentCyan)
                        StatBadge("Office & PDF", "${stats.officePdfCount}", g.accentIndigo)
                        StatBadge("Ảnh/Video/Nhạc", "${stats.mediaCount}", g.accentViolet)
                        StatBadge("Kho ẩn", "${state.vaultEntries.size}", g.accentEmerald)
                    }
                }
            }
        }

        // Quick Create Office Strip
        item {
            Column {
                Text("Tạo nhanh tài liệu", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickCreateChip("Word (.docx)", FileCategory.WORD) { onQuickCreate(FileCategory.WORD) }
                    QuickCreateChip("Excel (.xlsx)", FileCategory.EXCEL) { onQuickCreate(FileCategory.EXCEL) }
                    QuickCreateChip("Slide (.pptx)", FileCategory.PPT) { onQuickCreate(FileCategory.PPT) }
                    QuickCreateChip("Ghi chú (.md)", FileCategory.TEXT) { onQuickCreate(FileCategory.TEXT) }
                }
            }
        }

        // Categories 3x3 Glass Grid
        item {
            Column {
                Text("Danh mục thông minh", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                Spacer(Modifier.height(8.dp))
                val rows = categories.chunked(3)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { rowCats ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowCats.forEach { cat ->
                                val count = counts[cat] ?: 0
                                GlassCard(
                                    modifier = Modifier.weight(1f),
                                    cornerRadius = 18.dp,
                                    accentGlow = Color(cat.accentHex),
                                    onClick = { onCategoryClick(cat) }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp, horizontal = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        CategoryIconBadge(cat, size = 40.dp)
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = cat.labelVi,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontSize = 13.sp,
                                            color = g.textPrimary,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "$count tệp",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = g.textMuted
                                        )
                                    }
                                }
                            }
                            repeat(3 - rowCats.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Favorites strip
        if (state.favoriteFiles.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = g.accentAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Mục yêu thích (${state.favoriteFiles.size})", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                }
            }
            items(state.favoriteFiles.take(4), key = { "fav_${it.id}" }) { item ->
                FileListRow(
                    item = item,
                    onClick = { onFileClick(item) },
                    onToggleFavorite = { onToggleFavorite(item) },
                    onMoreClick = { onFileMoreClick(item) }
                )
            }
        }

        // Recent files
        item {
            Text(
                text = if (state.recentFiles.isNotEmpty()) "Mở gần đây" else "Tệp mới nhất trên máy",
                style = MaterialTheme.typography.titleMedium,
                color = g.textPrimary
            )
        }
        val displayList = if (state.recentFiles.isNotEmpty()) state.recentFiles.take(8) else state.allFiles.take(10)
        if (displayList.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Chưa tìm thấy tệp nào", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Hãy tạo nhanh Word/Excel/Slide ở trên hoặc chạm biểu tượng thư mục góc phải để mở tệp.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = g.textMuted
                        )
                    }
                }
            }
        } else {
            items(displayList, key = { "rec_${it.id}" }) { item ->
                FileListRow(
                    item = item,
                    onClick = { onFileClick(item) },
                    onToggleFavorite = { onToggleFavorite(item) },
                    onMoreClick = { onFileMoreClick(item) }
                )
            }
        }
    }
}

@Composable
private fun StatBadge(label: String, value: String, color: Color) {
    val g = LocalLiquidGlass.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = color)
        Text(label, fontSize = 11.sp, color = g.textMuted)
    }
}

@Composable
private fun QuickCreateChip(label: String, cat: FileCategory, onClick: () -> Unit) {
    val g = LocalLiquidGlass.current
    val accent = Color(cat.accentHex)
    GlassCard(
        cornerRadius = 16.dp,
        accentGlow = accent,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = g.textPrimary)
        }
    }
}
