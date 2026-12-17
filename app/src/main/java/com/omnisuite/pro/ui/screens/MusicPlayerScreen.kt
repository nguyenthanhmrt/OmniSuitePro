package com.omnisuite.pro.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.ui.text.style.TextAlign
import com.omnisuite.pro.media.LyricLine
import com.omnisuite.pro.media.MediaProTools
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.omnisuite.pro.media.OmniAudioController
import com.omnisuite.pro.model.formatDuration
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LiquidGlassBackdrop
import com.omnisuite.pro.ui.theme.LocalLiquidGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun MusicPlayerScreen(
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val g = LocalLiquidGlass.current
    val state by OmniAudioController.state.collectAsState()
    val track = state.currentTrack

    var albumArt by remember(track?.id) { mutableStateOf<Bitmap?>(null) }
    var lyrics by remember(track?.id) { mutableStateOf<List<LyricLine>>(emptyList()) }
    var showLyricsMode by remember { mutableStateOf(false) }
    var showEqDialog by remember { mutableStateOf(false) }
    var showQueueDialog by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }

    val lrcPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val raw = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                lyrics = MediaProTools.parseLrcText(raw)
                showLyricsMode = true
            }
        }
    }

    LaunchedEffect(track?.id) {
        if (track == null) return@LaunchedEffect
        lyrics = MediaProTools.findAndParseLrcForTrack(track.path)
        albumArt = withContext(Dispatchers.IO) {
            runCatching {
                val mmr = MediaMetadataRetriever()
                try {
                    if (track.path.isNotBlank() && java.io.File(track.path).exists()) {
                        mmr.setDataSource(track.path)
                    } else if (!track.uriString.isNullOrBlank()) {
                        mmr.setDataSource(ctx, Uri.parse(track.uriString))
                    }
                    mmr.embeddedPicture?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                } finally {
                    mmr.release()
                }
            }.getOrNull()
        }
    }

    val infinite = rememberInfiniteTransition(label = "viz")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "vizPhase"
    )

    LiquidGlassBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Thu gọn", tint = g.textPrimary)
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Music Studio", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                    Text(
                        if (state.sleepTimerRemainingSec > 0) "Hẹn giờ tắt: ${state.sleepTimerRemainingSec / 60}p ${state.sleepTimerRemainingSec % 60}s"
                        else "Phát nhạc nền Media3 • EQ 5-Band",
                        style = MaterialTheme.typography.labelMedium,
                        color = g.accentCyan
                    )
                }
                IconButton(onClick = { showLyricsMode = !showLyricsMode }) {
                    Icon(Icons.Rounded.Lyrics, contentDescription = "Lời bài hát .lrc", tint = if (showLyricsMode) g.accentCyan else g.textPrimary)
                }
                IconButton(onClick = { showQueueDialog = true }) {
                    Icon(Icons.Rounded.QueueMusic, contentDescription = "Danh sách chờ", tint = g.textPrimary)
                }
            }

            Spacer(Modifier.height(16.dp))

            // Glowing Album Art Card OR Synchronized Karaoke Lyrics Panel
            if (showLyricsMode) {
                val activeLineIdx = lyrics.indexOfLast { it.timeMs <= state.positionMs }
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp),
                    cornerRadius = 26.dp,
                    accentGlow = g.accentCyan
                ) {
                    if (lyrics.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Lyrics, contentDescription = null, tint = g.accentCyan, modifier = Modifier.size(40.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("Chưa có tệp lời bài hát (.lrc)", color = g.textPrimary, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(6.dp))
                            TextButton(onClick = { lrcPicker.launch(arrayOf("*/*")) }) {
                                Text("Chọn tệp .lrc thủ công", color = g.accentCyan)
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            itemsIndexed(lyrics) { idx, line ->
                                val isCur = idx == activeLineIdx
                                Text(
                                    text = line.text,
                                    color = if (isCur) g.accentCyan else g.textSecondary.copy(alpha = 0.7f),
                                    fontSize = if (isCur) 17.sp else 14.sp,
                                    fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { OmniAudioController.seekTo(line.timeMs) }
                                        .padding(vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(250.dp)
                        .clip(RoundedCornerShape(32.dp))
                        .background(Brush.linearGradient(listOf(g.accentCyan, g.accentIndigo, g.accentViolet)))
                        .border(1.5.dp, g.glassBorderTop, RoundedCornerShape(32.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (albumArt != null) {
                        Image(
                            bitmap = albumArt!!.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(96.dp))
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            // Visualizer Bars
            Row(
                modifier = Modifier.fillMaxWidth().height(38.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.Bottom
            ) {
                for (i in 0 until 20) {
                    val norm = if (state.isPlaying) {
                        (0.22f + 0.78f * abs(sin(phase + i * 0.45f))).coerceIn(0.18f, 1f)
                    } else 0.16f
                    Box(
                        modifier = Modifier
                            .width(6.dp)
                            .height((36 * norm).dp)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(listOf(g.accentCyan, g.accentViolet))
                            )
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Title & Artist
            Text(
                text = track?.name?.substringBeforeLast('.') ?: "Chưa chọn bài hát",
                style = MaterialTheme.typography.headlineMedium,
                color = g.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = track?.artist?.ifBlank { "Nghệ sĩ chưa rõ" } ?: "",
                style = MaterialTheme.typography.bodyLarge,
                color = g.textSecondary,
                maxLines = 1
            )

            Spacer(Modifier.height(16.dp))

            // Scrubber
            val dur = state.durationMs.coerceAtLeast(1L)
            Slider(
                value = state.positionMs.toFloat().coerceIn(0f, dur.toFloat()),
                onValueChange = { OmniAudioController.seekTo(it.toLong()) },
                valueRange = 0f..dur.toFloat(),
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDuration(state.positionMs), fontSize = 12.sp, color = g.textMuted)
                Text(formatDuration(dur), fontSize = 12.sp, color = g.textMuted)
            }

            Spacer(Modifier.height(14.dp))

            // Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { OmniAudioController.toggleShuffle() }) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Ngẫu nhiên",
                        tint = if (state.shuffleEnabled) g.accentCyan else g.textMuted
                    )
                }
                IconButton(onClick = { OmniAudioController.previous() }, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Trước", tint = g.textPrimary, modifier = Modifier.size(34.dp))
                }
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(g.accentCyan, g.accentIndigo, g.accentViolet)))
                        .clickable { OmniAudioController.togglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Phát/Tạm dừng",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }
                IconButton(onClick = { OmniAudioController.next() }, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Tiếp", tint = g.textPrimary, modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = { OmniAudioController.cycleRepeatMode() }) {
                    val icon = if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
                    Icon(
                        icon,
                        contentDescription = "Lặp lại",
                        tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) g.accentCyan else g.textMuted
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            // Bottom Quick Tools (EQ 5-Band & Sleep Timer)
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassCard(
                    modifier = Modifier.weight(1f),
                    cornerRadius = 16.dp,
                    accentGlow = if (state.eqEnabled) g.accentCyan else null,
                    onClick = { showEqDialog = true }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Equalizer, contentDescription = null, tint = g.accentCyan, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("EQ & Bass", color = g.textPrimary, fontWeight = FontWeight.Medium)
                    }
                }
                GlassCard(
                    modifier = Modifier.weight(1f),
                    cornerRadius = 16.dp,
                    accentGlow = if (state.sleepTimerRemainingSec > 0) g.accentViolet else null,
                    onClick = { showSleepDialog = true }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = g.accentViolet, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Hẹn giờ ngủ", color = g.textPrimary, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }

    // 5-Band EQ & Bass Boost Dialog
    if (showEqDialog) {
        AlertDialog(
            onDismissRequest = { showEqDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Bộ cân bằng âm thanh EQ", modifier = Modifier.weight(1f))
                    Switch(checked = state.eqEnabled, onCheckedChange = { OmniAudioController.setEqEnabled(it) })
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.eqBands.isEmpty()) {
                        Text("Đang khởi tạo bộ xử lý EQ phần cứng cho phiên phát hiện tại...")
                    } else {
                        val presets = listOf(
                            "Chuẩn" to listOf(0, 0, 0, 0, 0),
                            "Pop" to listOf(200, 400, 100, 300, 200),
                            "Rock" to listOf(500, 200, -100, 300, 500),
                            "Vocal" to listOf(-200, 100, 500, 400, 100),
                            "Siêu Bass" to listOf(900, 600, 100, 100, 200)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            presets.forEach { (pName, levels) ->
                                Text(
                                    text = pName,
                                    fontSize = 11.5.sp,
                                    color = g.accentCyan,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(g.accentCyan.copy(alpha = 0.16f))
                                        .clickable {
                                            OmniAudioController.setEqEnabled(true)
                                            state.eqBands.forEachIndexed { idx, band ->
                                                val target = levels.getOrElse(idx) { 0 }.coerceIn(band.minMb, band.maxMb)
                                                OmniAudioController.setEqBandLevel(band.index, target)
                                            }
                                            if (pName == "Siêu Bass") OmniAudioController.setBassBoost(800)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        state.eqBands.forEach { band ->
                            val label = if (band.centerFreqHz >= 1000) "${band.centerFreqHz / 1000} kHz" else "${band.centerFreqHz} Hz"
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(label, modifier = Modifier.width(56.dp), fontSize = 12.sp)
                                Slider(
                                    value = band.levelMb.toFloat(),
                                    onValueChange = { OmniAudioController.setEqBandLevel(band.index, it.toInt()) },
                                    valueRange = band.minMb.toFloat()..band.maxMb.toFloat(),
                                    enabled = state.eqEnabled,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Text("Tăng cường Bass: ${state.bassBoostStrength / 10}%", fontSize = 12.sp)
                        Slider(
                            value = state.bassBoostStrength.toFloat(),
                            onValueChange = { OmniAudioController.setBassBoost(it.toInt()) },
                            valueRange = 0f..1000f,
                            enabled = state.eqEnabled
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showEqDialog = false }) { Text("Xong") } }
        )
    }

    // Sleep Timer Dialog
    if (showSleepDialog) {
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            title = { Text("Hẹn giờ tự động dừng nhạc") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Tắt hẹn giờ", 15 to "15 phút", 30 to "30 phút", 45 to "45 phút", 60 to "60 phút").forEach { (min, label) ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 12.dp,
                            onClick = {
                                OmniAudioController.setSleepTimerMinutes(min)
                                showSleepDialog = false
                            }
                        ) {
                            Text(label, modifier = Modifier.padding(12.dp), color = g.textPrimary)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSleepDialog = false }) { Text("Đóng") } }
        )
    }

    // Queue Dialog
    if (showQueueDialog) {
        AlertDialog(
            onDismissRequest = { showQueueDialog = false },
            title = { Text("Hàng đợi phát (${state.queue.size} bài)") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(state.queue, key = { i, item -> "${i}_${item.id}" }) { idx, item ->
                        val isCur = idx == state.currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isCur) g.accentCyan.copy(alpha = 0.2f) else Color.Transparent)
                                .clickable {
                                    OmniAudioController.skipToIndex(idx)
                                    showQueueDialog = false
                                }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${idx + 1}. ${item.name.substringBeforeLast('.')}",
                                color = if (isCur) g.accentCyan else g.textPrimary,
                                fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showQueueDialog = false }) { Text("Đóng") } }
        )
    }
}
