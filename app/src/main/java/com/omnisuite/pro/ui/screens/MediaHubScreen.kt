package com.omnisuite.pro.ui.screens

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnisuite.pro.data.FileRepository
import com.omnisuite.pro.model.AudioPlaylist
import com.omnisuite.pro.model.FileCategory
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.model.formatDuration
import com.omnisuite.pro.model.formatFileSize
import com.omnisuite.pro.ui.OmniUiState
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LocalLiquidGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun MediaHubScreen(
    state: OmniUiState,
    repo: FileRepository? = null,
    onOpenFile: (OmniFileItem) -> Unit,
    onPlayMusicQueue: (List<OmniFileItem>, Int) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onAddTrackToPlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onOpenPhotoCollage: (List<OmniFileItem>) -> Unit = {},
    onBatchDeleteToTrash: (List<OmniFileItem>) -> Unit = {},
    onBatchPermanentDeleted: () -> Unit = {},
    onBatchImagesToPdf: (List<OmniFileItem>) -> Unit = {},
    onBatchLockVault: (List<OmniFileItem>) -> Unit = {},
    onMessage: (String) -> Unit = {},
    bottomPadding: PaddingValues = PaddingValues(bottom = 110.dp)
) {
    val g = LocalLiquidGlass.current
    val scope = rememberCoroutineScope()
    var selectedSubTab by remember { mutableIntStateOf(0) }
    val subTabs = listOf("Ảnh", "Video", "Nhạc", "Playlist")

    val photos = remember(state.allFiles) { state.allFiles.filter { it.category == FileCategory.IMAGE } }
    val videos = remember(state.allFiles) { state.allFiles.filter { it.category == FileCategory.VIDEO } }
    val audios = remember(state.allFiles) { state.allFiles.filter { it.category == FileCategory.AUDIO } }

    // Album filter & Multi-select state for Photos
    var selectedAlbum by remember { mutableStateOf("Tất cả") }
    val albums = remember(photos) {
        val names = photos.mapNotNull { p ->
            if (p.path.isNotBlank()) File(p.path).parentFile?.name?.takeIf { it.isNotBlank() } else null
        }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
        listOf("Tất cả") + names.take(12)
    }
    val filteredPhotos = remember(photos, selectedAlbum) {
        if (selectedAlbum == "Tất cả") photos
        else photos.filter { File(it.path).parentFile?.name.equals(selectedAlbum, ignoreCase = true) }
    }
    val selectedPhotos = remember { mutableStateListOf<OmniFileItem>() }
    val isMultiSelect = selectedPhotos.isNotEmpty()
    var showBatchDeleteDialog by remember { mutableStateOf(false) }

    val batchMediaDeleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            selectedPhotos.clear()
            onBatchPermanentDeleted()
            onMessage("Đã xóa vĩnh viễn các ảnh đã chọn")
        }
    }

    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var trackForPlaylist by remember { mutableStateOf<OmniFileItem?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Text("Trung tâm Media Studio", style = MaterialTheme.typography.headlineMedium, color = g.textPrimary)
        Text(
            "${photos.size} ảnh • ${videos.size} video • ${audios.size} bài nhạc",
            style = MaterialTheme.typography.labelMedium,
            color = g.textMuted
        )
        Spacer(Modifier.height(10.dp))

        TabRow(
            selectedTabIndex = selectedSubTab,
            containerColor = g.glassSurface,
            contentColor = g.accentCyan,
            modifier = Modifier.clip(RoundedCornerShape(16.dp))
        ) {
            subTabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedSubTab == idx,
                    onClick = { selectedSubTab = idx },
                    text = {
                        Text(
                            text = title,
                            color = if (selectedSubTab == idx) g.accentCyan else g.textSecondary,
                            fontSize = 13.sp
                        )
                    }
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        when (selectedSubTab) {
            0 -> { // Photos Grid with Album Filter + Long-Press Multi-Select + Collage
                if (photos.isEmpty()) {
                    EmptyMediaCard("Chưa tìm thấy ảnh trên thiết bị", Icons.Rounded.Image)
                } else {
                    if (isMultiSelect) {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            cornerRadius = 16.dp,
                            strong = true,
                            accentGlow = g.accentCyan
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { selectedPhotos.clear() }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Hủy chọn", tint = g.textPrimary, modifier = Modifier.size(18.dp))
                                    }
                                    Text("Đã chọn ${selectedPhotos.size} ảnh", color = g.accentCyan, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    IconButton(
                                        onClick = {
                                            if (selectedPhotos.size == filteredPhotos.size) selectedPhotos.clear()
                                            else {
                                                selectedPhotos.clear()
                                                selectedPhotos.addAll(filteredPhotos)
                                            }
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.SelectAll, contentDescription = "Chọn tất cả", tint = g.textPrimary, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    BatchPhotoActionChip(Icons.Rounded.Delete, "Xóa (${selectedPhotos.size})", g.accentRose) {
                                        showBatchDeleteDialog = true
                                    }
                                    if (selectedPhotos.size in 2..6) {
                                        BatchPhotoActionChip(Icons.Rounded.AutoAwesomeMosaic, "Ghép Ảnh", g.accentCyan) {
                                            val picks = selectedPhotos.toList()
                                            selectedPhotos.clear()
                                            onOpenPhotoCollage(picks)
                                        }
                                    }
                                    BatchPhotoActionChip(Icons.Rounded.PictureAsPdf, "Ra PDF", Color(0xFFEF4444)) {
                                        val picks = selectedPhotos.toList()
                                        selectedPhotos.clear()
                                        onBatchImagesToPdf(picks)
                                    }
                                    BatchPhotoActionChip(Icons.Rounded.Share, "Chia sẻ", g.accentEmerald) {
                                        repo?.shareMultipleFiles(selectedPhotos.toList())
                                        selectedPhotos.clear()
                                    }
                                    BatchPhotoActionChip(Icons.Rounded.Lock, "Kho ẩn", g.accentViolet) {
                                        val picks = selectedPhotos.toList()
                                        selectedPhotos.clear()
                                        onBatchLockVault(picks)
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(g.accentViolet.copy(alpha = 0.22f))
                                    .clickable { onOpenPhotoCollage(emptyList()) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.AutoAwesomeMosaic, contentDescription = null, tint = g.accentViolet, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Ghép Ảnh", fontSize = 11.5.sp, color = g.accentViolet, fontWeight = FontWeight.Bold)
                            }
                            albums.forEach { album ->
                                val act = album == selectedAlbum
                                Text(
                                    text = album,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (act) FontWeight.Bold else FontWeight.Medium,
                                    color = if (act) g.accentCyan else g.textSecondary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (act) g.accentCyan.copy(alpha = 0.22f) else g.glassSurface)
                                        .clickable { selectedAlbum = album }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredPhotos, key = { it.id }) { img ->
                            val isSelected = img in selectedPhotos
                            PhotoThumbTile(
                                item = img,
                                isSelected = isSelected,
                                isSelectionMode = isMultiSelect,
                                onClick = {
                                    if (isMultiSelect) {
                                        if (isSelected) selectedPhotos.remove(img) else selectedPhotos.add(img)
                                    } else {
                                        onOpenFile(img)
                                    }
                                },
                                onLongClick = {
                                    if (isSelected) selectedPhotos.remove(img) else selectedPhotos.add(img)
                                }
                            )
                        }
                    }
                }
            }

            1 -> { // Videos Grid
                if (videos.isEmpty()) {
                    EmptyMediaCard("Chưa tìm thấy video trên thiết bị", Icons.Rounded.VideoLibrary)
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(videos, key = { it.id }) { vid ->
                            VideoThumbCard(item = vid, onClick = { onOpenFile(vid) })
                        }
                    }
                }
            }

            2 -> { // Music Library
                if (audios.isEmpty()) {
                    EmptyMediaCard("Chưa tìm thấy tệp nhạc trên thiết bị", Icons.Rounded.LibraryMusic)
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassCard(
                            modifier = Modifier.weight(1f),
                            cornerRadius = 14.dp,
                            accentGlow = g.accentViolet,
                            onClick = { onPlayMusicQueue(audios, 0) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = g.accentViolet)
                                Spacer(Modifier.width(4.dp))
                                Text("Phát tất cả", color = g.textPrimary, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                        GlassCard(
                            modifier = Modifier.weight(1f),
                            cornerRadius = 14.dp,
                            accentGlow = g.accentCyan,
                            onClick = { onPlayMusicQueue(audios.shuffled(), 0) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = g.accentCyan)
                                Spacer(Modifier.width(4.dp))
                                Text("Phát ngẫu nhiên", color = g.textPrimary, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(audios, key = { _, t -> t.id }) { idx, track ->
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 16.dp,
                                onClick = { onPlayMusicQueue(audios, idx) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Brush.linearGradient(listOf(g.accentViolet, g.accentIndigo))),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            track.name.substringBeforeLast('.'),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = g.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${track.artist.ifBlank { "Không rõ nghệ sĩ" }} • ${formatDuration(track.durationMs)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = g.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { trackForPlaylist = track }) {
                                        Icon(Icons.Rounded.PlaylistAdd, contentDescription = "Thêm playlist", tint = g.accentCyan)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            3 -> { // Playlists
                Column(modifier = Modifier.weight(1f)) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        cornerRadius = 16.dp,
                        accentGlow = g.accentEmerald,
                        onClick = { showCreatePlaylistDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = g.accentEmerald)
                            Spacer(Modifier.width(6.dp))
                            Text("Tạo Playlist nhạc mới", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                        }
                    }

                    if (state.playlists.isEmpty()) {
                        EmptyMediaCard("Chưa có Playlist nào. Chạm nút trên để tạo danh sách phát yêu thích.", Icons.Rounded.QueueMusic)
                    } else {
                        val audioMap = audios.associateBy { it.path.ifBlank { it.id } }
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(state.playlists, key = { it.id }) { pl ->
                                val plTracks = pl.trackPaths.mapNotNull { audioMap[it] }
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 16.dp,
                                    onClick = { if (plTracks.isNotEmpty()) onPlayMusicQueue(plTracks, 0) }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = g.accentViolet, modifier = Modifier.size(30.dp))
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pl.name, style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                                            Text("${plTracks.size} bài hát", style = MaterialTheme.typography.labelMedium, color = g.textMuted)
                                        }
                                        IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Xóa", tint = g.accentRose)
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

    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text("Tạo Playlist mới") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("Tên danh sách phát") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newPlaylistName.isNotBlank()) {
                        onCreatePlaylist(newPlaylistName)
                        newPlaylistName = ""
                        showCreatePlaylistDialog = false
                    }
                }) { Text("Tạo") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text("Hủy") }
            }
        )
    }

    trackForPlaylist?.let { track ->
        AlertDialog(
            onDismissRequest = { trackForPlaylist = null },
            title = { Text("Thêm vào Playlist") },
            text = {
                if (state.playlists.isEmpty()) {
                    Text("Bạn chưa có playlist nào. Hãy sang tab Playlist để tạo trước.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.playlists.forEach { pl: AudioPlaylist ->
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 12.dp,
                                onClick = {
                                    onAddTrackToPlaylist(pl.id, track.path.ifBlank { track.id })
                                    trackForPlaylist = null
                                }
                            ) {
                                Text(
                                    text = "${pl.name} (${pl.trackPaths.size} bài)",
                                    modifier = Modifier.padding(12.dp),
                                    color = g.textPrimary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { trackForPlaylist = null }) { Text("Đóng") }
            }
        )
    }

    // Batch Delete Selected Photos Dialog
    if (showBatchDeleteDialog && selectedPhotos.isNotEmpty()) {
        val targets = selectedPhotos.toList()
        AlertDialog(
            onDismissRequest = { showBatchDeleteDialog = false },
            title = { Text("Xóa ${targets.size} ảnh đã chọn?") },
            text = { Text("Bạn có thể chuyển vào Thùng rác 30 ngày để khôi phục khi cần, hoặc xóa vĩnh viễn khỏi thiết bị.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = g.accentRose),
                    onClick = {
                        showBatchDeleteDialog = false
                        scope.launch {
                            val r = repo
                            if (r == null) {
                                onBatchDeleteToTrash(targets)
                                selectedPhotos.clear()
                                return@launch
                            }
                            val remaining = withContext(Dispatchers.IO) {
                                targets.filterNot { r.deleteFile(it) }
                            }
                            if (remaining.isEmpty()) {
                                selectedPhotos.clear()
                                onBatchPermanentDeleted()
                                onMessage("Đã xóa vĩnh viễn ${targets.size} ảnh")
                            } else {
                                val req = r.buildMediaStoreDeleteRequest(remaining)
                                if (req != null) {
                                    batchMediaDeleteLauncher.launch(IntentSenderRequest.Builder(req.intentSender).build())
                                } else {
                                    selectedPhotos.clear()
                                    onBatchPermanentDeleted()
                                    onMessage("Đã xóa ${targets.size - remaining.size}/${targets.size} ảnh")
                                }
                            }
                        }
                    }
                ) { Text("Xóa vĩnh viễn") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { showBatchDeleteDialog = false }) { Text("Hủy") }
                    TextButton(onClick = {
                        showBatchDeleteDialog = false
                        onBatchDeleteToTrash(targets)
                        selectedPhotos.clear()
                    }) { Text("Vào Thùng rác") }
                }
            }
        )
    }
}

@Composable
private fun BatchPhotoActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.2f))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 11.5.sp, color = tint, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun EmptyMediaCard(msg: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    val g = LocalLiquidGlass.current
    GlassCard(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = g.textMuted, modifier = Modifier.size(44.dp))
            Spacer(Modifier.height(10.dp))
            Text(msg, style = MaterialTheme.typography.bodyMedium, color = g.textSecondary)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoThumbTile(
    item: OmniFileItem,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val g = LocalLiquidGlass.current
    var bmp by remember(item.id) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(item.id) {
        bmp = withContext(Dispatchers.IO) {
            runCatching {
                val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                if (item.path.isNotBlank() && java.io.File(item.path).exists()) {
                    BitmapFactory.decodeFile(item.path, optsBounds)
                    val sample = (maxOf(optsBounds.outWidth, optsBounds.outHeight) / 280).coerceAtLeast(1)
                    BitmapFactory.decodeFile(item.path, BitmapFactory.Options().apply { inSampleSize = sample })
                } else if (!item.uriString.isNullOrBlank()) {
                    val uri = Uri.parse(item.uriString)
                    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, optsBounds) }
                    val sample = (maxOf(optsBounds.outWidth, optsBounds.outHeight) / 280).coerceAtLeast(1)
                    ctx.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
                    }
                } else null
            }.getOrNull()
        }
    }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(g.glassSurface)
            .border(
                width = if (isSelected) 2.5.dp else 0.dp,
                color = if (isSelected) g.accentCyan else Color.Transparent,
                shape = RoundedCornerShape(14.dp)
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp!!.asImageBitmap(),
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(Icons.Rounded.Image, contentDescription = null, tint = g.textMuted)
        }
        if (isSelectionMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) g.accentCyan else Color(0x88000000)),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Đã chọn", tint = Color(0xFF04101B), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun VideoThumbCard(item: OmniFileItem, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val g = LocalLiquidGlass.current
    var thumb by remember(item.id) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(item.id) {
        thumb = withContext(Dispatchers.IO) {
            runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    if (item.path.isNotBlank() && java.io.File(item.path).exists()) {
                        retriever.setDataSource(item.path)
                    } else if (!item.uriString.isNullOrBlank()) {
                        retriever.setDataSource(ctx, Uri.parse(item.uriString))
                    }
                    retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } finally {
                    retriever.release()
                }
            }.getOrNull()
        }
    }

    GlassCard(cornerRadius = 16.dp, onClick = onClick) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .background(Color(0xFF0F172A)),
                contentAlignment = Alignment.Center
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb!!.asImageBitmap(),
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0x88000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White)
                }
                if (item.durationMs > 0L) {
                    Text(
                        text = formatDuration(item.durationMs),
                        fontSize = 10.sp,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xAA000000))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium, fontSize = 13.sp, color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(formatFileSize(item.sizeBytes), style = MaterialTheme.typography.labelMedium, color = g.textMuted)
            }
        }
    }
}
