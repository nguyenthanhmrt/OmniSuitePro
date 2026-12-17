package com.omnisuite.pro.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.util.Rational
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.runtime.rememberCoroutineScope
import com.omnisuite.pro.data.FileRepository
import com.omnisuite.pro.media.MediaProTools
import kotlinx.coroutines.launch
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.model.formatDuration
import com.omnisuite.pro.ui.theme.LocalLiquidGlass
import kotlinx.coroutines.delay
import java.io.File

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    fileItem: OmniFileItem,
    repo: FileRepository,
    onClose: () -> Unit,
    onMessage: (String) -> Unit
) {
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    val g = LocalLiquidGlass.current
    val scope = rememberCoroutineScope()
    val audioManager = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    val videoUri = remember(fileItem.id) {
        if (!fileItem.uriString.isNullOrBlank()) Uri.parse(fileItem.uriString)
        else Uri.fromFile(File(fileItem.path))
    }

    val exoPlayer = remember(fileItem.id) {
        ExoPlayer.Builder(ctx).build().apply {
            setMediaItem(MediaItem.fromUri(videoUri))
            prepare()
            playWhenReady = true
        }
    }

    var isPlaying by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(fileItem.durationMs.coerceAtLeast(1L)) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    var isLooping by remember { mutableStateOf(false) }
    var isLandscape by remember { mutableStateOf(false) }

    // Gesture HUD state
    var hudText by remember { mutableStateOf<String?>(null) }
    var brightness by remember { mutableFloatStateOf(activity?.window?.attributes?.screenBrightness?.takeIf { it > 0 } ?: 0.6f) }

    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { subUri ->
        if (subUri != null) {
            val mime = if (subUri.toString().lowercase().endsWith(".vtt")) MimeTypes.TEXT_VTT else MimeTypes.APPLICATION_SUBRIP
            val subConfig = MediaItem.SubtitleConfiguration.Builder(subUri)
                .setMimeType(mime)
                .setLanguage("vi")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            val curPos = exoPlayer.currentPosition
            val newItem = MediaItem.Builder()
                .setUri(videoUri)
                .setSubtitleConfigurations(listOf(subConfig))
                .build()
            exoPlayer.setMediaItem(newItem, curPos)
            exoPlayer.prepare()
            exoPlayer.play()
            onMessage("Đã nạp phụ đề ngoài")
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(1L)
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (exoPlayer.duration > 0) durationMs = exoPlayer.duration
            delay(350L)
        }
    }

    LaunchedEffect(hudText) {
        if (hudText != null) {
            delay(1100L)
            hudText = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(isLocked) {
                detectTapGestures(
                    onTap = { controlsVisible = !controlsVisible },
                    onDoubleTap = { pos ->
                        if (isLocked) return@detectTapGestures
                        if (pos.x < size.width / 2f) {
                            exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                            hudText = "⏪ -10 giây"
                        } else {
                            exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs))
                            hudText = "⏩ +10 giây"
                        }
                    }
                )
            }
            .pointerInput(isLocked) {
                detectVerticalDragGestures { change, dragAmount ->
                    if (isLocked) return@detectVerticalDragGestures
                    change.consume()
                    val isLeft = change.position.x < size.width / 2f
                    if (isLeft) {
                        brightness = (brightness - dragAmount / 700f).coerceIn(0.05f, 1f)
                        activity?.window?.let { win ->
                            val lp = win.attributes
                            lp.screenBrightness = brightness
                            win.attributes = lp
                        }
                        hudText = "☀️ Độ sáng ${(brightness * 100).toInt()}%"
                    } else {
                        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                        val delta = if (dragAmount < -18f) 1 else if (dragAmount > 18f) -1 else 0
                        if (delta != 0) {
                            val nextVol = (curVol + delta).coerceIn(0, maxVol)
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                            hudText = "🔊 Âm lượng ${(nextVol * 100 / maxVol)}%"
                        }
                    }
                }
            }
            .pointerInput(isLocked) {
                detectHorizontalDragGestures { change, dragAmount ->
                    if (isLocked) return@detectHorizontalDragGestures
                    change.consume()
                    val deltaMs = (dragAmount * 65f).toLong()
                    val target = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, durationMs)
                    exoPlayer.seekTo(target)
                    hudText = "⏩ ${formatDuration(target)} / ${formatDuration(durationMs)}"
                }
            }
    ) {
        AndroidView(
            factory = { c ->
                PlayerView(c).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    keepScreenOn = true
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Gesture HUD Pill
        hudText?.let { msg ->
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xBB0A1020))
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(msg, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
        }

        if (controlsVisible) {
            if (isLocked) {
                IconButton(
                    onClick = { isLocked = false },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(16.dp)
                        .clip(CircleShape)
                        .background(Color(0x99000000))
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Mở khóa", tint = g.accentCyan)
                }
            } else {
                // Top Overlay
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(Color(0x88000000))
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Quay lại", tint = Color.White)
                    }
                    Text(
                        fileItem.name,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        scope.launch {
                            val outPng = File(repo.getWorkspaceDir(), "${fileItem.name.substringBeforeLast('.')}_frame_${positionMs / 1000}s.png")
                            MediaProTools.captureVideoFrame(ctx, videoUri, fileItem.path, positionMs, outPng)
                                .onSuccess { onMessage("Đã chụp khung hình: ${it.name}") }
                                .onFailure { onMessage("Lỗi chụp khung hình: ${it.message}") }
                        }
                    }) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = "Chụp khung hình", tint = Color.White)
                    }
                    IconButton(onClick = {
                        scope.launch {
                            hudText = "Đang tách âm thanh..."
                            val outM4a = File(repo.getWorkspaceDir(), "${fileItem.name.substringBeforeLast('.')}_audio.m4a")
                            MediaProTools.extractAudioFromVideo(ctx, videoUri, fileItem.path, outM4a)
                                .onSuccess { onMessage("Đã tách âm thanh: ${it.name}") }
                                .onFailure { onMessage("Lỗi tách âm thanh: ${it.message}") }
                        }
                    }) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = "Tách âm thanh", tint = g.accentViolet)
                    }
                    IconButton(onClick = {
                        runCatching {
                            val params = PictureInPictureParams.Builder()
                                .setAspectRatio(Rational(16, 9))
                                .build()
                            activity?.enterPictureInPictureMode(params)
                        }.onFailure { onMessage("Thiết bị không hỗ trợ PiP") }
                    }) {
                        Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "Cửa sổ nổi PiP", tint = g.accentCyan)
                    }
                    IconButton(onClick = { subtitlePicker.launch(arrayOf("*/*")) }) {
                        Icon(Icons.Rounded.ClosedCaption, contentDescription = "Phụ đề", tint = Color.White)
                    }
                    IconButton(onClick = {
                        isLandscape = !isLandscape
                        activity?.requestedOrientation = if (isLandscape) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        }
                    }) {
                        Icon(Icons.Rounded.ScreenRotation, contentDescription = "Xoay màn hình", tint = Color.White)
                    }
                }

                // Center Play/Seek Buttons
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(26.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
                        modifier = Modifier.size(52.dp).clip(CircleShape).background(Color(0x77000000))
                    ) {
                        Icon(Icons.Rounded.Replay10, contentDescription = "-10s", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    IconButton(
                        onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                        modifier = Modifier.size(66.dp).clip(CircleShape).background(g.accentCyan.copy(alpha = 0.9f))
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Phát/Dừng",
                            tint = Color(0xFF04060B),
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    IconButton(
                        onClick = { exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs)) },
                        modifier = Modifier.size(52.dp).clip(CircleShape).background(Color(0x77000000))
                    ) {
                        Icon(Icons.Rounded.Forward10, contentDescription = "+10s", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                }

                // Bottom Overlay
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color(0x99000000))
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatDuration(positionMs), color = Color.White, fontSize = 12.sp)
                        Slider(
                            value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                            onValueChange = { exoPlayer.seekTo(it.toLong()) },
                            valueRange = 0f..durationMs.toFloat(),
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                        )
                        Text(formatDuration(durationMs), color = Color(0xFFCBD5E1), fontSize = 12.sp)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.BrightnessHigh, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(14.dp))
                            Text(" Vuốt trái: Sáng  •  ", color = Color(0xFF94A3B8), fontSize = 11.sp)
                            Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(14.dp))
                            Text(" Phải: Âm", color = Color(0xFF94A3B8), fontSize = 11.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${speed}x",
                                color = g.accentCyan,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(g.accentCyan.copy(alpha = 0.2f))
                                    .clickable {
                                        val steps = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                                        val nextIdx = (steps.indexOf(speed) + 1) % steps.size
                                        speed = steps[nextIdx]
                                        exoPlayer.setPlaybackSpeed(speed)
                                        hudText = "Tốc độ phát: ${speed}x"
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                            IconButton(
                                onClick = {
                                    isLooping = !isLooping
                                    exoPlayer.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.Repeat, contentDescription = "Lặp", tint = if (isLooping) g.accentCyan else Color.White)
                            }
                            IconButton(onClick = { isLocked = true }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.LockOpen, contentDescription = "Khóa cảm ứng", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}
