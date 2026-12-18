package com.omnisuite.pro.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.omnisuite.pro.model.FileCategory
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.model.SortMode
import com.omnisuite.pro.ui.OmniUiState
import com.omnisuite.pro.ui.theme.FileListRow
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LocalLiquidGlass

@Composable
fun FilesScreen(
    state: OmniUiState,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (FileCategory) -> Unit,
    onSelectSort: (SortMode) -> Unit,
    onOpenSystemPicker: () -> Unit,
    onCreateNewClick: () -> Unit,
    onFileClick: (OmniFileItem) -> Unit,
    onToggleFavorite: (OmniFileItem) -> Unit,
    onFileMoreClick: (OmniFileItem) -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 110.dp)
) {
    val g = LocalLiquidGlass.current
    var showSortMenu by remember { mutableStateOf(false) }

    val filtered = remember(state.allFiles, state.selectedCategory, state.searchQuery, state.sortMode) {
        val base = state.allFiles.filter { item ->
            val catOk = state.selectedCategory == FileCategory.ALL || item.category == state.selectedCategory
            val q = state.searchQuery.trim()
            val qOk = q.isEmpty() || item.name.contains(q, ignoreCase = true) || item.extension.contains(q, ignoreCase = true)
            catOk && qOk
        }
        when (state.sortMode) {
            SortMode.DATE_DESC -> base.sortedByDescending { it.lastModified }
            SortMode.NAME_ASC -> base.sortedBy { it.name.lowercase() }
            SortMode.SIZE_DESC -> base.sortedByDescending { it.sizeBytes }
            SortMode.TYPE -> base.sortedWith(compareBy<OmniFileItem> { it.category.ordinal }.thenBy { it.name.lowercase() })
        }
    }

    val filterCategories = listOf(
        FileCategory.ALL,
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
                Text("Quản lý Tệp & Tài liệu", style = MaterialTheme.typography.headlineMedium, color = g.textPrimary)
                Text("${filtered.size} tệp • ${state.sortMode.labelVi}", style = MaterialTheme.typography.labelMedium, color = g.textMuted)
            }
            IconButton(onClick = onCreateNewClick) {
                Icon(Icons.Rounded.Add, contentDescription = "Tạo mới", tint = g.accentEmerald)
            }
            IconButton(onClick = onOpenSystemPicker) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = "Chọn từ hệ thống", tint = g.accentCyan)
            }
            Box {
                IconButton(onClick = { showSortMenu = true }) {
                    Icon(Icons.Rounded.Sort, contentDescription = "Sắp xếp", tint = g.textPrimary)
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    SortMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = { Text(mode.labelVi) },
                            onClick = {
                                onSelectSort(mode)
                                showSortMenu = false
                            }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Tìm tên tệp, định dạng (.docx, .pdf, .mp4...)", color = g.textMuted) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = g.accentCyan) },
            trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Xóa tìm", tint = g.textMuted)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = g.accentCyan,
                unfocusedBorderColor = g.glassBorderTop,
                focusedContainerColor = g.glassSurface,
                unfocusedContainerColor = g.glassSurface,
                focusedTextColor = g.textPrimary,
                unfocusedTextColor = g.textPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            filterCategories.forEach { cat ->
                val selected = state.selectedCategory == cat
                val accent = Color(cat.accentHex)
                FilterChip(
                    selected = selected,
                    onClick = { onSelectCategory(cat) },
                    label = { Text(cat.labelVi) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accent.copy(alpha = 0.25f),
                        selectedLabelColor = g.textPrimary,
                        containerColor = g.glassSurface,
                        labelColor = g.textSecondary
                    )
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        if (filtered.isEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Không có tệp phù hợp", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Thử đổi bộ lọc hoặc bấm nút thư mục góc trên để chọn tệp trực tiếp.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = g.textMuted
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(top = 4.dp, bottom = bottomPadding.calculateBottomPadding()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { item ->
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
}
