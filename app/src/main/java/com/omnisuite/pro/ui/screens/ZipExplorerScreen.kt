package com.omnisuite.pro.ui.screens

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.omnisuite.pro.data.FileRepository
import com.omnisuite.pro.data.ZipEngine
import com.omnisuite.pro.model.FileCategory
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.model.ZipEntryItem
import com.omnisuite.pro.model.formatFileSize
import com.omnisuite.pro.ui.theme.CategoryIconBadge
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LiquidGlassBackdrop
import com.omnisuite.pro.ui.theme.LocalLiquidGlass
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun ZipExplorerScreen(
    fileItem: OmniFileItem,
    repo: FileRepository,
    onOpenExtractedFile: (OmniFileItem) -> Unit,
    onClose: () -> Unit,
    onMessage: (String) -> Unit
) {
    val g = LocalLiquidGlass.current
    val scope = rememberCoroutineScope()
    var localZip by remember { mutableStateOf<File?>(null) }
    var entries by remember { mutableStateOf<List<ZipEntryItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(fileItem.id) {
        isLoading = true
        val f = repo.ensureLocalFile(fileItem)
        localZip = f
        if (f != null) {
            ZipEngine.listEntries(f)
                .onSuccess { entries = it }
                .onFailure { onMessage("Không thể đọc tệp ZIP: ${it.message}") }
        }
        isLoading = false
    }

    LiquidGlassBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Quay lại", tint = g.textPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(fileItem.name, style = MaterialTheme.typography.titleMedium, color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Trình xem ZIP • ${entries.size} mục bên trong", style = MaterialTheme.typography.labelMedium, color = g.textMuted)
                }
                IconButton(onClick = {
                    val zip = localZip ?: return@IconButton
                    scope.launch {
                        val dest = File(repo.getWorkspaceDir(), "GiaiNen_${fileItem.name.substringBeforeLast('.')}")
                        ZipEngine.extractAll(zip, dest)
                            .onSuccess { count -> onMessage("Đã giải nén $count tệp vào ${dest.name}") }
                            .onFailure { err -> onMessage("Lỗi giải nén: ${err.message}") }
                    }
                }) {
                    Icon(Icons.Rounded.Unarchive, contentDescription = "Giải nén tất cả", tint = Color(0xFFEAB308))
                }
            }

            if (isLoading) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFFEAB308))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(entries, key = { it.name }) { entry ->
                        val ext = entry.name.substringAfterLast('.', "").lowercase()
                        val cat = if (entry.isDirectory) FileCategory.OTHER else FileCategory.fromExtension(ext)
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 14.dp,
                            onClick = if (!entry.isDirectory) {
                                {
                                    val zip = localZip
                                    if (zip != null) {
                                        scope.launch {
                                            val tmpDir = File(repo.getWorkspaceDir(), ".zip_preview_tmp")
                                            ZipEngine.extractSingleEntry(zip, entry.name, tmpDir)
                                                .onSuccess { extracted ->
                                                    onOpenExtractedFile(
                                                        OmniFileItem(
                                                            id = extracted.absolutePath,
                                                            name = extracted.name,
                                                            path = extracted.absolutePath,
                                                            uriString = Uri.fromFile(extracted).toString(),
                                                            extension = extracted.extension.lowercase(),
                                                            mimeType = repo.defaultMimeForCategory(cat),
                                                            sizeBytes = extracted.length(),
                                                            lastModified = extracted.lastModified(),
                                                            category = cat
                                                        )
                                                    )
                                                }
                                                .onFailure { onMessage("Không thể mở mục này: ${it.message}") }
                                        }
                                    }
                                }
                            } else null
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (entry.isDirectory) {
                                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = Color(0xFFEAB308), modifier = Modifier.size(34.dp))
                                } else {
                                    CategoryIconBadge(cat, size = 38.dp)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.name, style = MaterialTheme.typography.titleMedium, color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        if (entry.isDirectory) "Thư mục"
                                        else "${formatFileSize(entry.size)} (nén: ${formatFileSize(entry.compressedSize)})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = g.textMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
