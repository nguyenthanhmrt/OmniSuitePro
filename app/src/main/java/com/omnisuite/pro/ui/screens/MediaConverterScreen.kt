package com.omnisuite.pro.ui.screens

import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.omnisuite.pro.data.FileRepository
import com.omnisuite.pro.media.AudioOutputFormat
import com.omnisuite.pro.media.MediaConverterEngine
import com.omnisuite.pro.media.VideoOutputFormat
import com.omnisuite.pro.media.VideoResolutionPreset
import com.omnisuite.pro.model.FileCategory
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.model.formatDuration
import com.omnisuite.pro.model.formatFileSize
import com.omnisuite.pro.ui.theme.CategoryIconBadge
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LiquidGlassBackdrop
import com.omnisuite.pro.ui.theme.LocalLiquidGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun MediaConverterScreen(
    allFiles: List<OmniFileItem>,
    initialTab: Int = 0,
    preselectedFile: OmniFileItem? = null,
    repo: FileRepository,
    onOpenResultFile: (File, FileCategory) -> Unit,
    onClose: () -> Unit,
    onMessage: (String) -> Unit
) {
    val ctx = LocalContext.current
    val g = LocalLiquidGlass.current
    val scope = rememberCoroutineScope()

    val videos = remember(allFiles) { allFiles.filter { it.category == FileCategory.VIDEO } }
    val audios = remember(allFiles) { allFiles.filter { it.category == FileCategory.AUDIO } }
    val videosAndAudios = remember(allFiles) {
        allFiles.filter { it.category == FileCategory.VIDEO || it.category == FileCategory.AUDIO }
    }

    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 5)) }
    val tabLabels = listOf("Đổi Video", "Sang MP3", "Cắt MP3", "Ghép Nhạc", "Ghép Video", "Nhạc→Video")

    // Shared processing state
    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var statusLabel by remember { mutableStateOf("") }
    var lastOutput by remember { mutableStateOf<Pair<File, FileCategory>?>(null) }

    // Tab 0: Video Convert & Trim
    var pickedVideo by remember {
        mutableStateOf(
            if (preselectedFile?.category == FileCategory.VIDEO) preselectedFile else videos.firstOrNull()
        )
    }
    var videoDurationMs by remember { mutableLongStateOf(pickedVideo?.durationMs?.coerceAtLeast(1000L) ?: 60_000L) }
    var videoTrimRange by remember { mutableStateOf(0f..1f) }
    var videoOutFmt by remember { mutableStateOf(VideoOutputFormat.MP4_H264) }
    var videoRes by remember { mutableStateOf(VideoResolutionPreset.ORIGINAL) }
    var videoRemoveAudio by remember { mutableStateOf(false) }
    var videoOutName by remember { mutableStateOf("Video_Converted") }

    // Tab 1: Any Video/Audio -> MP3 / M4A / WAV
    var pickedSourceForAudio by remember {
        mutableStateOf(preselectedFile ?: videosAndAudios.firstOrNull())
    }
    var audioConvFmt by remember { mutableStateOf(AudioOutputFormat.MP3) }
    var audioConvBitrate by remember { mutableIntStateOf(192) }
    var audioConvName by remember { mutableStateOf("Audio_Converted") }

    // Tab 2: MP3 / Audio Cutter & Ringtone Maker
    var pickedAudioForCut by remember {
        mutableStateOf(
            if (preselectedFile?.category == FileCategory.AUDIO) preselectedFile else audios.firstOrNull()
        )
    }
    var cutDurationMs by remember { mutableLongStateOf(pickedAudioForCut?.durationMs?.coerceAtLeast(1000L) ?: 60_000L) }
    var cutRange by remember { mutableStateOf(0f..0.5f) }
    var cutOutFmt by remember { mutableStateOf(AudioOutputFormat.MP3) }
    var cutBitrate by remember { mutableIntStateOf(192) }
    var cutVolumeGain by remember { mutableFloatStateOf(1.0f) }
    var cutFadeInOut by remember { mutableStateOf(false) }
    var cutOutName by remember { mutableStateOf("NhacChuong_Cat") }

    // Preview ExoPlayer for Tab 2 Cutter
    val previewPlayer = remember { ExoPlayer.Builder(ctx).build() }
    var isPreviewPlaying by remember { mutableStateOf(false) }

    // Tab 3: Audio Merger
    val mergeList = remember { mutableStateListOf<OmniFileItem>() }
    var mergeBitrate by remember { mutableIntStateOf(192) }
    var mergeOutName by remember { mutableStateOf("NhacGhep_Mix") }

    // Tab 4: Video Merger
    val mergeVideosList = remember { mutableStateListOf<OmniFileItem>() }
    var mergeVideoRes by remember { mutableStateOf(VideoResolutionPreset.HD_720) }
    var mergeVideoOutName by remember { mutableStateOf("VideoGhep_Mix") }

    // Tab 5: Mux Audio into Video
    var muxVideoItem by remember { mutableStateOf(videos.firstOrNull()) }
    var muxAudioItem by remember { mutableStateOf(audios.firstOrNull()) }
    var muxOutName by remember { mutableStateOf("Video_NhacNen") }

    // File Picker Dialog
    var pickerMode by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { previewPlayer.release() }
    }

    // Resolve exact video duration
    LaunchedEffect(pickedVideo?.id) {
        val item = pickedVideo ?: return@LaunchedEffect
        videoOutName = "${item.name.substringBeforeLast('.')}_conv"
        val dur = resolveDurationMs(ctx, item)
        videoDurationMs = dur.coerceAtLeast(1000L)
        videoTrimRange = 0f..1f
    }

    LaunchedEffect(pickedSourceForAudio?.id) {
        val item = pickedSourceForAudio ?: return@LaunchedEffect
        audioConvName = "${item.name.substringBeforeLast('.')}_audio"
    }

    LaunchedEffect(pickedAudioForCut?.id) {
        val item = pickedAudioForCut ?: return@LaunchedEffect
        previewPlayer.stop()
        isPreviewPlaying = false
        cutOutName = "${item.name.substringBeforeLast('.')}_cut"
        val dur = resolveDurationMs(ctx, item)
        cutDurationMs = dur.coerceAtLeast(1000L)
        cutRange = 0f..minOf(1f, 30_000f / cutDurationMs.toFloat())
    }

    // Stop preview automatically at end of trim range
    LaunchedEffect(isPreviewPlaying, cutRange, cutDurationMs) {
        while (isPreviewPlaying) {
            val endPos = (cutRange.endInclusive * cutDurationMs).toLong()
            if (previewPlayer.currentPosition >= endPos || !previewPlayer.isPlaying) {
                previewPlayer.pause()
                isPreviewPlaying = false
                break
            }
            delay(200L)
        }
    }

    fun itemUri(item: OmniFileItem): Uri =
        if (!item.uriString.isNullOrBlank()) Uri.parse(item.uriString) else Uri.fromFile(File(item.path))

    LiquidGlassBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    previewPlayer.stop()
                    onClose()
                }) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Đóng", tint = g.textPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Studio Đổi Đuôi & Cắt Media", style = MaterialTheme.typography.titleLarge, color = g.textPrimary)
                    Text("Đổi đuôi Video • Sang MP3/WAV/M4A • Cắt & Ghép MP3", style = MaterialTheme.typography.labelMedium, color = g.textMuted)
                }
            }

            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 8.dp,
                containerColor = g.glassSurface,
                contentColor = g.accentCyan,
                modifier = Modifier.clip(RoundedCornerShape(16.dp))
            ) {
                tabLabels.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = {
                            if (!isProcessing) {
                                previewPlayer.pause()
                                isPreviewPlaying = false
                                selectedTab = idx
                            }
                        },
                        text = {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                color = if (selectedTab == idx) g.accentCyan else g.textSecondary,
                                maxLines = 1
                            )
                        }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Processing Progress Banner
            if (isProcessing) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    cornerRadius = 16.dp,
                    strong = true,
                    accentGlow = g.accentCyan
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(statusLabel, color = g.textPrimary, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text("${(progress * 100).toInt()}%", color = g.accentCyan, fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            // Last output shortcut banner
            lastOutput?.let { (file, cat) ->
                if (!isProcessing && file.exists()) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        cornerRadius = 16.dp,
                        accentGlow = g.accentEmerald,
                        onClick = { onOpenResultFile(file, cat) }
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = g.accentEmerald)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Hoàn tất: ${file.name}", color = g.textPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${formatFileSize(file.length())} • Chạm để mở xem/nghe ngay", fontSize = 11.5.sp, color = g.accentEmerald)
                            }
                        }
                    }
                }
            }

            // Tab Content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    0 -> { // TAB 0: VIDEO CONVERT & TRIM
                        PickedFileCard(
                            label = "Video nguồn",
                            item = pickedVideo,
                            placeholder = "Chưa có video — chạm để chọn",
                            onPick = { pickerMode = "VIDEO" }
                        )

                        if (pickedVideo != null) {
                            val startMs = (videoTrimRange.start * videoDurationMs).toLong()
                            val endMs = (videoTrimRange.endInclusive * videoDurationMs).toLong()

                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Cắt đoạn Video (tùy chọn)", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Từ: ${formatDuration(startMs)}", fontSize = 12.sp, color = g.accentCyan)
                                        Text("Độ dài: ${formatDuration((endMs - startMs).coerceAtLeast(0L))}", fontSize = 12.sp, color = g.textSecondary)
                                        Text("Đến: ${formatDuration(endMs)}", fontSize = 12.sp, color = g.accentViolet)
                                    }
                                    RangeSlider(
                                        value = videoTrimRange,
                                        onValueChange = { if (it.endInclusive - it.start >= 0.01f) videoTrimRange = it },
                                        valueRange = 0f..1f
                                    )
                                }
                            }

                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Định dạng đầu ra", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                                    VideoOutputFormat.entries.forEach { fmt ->
                                        SelectablePillRow(fmt.labelVi, videoOutFmt == fmt) { videoOutFmt = fmt }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text("Độ phân giải / Nén nhẹ", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        VideoResolutionPreset.entries.forEach { res ->
                                            val act = videoRes == res
                                            Text(
                                                res.labelVi,
                                                fontSize = 12.sp,
                                                color = if (act) g.accentCyan else g.textSecondary,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (act) g.accentCyan.copy(alpha = 0.22f) else g.glassSurface)
                                                    .clickable { videoRes = res }
                                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text("Tắt âm thanh (Mute Video)", color = g.textPrimary, modifier = Modifier.weight(1f))
                                        Switch(checked = videoRemoveAudio, onCheckedChange = { videoRemoveAudio = it })
                                    }
                                    OutlinedTextField(
                                        value = videoOutName,
                                        onValueChange = { videoOutName = it },
                                        label = { Text("Tên tệp đầu ra (.${videoOutFmt.ext})") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            Button(
                                enabled = !isProcessing,
                                onClick = {
                                    val src = pickedVideo ?: return@Button
                                    scope.launch {
                                        isProcessing = true
                                        progress = 0f
                                        statusLabel = "Đang chuyển đổi Video sang ${videoOutFmt.ext.uppercase()}..."
                                        val safe = videoOutName.trim().ifBlank { "Video_Conv" }.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                                        val outFile = File(repo.getWorkspaceDir(), "$safe.${videoOutFmt.ext}")
                                        val trimStart = if (videoTrimRange.start > 0.005f) startMs else 0L
                                        val trimEnd = if (videoTrimRange.endInclusive < 0.995f) endMs else -1L
                                        MediaConverterEngine.convertOrTrimVideo(
                                            context = ctx,
                                            inputUri = itemUri(src),
                                            outputFile = outFile,
                                            format = videoOutFmt,
                                            resolution = videoRes,
                                            startMs = trimStart,
                                            endMs = trimEnd,
                                            removeAudio = videoRemoveAudio,
                                            onProgress = { progress = it }
                                        ).onSuccess { f ->
                                            lastOutput = f to FileCategory.VIDEO
                                            onMessage("Đã xuất Video: ${f.name}")
                                        }.onFailure { err ->
                                            onMessage("Lỗi chuyển đổi Video: ${err.message}")
                                        }
                                        isProcessing = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Chuyển đổi & Xuất Video")
                            }
                        }
                    }

                    1 -> { // TAB 1: VIDEO / AUDIO -> MP3 / M4A / WAV
                        PickedFileCard(
                            label = "Chọn Video hoặc Nhạc nguồn",
                            item = pickedSourceForAudio,
                            placeholder = "Chạm để chọn Video (MP4/MKV/MOV) hoặc Nhạc",
                            onPick = { pickerMode = "ANY_MEDIA" }
                        )

                        if (pickedSourceForAudio != null) {
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Định dạng âm thanh đích", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                                    AudioOutputFormat.entries.forEach { fmt ->
                                        SelectablePillRow(fmt.labelVi, audioConvFmt == fmt) { audioConvFmt = fmt }
                                    }

                                    if (audioConvFmt == AudioOutputFormat.MP3) {
                                        Text("Chất lượng MP3 (Bitrate)", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf(128, 192, 256, 320).forEach { br ->
                                                val act = audioConvBitrate == br
                                                Text(
                                                    "$br kbps",
                                                    fontSize = 12.sp,
                                                    color = if (act) g.accentViolet else g.textSecondary,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(if (act) g.accentViolet.copy(alpha = 0.24f) else g.glassSurface)
                                                        .clickable { audioConvBitrate = br }
                                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = audioConvName,
                                        onValueChange = { audioConvName = it },
                                        label = { Text("Tên tệp đầu ra (.${audioConvFmt.ext})") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            Button(
                                enabled = !isProcessing,
                                onClick = {
                                    val src = pickedSourceForAudio ?: return@Button
                                    scope.launch {
                                        isProcessing = true
                                        progress = 0f
                                        statusLabel = "Đang chuyển đổi sang ${audioConvFmt.ext.uppercase()}..."
                                        val safe = audioConvName.trim().ifBlank { "Audio_Conv" }.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                                        val outFile = File(repo.getWorkspaceDir(), "$safe.${audioConvFmt.ext}")
                                        MediaConverterEngine.convertAudioOrVideo(
                                            context = ctx,
                                            inputUri = itemUri(src),
                                            inputPath = src.path,
                                            outputFile = outFile,
                                            format = audioConvFmt,
                                            mp3BitrateKbps = audioConvBitrate,
                                            onProgress = { progress = it }
                                        ).onSuccess { f ->
                                            lastOutput = f to FileCategory.AUDIO
                                            onMessage("Đã chuyển sang ${audioConvFmt.ext.uppercase()}: ${f.name}")
                                        }.onFailure { err ->
                                            onMessage("Lỗi chuyển đổi âm thanh: ${err.message}")
                                        }
                                        isProcessing = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) {
                                Icon(Icons.Rounded.AudioFile, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Chuyển sang ${audioConvFmt.ext.uppercase()} ngay")
                            }
                        }
                    }

                    2 -> { // TAB 2: MP3 / AUDIO CUTTER & RINGTONE MAKER
                        PickedFileCard(
                            label = "Bài nhạc cần cắt",
                            item = pickedAudioForCut,
                            placeholder = "Chạm để chọn tệp MP3 / M4A / WAV / FLAC",
                            onPick = { pickerMode = "AUDIO_CUT" }
                        )

                        if (pickedAudioForCut != null) {
                            val startMs = (cutRange.start * cutDurationMs).toLong()
                            val endMs = (cutRange.endInclusive * cutDurationMs).toLong()
                            val segMs = (endMs - startMs).coerceAtLeast(0L)

                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, accentGlow = g.accentViolet) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text("Chọn đoạn cắt chính xác", style = MaterialTheme.typography.titleMedium, color = g.textPrimary, modifier = Modifier.weight(1f))
                                        Text("Độ dài: ${formatDuration(segMs)}", fontSize = 12.sp, color = g.accentCyan, fontWeight = FontWeight.Bold)
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Bắt đầu: ${formatDuration(startMs)}", fontSize = 12.sp, color = g.accentCyan)
                                        Text("Kết thúc: ${formatDuration(endMs)}", fontSize = 12.sp, color = g.accentViolet)
                                    }
                                    RangeSlider(
                                        value = cutRange,
                                        onValueChange = { if (it.endInclusive - it.start >= 0.01f) cutRange = it },
                                        valueRange = 0f..1f
                                    )
                                    // Fine ±1s controls + Live Preview
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            FineBtn("-1s Đầu") {
                                                val s = ((startMs - 1000L).coerceAtLeast(0L).toFloat() / cutDurationMs)
                                                cutRange = s..cutRange.endInclusive
                                            }
                                            FineBtn("+1s Đầu") {
                                                val s = ((startMs + 1000L).coerceAtMost(endMs - 1000L).toFloat() / cutDurationMs)
                                                if (s < cutRange.endInclusive) cutRange = s..cutRange.endInclusive
                                            }
                                        }
                                        Button(
                                            onClick = {
                                                val src = pickedAudioForCut ?: return@Button
                                                if (isPreviewPlaying) {
                                                    previewPlayer.pause()
                                                    isPreviewPlaying = false
                                                } else {
                                                    previewPlayer.setMediaItem(MediaItem.fromUri(itemUri(src)))
                                                    previewPlayer.prepare()
                                                    previewPlayer.seekTo(startMs)
                                                    previewPlayer.play()
                                                    isPreviewPlaying = true
                                                }
                                            }
                                        ) {
                                            Icon(if (isPreviewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (isPreviewPlaying) "Dừng" else "Nghe thử", fontSize = 12.sp)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            FineBtn("-1s Cuối") {
                                                val e = ((endMs - 1000L).coerceAtLeast(startMs + 1000L).toFloat() / cutDurationMs)
                                                if (e > cutRange.start) cutRange = cutRange.start..e
                                            }
                                            FineBtn("+1s Cuối") {
                                                val e = ((endMs + 1000L).coerceAtMost(cutDurationMs).toFloat() / cutDurationMs)
                                                cutRange = cutRange.start..e
                                            }
                                        }
                                    }
                                }
                            }

                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Tùy chọn xuất đoạn cắt / Nhạc chuông", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AudioOutputFormat.entries.forEach { fmt ->
                                            val act = cutOutFmt == fmt
                                            Text(
                                                fmt.ext.uppercase(),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (act) g.accentCyan else g.textSecondary,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (act) g.accentCyan.copy(alpha = 0.22f) else g.glassSurface)
                                                    .clickable { cutOutFmt = fmt }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text("Hiệu ứng nhỏ dần đầu & cuối (Fade In/Out)", color = g.textPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                        Switch(checked = cutFadeInOut, onCheckedChange = { cutFadeInOut = it })
                                    }
                                    Text("Âm lượng đầu ra: ${(cutVolumeGain * 100).toInt()}%", fontSize = 12.sp, color = g.textSecondary)
                                    Slider(value = cutVolumeGain, onValueChange = { cutVolumeGain = it }, valueRange = 0.5f..2.0f)
                                    OutlinedTextField(
                                        value = cutOutName,
                                        onValueChange = { cutOutName = it },
                                        label = { Text("Tên đoạn nhạc cắt (.${cutOutFmt.ext})") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            Button(
                                enabled = !isProcessing && segMs >= 500L,
                                onClick = {
                                    val src = pickedAudioForCut ?: return@Button
                                    previewPlayer.pause()
                                    isPreviewPlaying = false
                                    scope.launch {
                                        isProcessing = true
                                        progress = 0f
                                        statusLabel = "Đang cắt nhạc (${formatDuration(segMs)})..."
                                        val safe = cutOutName.trim().ifBlank { "Audio_Cut" }.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                                        val outFile = File(repo.getWorkspaceDir(), "$safe.${cutOutFmt.ext}")
                                        MediaConverterEngine.convertAudioOrVideo(
                                            context = ctx,
                                            inputUri = itemUri(src),
                                            inputPath = src.path,
                                            outputFile = outFile,
                                            format = cutOutFmt,
                                            mp3BitrateKbps = cutBitrate,
                                            startMs = startMs,
                                            endMs = endMs,
                                            volumeGain = cutVolumeGain,
                                            applyFadeInOut = cutFadeInOut,
                                            onProgress = { progress = it }
                                        ).onSuccess { f ->
                                            lastOutput = f to FileCategory.AUDIO
                                            onMessage("Đã cắt xong: ${f.name}")
                                        }.onFailure { err ->
                                            onMessage("Lỗi cắt nhạc: ${err.message}")
                                        }
                                        isProcessing = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCut, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Cắt & Lưu ${cutOutFmt.ext.uppercase()}")
                            }
                        }
                    }

                    3 -> { // TAB 3: MERGE MULTIPLE AUDIOS INTO MP3
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            accentGlow = g.accentCyan,
                            onClick = { pickerMode = "AUDIO_MERGE" }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = g.accentCyan)
                                Spacer(Modifier.width(8.dp))
                                Text("Chọn thêm bài nhạc để ghép (${mergeList.size} bài)", color = g.textPrimary, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        if (mergeList.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                mergeList.forEachIndexed { idx, track ->
                                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("${idx + 1}. ${track.name}", modifier = Modifier.weight(1f), color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            IconButton(enabled = idx > 0, onClick = {
                                                val t = mergeList.removeAt(idx)
                                                mergeList.add(idx - 1, t)
                                            }, modifier = Modifier.size(30.dp)) {
                                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Lên", tint = g.textPrimary, modifier = Modifier.size(17.dp))
                                            }
                                            IconButton(enabled = idx < mergeList.lastIndex, onClick = {
                                                val t = mergeList.removeAt(idx)
                                                mergeList.add(idx + 1, t)
                                            }, modifier = Modifier.size(30.dp)) {
                                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Xuống", tint = g.textPrimary, modifier = Modifier.size(17.dp))
                                            }
                                            IconButton(onClick = { mergeList.removeAt(idx) }, modifier = Modifier.size(30.dp)) {
                                                Icon(Icons.Rounded.Delete, contentDescription = "Bỏ", tint = g.accentRose, modifier = Modifier.size(17.dp))
                                            }
                                        }
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(128, 192, 320).forEach { br ->
                                    val act = mergeBitrate == br
                                    Text(
                                        "MP3 $br kbps",
                                        fontSize = 12.sp,
                                        color = if (act) g.accentViolet else g.textSecondary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (act) g.accentViolet.copy(alpha = 0.22f) else g.glassSurface)
                                            .clickable { mergeBitrate = br }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = mergeOutName,
                                onValueChange = { mergeOutName = it },
                                label = { Text("Tên tệp MP3 sau khi ghép") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                enabled = !isProcessing && mergeList.size >= 2,
                                onClick = {
                                    scope.launch {
                                        isProcessing = true
                                        progress = 0f
                                        statusLabel = "Đang ghép ${mergeList.size} bài nhạc thành MP3..."
                                        val safe = mergeOutName.trim().ifBlank { "NhacGhep" }.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                                        val outFile = File(repo.getWorkspaceDir(), "$safe.mp3")
                                        MediaConverterEngine.mergeAudiosToMp3(
                                            context = ctx,
                                            inputs = mergeList.map { itemUri(it) to it.path },
                                            outputMp3 = outFile,
                                            mp3BitrateKbps = mergeBitrate,
                                            onProgress = { progress = it }
                                        ).onSuccess { f ->
                                            lastOutput = f to FileCategory.AUDIO
                                            onMessage("Đã ghép thành công: ${f.name}")
                                        }.onFailure { err ->
                                            onMessage("Lỗi ghép nhạc: ${err.message}")
                                        }
                                        isProcessing = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) {
                                Text("Ghép ${mergeList.size} bài thành 1 tệp MP3")
                            }
                        }
                    }

                    4 -> { // TAB 4: MERGE MULTIPLE VIDEOS
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            accentGlow = g.accentCyan,
                            onClick = { pickerMode = "VIDEO_MERGE" }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Rounded.VideoFile, contentDescription = null, tint = g.accentCyan)
                                Spacer(Modifier.width(8.dp))
                                Text("Chọn thêm Video để ghép (${mergeVideosList.size} video)", color = g.textPrimary, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        if (mergeVideosList.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                mergeVideosList.forEachIndexed { idx, vid ->
                                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("${idx + 1}. ${vid.name}", modifier = Modifier.weight(1f), color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            IconButton(enabled = idx > 0, onClick = {
                                                val v = mergeVideosList.removeAt(idx)
                                                mergeVideosList.add(idx - 1, v)
                                            }, modifier = Modifier.size(30.dp)) {
                                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Lên", tint = g.textPrimary, modifier = Modifier.size(17.dp))
                                            }
                                            IconButton(enabled = idx < mergeVideosList.lastIndex, onClick = {
                                                val v = mergeVideosList.removeAt(idx)
                                                mergeVideosList.add(idx + 1, v)
                                            }, modifier = Modifier.size(30.dp)) {
                                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Xuống", tint = g.textPrimary, modifier = Modifier.size(17.dp))
                                            }
                                            IconButton(onClick = { mergeVideosList.removeAt(idx) }, modifier = Modifier.size(30.dp)) {
                                                Icon(Icons.Rounded.Delete, contentDescription = "Bỏ", tint = g.accentRose, modifier = Modifier.size(17.dp))
                                            }
                                        }
                                    }
                                }
                            }

                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                VideoResolutionPreset.entries.forEach { res ->
                                    val act = mergeVideoRes == res
                                    Text(
                                        res.labelVi,
                                        fontSize = 12.sp,
                                        color = if (act) g.accentCyan else g.textSecondary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (act) g.accentCyan.copy(alpha = 0.22f) else g.glassSurface)
                                            .clickable { mergeVideoRes = res }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = mergeVideoOutName,
                                onValueChange = { mergeVideoOutName = it },
                                label = { Text("Tên tệp Video sau khi ghép (.mp4)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                enabled = !isProcessing && mergeVideosList.size >= 2,
                                onClick = {
                                    scope.launch {
                                        isProcessing = true
                                        progress = 0f
                                        statusLabel = "Đang ghép ${mergeVideosList.size} video..."
                                        val safe = mergeVideoOutName.trim().ifBlank { "VideoGhep" }.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                                        val outFile = File(repo.getWorkspaceDir(), "$safe.mp4")
                                        MediaConverterEngine.mergeVideos(
                                            context = ctx,
                                            inputUris = mergeVideosList.map { itemUri(it) },
                                            outputFile = outFile,
                                            resolution = mergeVideoRes,
                                            onProgress = { progress = it }
                                        ).onSuccess { f ->
                                            lastOutput = f to FileCategory.VIDEO
                                            onMessage("Đã ghép thành công: ${f.name}")
                                        }.onFailure { err ->
                                            onMessage("Lỗi ghép video: ${err.message}")
                                        }
                                        isProcessing = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) {
                                Text("Ghép ${mergeVideosList.size} Video thành 1 MP4")
                            }
                        }
                    }

                    5 -> { // TAB 5: MUX / ADD BACKGROUND AUDIO INTO VIDEO
                        PickedFileCard(
                            label = "1. Video gốc (sẽ thay bằng nhạc mới)",
                            item = muxVideoItem,
                            placeholder = "Chạm để chọn Video",
                            onPick = { pickerMode = "MUX_VIDEO" }
                        )
                        PickedFileCard(
                            label = "2. Bài nhạc nền (MP3 / M4A / WAV)",
                            item = muxAudioItem,
                            placeholder = "Chạm để chọn Nhạc nền",
                            onPick = { pickerMode = "MUX_AUDIO" }
                        )
                        if (muxVideoItem != null && muxAudioItem != null) {
                            OutlinedTextField(
                                value = muxOutName,
                                onValueChange = { muxOutName = it },
                                label = { Text("Tên Video đầu ra (.mp4)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                enabled = !isProcessing,
                                onClick = {
                                    val v = muxVideoItem ?: return@Button
                                    val a = muxAudioItem ?: return@Button
                                    scope.launch {
                                        isProcessing = true
                                        progress = 0f
                                        statusLabel = "Đang lồng nhạc nền vào Video..."
                                        val safe = muxOutName.trim().ifBlank { "Video_NhacNen" }.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                                        val outFile = File(repo.getWorkspaceDir(), "$safe.mp4")
                                        MediaConverterEngine.muxAudioIntoVideo(
                                            context = ctx,
                                            videoUri = itemUri(v),
                                            audioUri = itemUri(a),
                                            outputFile = outFile,
                                            onProgress = { progress = it }
                                        ).onSuccess { f ->
                                            lastOutput = f to FileCategory.VIDEO
                                            onMessage("Đã lồng nhạc thành công: ${f.name}")
                                        }.onFailure { err ->
                                            onMessage("Lỗi lồng nhạc: ${err.message}")
                                        }
                                        isProcessing = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) {
                                Text("Lồng nhạc vào Video & Xuất MP4")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Media File Picker Dialog
    pickerMode?.let { mode ->
        val candidates = when (mode) {
            "VIDEO", "VIDEO_MERGE", "MUX_VIDEO" -> videos
            "ANY_MEDIA" -> videosAndAudios
            else -> audios
        }
        val isMulti = mode == "AUDIO_MERGE" || mode == "VIDEO_MERGE"
        AlertDialog(
            onDismissRequest = { pickerMode = null },
            title = { Text("Chọn tệp (${candidates.size})") },
            text = {
                if (candidates.isEmpty()) {
                    Text("Không tìm thấy tệp phù hợp trên thiết bị.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(candidates, key = { it.id }) { item ->
                            val isChecked = when (mode) {
                                "AUDIO_MERGE" -> item in mergeList
                                "VIDEO_MERGE" -> item in mergeVideosList
                                else -> false
                            }
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 12.dp,
                                onClick = {
                                    when (mode) {
                                        "VIDEO" -> {
                                            pickedVideo = item
                                            pickerMode = null
                                        }
                                        "ANY_MEDIA" -> {
                                            pickedSourceForAudio = item
                                            pickerMode = null
                                        }
                                        "AUDIO_CUT" -> {
                                            pickedAudioForCut = item
                                            pickerMode = null
                                        }
                                        "AUDIO_MERGE" -> {
                                            if (item in mergeList) mergeList.remove(item) else mergeList.add(item)
                                        }
                                        "VIDEO_MERGE" -> {
                                            if (item in mergeVideosList) mergeVideosList.remove(item) else mergeVideosList.add(item)
                                        }
                                        "MUX_VIDEO" -> {
                                            muxVideoItem = item
                                            pickerMode = null
                                        }
                                        "MUX_AUDIO" -> {
                                            muxAudioItem = item
                                            pickerMode = null
                                        }
                                    }
                                }
                            ) {
                                Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (isMulti) {
                                        Checkbox(checked = isChecked, onCheckedChange = { checked ->
                                            val target = if (mode == "VIDEO_MERGE") mergeVideosList else mergeList
                                            if (checked) {
                                                if (item !in target) target.add(item)
                                            } else {
                                                target.remove(item)
                                            }
                                        })
                                    } else {
                                        CategoryIconBadge(item.category, size = 34.dp)
                                        Spacer(Modifier.width(10.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.name, color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                                        Text("${formatFileSize(item.sizeBytes)} • ${formatDuration(item.durationMs)}", color = g.textMuted, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickerMode = null }) { Text("Xong") } }
        )
    }
}

private suspend fun resolveDurationMs(context: android.content.Context, item: OmniFileItem): Long {
    if (item.durationMs > 1000L) return item.durationMs
    return withContext(Dispatchers.IO) {
        runCatching {
            val mmr = MediaMetadataRetriever()
            try {
                if (item.path.isNotBlank() && File(item.path).exists()) {
                    mmr.setDataSource(item.path)
                } else if (!item.uriString.isNullOrBlank()) {
                    mmr.setDataSource(context, Uri.parse(item.uriString))
                }
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 60_000L
            } finally {
                mmr.release()
            }
        }.getOrDefault(60_000L)
    }
}

@Composable
private fun PickedFileCard(
    label: String,
    item: OmniFileItem?,
    placeholder: String,
    onPick: () -> Unit
) {
    val g = LocalLiquidGlass.current
    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, accentGlow = g.accentCyan, onClick = onPick) {
        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (item != null) {
                CategoryIconBadge(item.category, size = 40.dp)
            } else {
                Icon(Icons.Rounded.VideoFile, contentDescription = null, tint = g.accentCyan, modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(label, fontSize = 11.sp, color = g.accentCyan, fontWeight = FontWeight.SemiBold)
                Text(
                    item?.name ?: placeholder,
                    style = MaterialTheme.typography.titleMedium,
                    color = g.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item != null) {
                    Text("${item.extension.uppercase()} • ${formatFileSize(item.sizeBytes)} • ${formatDuration(item.durationMs)}", fontSize = 11.5.sp, color = g.textMuted)
                }
            }
            Text("Đổi", color = g.accentCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SelectablePillRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val g = LocalLiquidGlass.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) g.accentCyan.copy(alpha = 0.2f) else g.glassSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = (if (selected) "●  " else "○  ") + label,
            color = if (selected) g.accentCyan else g.textPrimary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun FineBtn(label: String, onClick: () -> Unit) {
    val g = LocalLiquidGlass.current
    Text(
        text = label,
        fontSize = 10.5.sp,
        color = g.textPrimary,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(g.glassSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 5.dp)
    )
}
