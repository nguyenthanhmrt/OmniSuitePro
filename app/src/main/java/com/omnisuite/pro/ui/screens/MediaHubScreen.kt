package com.omnisuite.pro.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnisuite.pro.model.AudioPlaylist
import com.omnisuite.pro.model.FileCategory
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.model.formatDuration
import com.omnisuite.pro.model.formatFileSize
import com.omnisuite.pro.ui.OmniUiState
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LocalLiquidGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun MediaHubScreen(
    state: OmniUiState,
    onOpenFile: (OmniFileItem) -> Unit,
    onPlayMusicQueue: (List<OmniFileItem>, Int) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onAddTrackToPlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 110.dp)
) {
    val g = LocalLiquidGlass.current
    var selectedSubTab by remember { mutableIntStateOf(0) }
    val subTabs = listOf("Ảnh", "Video", "Nhạc", "Playlist")

    val photos = remember(state.allFiles) { state.allFiles.filter { it.category == FileCategory.IMAGE } }
    val videos = remember(state.allFiles) { state.allFiles.filter { it.category == FileCategory.VIDEO } }
    val audios = remember(state.allFiles) { state.allFiles.filter { it.category == FileCategory.AUDIO } }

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
            0 -> { // Photos Grid
                if (photos.isEmpty()) {
                    EmptyMediaCard("Chưa tìm thấy ảnh trên thiết bị", Icons.Rounded.Image)
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(photos, key = { it.id }) { img ->
                            PhotoThumbTile(item = img, onClick = { onOpenFile(img) })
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

@Composable
private fun PhotoThumbTile(item: OmniFileItem, onClick: () -> Unit) {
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
            .clickable(onClick = onClick),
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
