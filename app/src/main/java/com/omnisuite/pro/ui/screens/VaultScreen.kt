package com.omnisuite.pro.ui.screens

import android.app.Activity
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnisuite.pro.data.BiometricAuthHelper
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.model.VaultEntry
import com.omnisuite.pro.model.formatFileSize
import com.omnisuite.pro.model.formatShortDate
import com.omnisuite.pro.ui.OmniUiState
import com.omnisuite.pro.ui.theme.CategoryIconBadge
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LocalLiquidGlass

@Composable
fun VaultScreen(
    state: OmniUiState,
    onBiometricSuccess: () -> Unit,
    onSetPin: (String) -> Unit,
    onVerifyPin: (String) -> Boolean,
    onLockNow: () -> Unit,
    onAddFileToVault: (OmniFileItem, Boolean) -> Unit,
    onOpenVaultEntry: (VaultEntry) -> Unit,
    onRestoreVaultEntry: (VaultEntry) -> Unit,
    onDeleteVaultEntry: (VaultEntry) -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 110.dp)
) {
    val g = LocalLiquidGlass.current
    val context = LocalContext.current
    val activity = context as? Activity
    val bioAvailable = remember(context) { BiometricAuthHelper.isBiometricAvailable(context) }

    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Kho Bảo Mật AES-256", style = MaterialTheme.typography.headlineMedium, color = g.textPrimary)
                Text(
                    if (state.vaultUnlocked) "${state.vaultEntries.size} tệp đã mã hóa GCM" else "Bảo vệ bằng Vân tay / Khuôn mặt & PIN",
                    style = MaterialTheme.typography.labelMedium,
                    color = g.textMuted
                )
            }
            if (state.vaultUnlocked) {
                IconButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Thêm vào kho", tint = g.accentEmerald)
                }
                IconButton(onClick = onLockNow) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Khóa ngay", tint = g.accentRose)
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        if (!state.vaultUnlocked) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = bottomPadding.calculateBottomPadding()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(g.accentCyan, g.accentIndigo, g.accentViolet))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = Color.White, modifier = Modifier.size(44.dp))
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = if (state.hasVaultPin) "Nhập mã PIN hoặc chạm Vân tay" else "Tạo mã PIN 4 số cho Kho Bảo Mật",
                    style = MaterialTheme.typography.titleLarge,
                    color = g.textPrimary
                )
                Spacer(Modifier.height(12.dp))

                // 4-dot PIN indicator
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(4) { idx ->
                        val filled = idx < pinInput.length
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(if (filled) g.accentCyan else g.textMuted.copy(alpha = 0.35f))
                        )
                    }
                }
                pinError?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = g.accentRose, style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.height(18.dp))

                // Numeric Glass Keypad
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("BIO", "0", "DEL")
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            row.forEach { key ->
                                GlassCard(
                                    modifier = Modifier.size(68.dp),
                                    cornerRadius = 34.dp,
                                    accentGlow = if (key == "BIO" && bioAvailable) g.accentCyan else null,
                                    onClick = {
                                        pinError = null
                                        when (key) {
                                            "DEL" -> if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1)
                                            "BIO" -> {
                                                if (activity != null && bioAvailable) {
                                                    BiometricAuthHelper.authenticate(
                                                        activity = activity,
                                                        title = "Mở Kho Bảo Mật OmniSuite",
                                                        subtitle = "Xác thực vân tay / khuôn mặt để giải mã AES-256",
                                                        onSuccess = onBiometricSuccess,
                                                        onError = { err -> pinError = err }
                                                    )
                                                } else {
                                                    pinError = "Thiết bị chưa bật sinh trắc học, hãy dùng mã PIN"
                                                }
                                            }
                                            else -> {
                                                if (pinInput.length < 4) {
                                                    pinInput += key
                                                    if (pinInput.length == 4) {
                                                        if (!state.hasVaultPin) {
                                                            onSetPin(pinInput)
                                                            pinInput = ""
                                                        } else {
                                                            if (onVerifyPin(pinInput)) {
                                                                pinInput = ""
                                                            } else {
                                                                pinError = "Mã PIN không chính xác"
                                                                pinInput = ""
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                ) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        when (key) {
                                            "DEL" -> Icon(Icons.Rounded.Backspace, contentDescription = "Xóa", tint = g.textSecondary)
                                            "BIO" -> Icon(Icons.Rounded.Fingerprint, contentDescription = "Vân tay", tint = g.accentCyan, modifier = Modifier.size(30.dp))
                                            else -> Text(key, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = g.textPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (state.vaultEntries.isEmpty()) {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, accentGlow = g.accentCyan) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = g.accentCyan, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("Kho Bảo Mật đang trống", style = MaterialTheme.typography.titleLarge, color = g.textPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Chạm nút + ở góc trên để mã hóa tài liệu Word, PDF, Ảnh hoặc Video bằng chuẩn AES-256-GCM.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = g.textSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.vaultEntries, key = { it.id }) { entry ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            onClick = { onOpenVaultEntry(entry) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryIconBadge(entry.category, size = 42.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.originalName, style = MaterialTheme.typography.titleMedium, color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "AES-256 • ${formatFileSize(entry.sizeBytes)} • ${formatShortDate(entry.lockedAt)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = g.textMuted,
                                        maxLines = 1
                                    )
                                }
                                IconButton(onClick = { onRestoreVaultEntry(entry) }) {
                                    Icon(Icons.Rounded.Restore, contentDescription = "Khôi phục", tint = g.accentEmerald)
                                }
                                IconButton(onClick = { onDeleteVaultEntry(entry) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Xóa", tint = g.accentRose)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var deleteOrig by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Chọn tệp đưa vào Kho ẩn") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { deleteOrig = !deleteOrig }) {
                        Checkbox(checked = deleteOrig, onCheckedChange = { deleteOrig = it })
                        Text("Xóa bản gốc sau khi mã hóa")
                    }
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.allFiles.take(80), key = { it.id }) { item ->
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 12.dp,
                                onClick = {
                                    onAddFileToVault(item, deleteOrig)
                                    showAddDialog = false
                                }
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    CategoryIconBadge(item.category, size = 32.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, color = g.textPrimary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Đóng") }
            }
        )
    }
}
