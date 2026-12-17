package com.omnisuite.pro.media

import android.content.Context
import android.content.Intent
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.omnisuite.pro.model.OmniFileItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class EqBandState(
    val index: Int,
    val centerFreqHz: Int,
    val levelMb: Int,
    val minMb: Int,
    val maxMb: Int
)

data class AudioPlayerState(
    val queue: List<OmniFileItem> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val eqEnabled: Boolean = false,
    val eqBands: List<EqBandState> = emptyList(),
    val bassBoostStrength: Int = 0, // 0..1000
    val sleepTimerRemainingSec: Int = 0
) {
    val currentTrack: OmniFileItem? get() = queue.getOrNull(currentIndex)
}

/**
 * Trung tâm điều khiển phát nhạc nền dùng chung giữa AudioPlaybackService & Compose UI.
 */
object OmniAudioController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var player: ExoPlayer? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var tickerJob: Job? = null
    private var sleepJob: Job? = null

    private val _state = MutableStateFlow(AudioPlayerState())
    val state: StateFlow<AudioPlayerState> = _state.asStateFlow()

    @OptIn(UnstableApi::class)
    fun ensurePlayer(context: Context): ExoPlayer {
        player?.let { return it }
        val appCtx = context.applicationContext
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val exo = ExoPlayer.Builder(appCtx)
            .setAudioAttributes(attrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        exo.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
                if (isPlaying) attachAudioEffectsIfNeeded(exo.audioSessionId)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                _state.update {
                    it.copy(
                        currentIndex = exo.currentMediaItemIndex,
                        durationMs = exo.duration.coerceAtLeast(0L)
                    )
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    _state.update { it.copy(durationMs = exo.duration.coerceAtLeast(0L)) }
                    attachAudioEffectsIfNeeded(exo.audioSessionId)
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                attachAudioEffectsIfNeeded(audioSessionId)
            }
        })

        player = exo
        startTicker()
        return exo
    }

    private fun startTicker() {
        if (tickerJob != null) return
        tickerJob = scope.launch {
            while (isActive) {
                val exo = player
                if (exo != null && exo.mediaItemCount > 0) {
                    _state.update {
                        it.copy(
                            positionMs = exo.currentPosition.coerceAtLeast(0L),
                            durationMs = exo.duration.coerceAtLeast(it.durationMs),
                            currentIndex = exo.currentMediaItemIndex,
                            isPlaying = exo.isPlaying
                        )
                    }
                }
                delay(350L)
            }
        }
    }

    fun playQueue(context: Context, queue: List<OmniFileItem>, startIndex: Int) {
        if (queue.isEmpty()) return
        val appCtx = context.applicationContext
        runCatching {
            val svcIntent = Intent(appCtx, AudioPlaybackService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appCtx.startForegroundService(svcIntent)
            } else {
                appCtx.startService(svcIntent)
            }
        }

        val exo = ensurePlayer(appCtx)
        val safeIdx = startIndex.coerceIn(0, queue.lastIndex)
        val items = queue.map { track ->
            val uri = if (!track.uriString.isNullOrBlank()) {
                Uri.parse(track.uriString)
            } else {
                Uri.fromFile(File(track.path))
            }
            MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(track.name.substringBeforeLast('.'))
                        .setArtist(track.artist.ifBlank { "OmniSuite Music" })
                        .setAlbumTitle(track.album)
                        .build()
                )
                .build()
        }

        _state.update {
            it.copy(
                queue = queue,
                currentIndex = safeIdx,
                durationMs = queue[safeIdx].durationMs
            )
        }
        exo.setMediaItems(items, safeIdx, 0L)
        exo.prepare()
        exo.play()
    }

    fun togglePlayPause() {
        val exo = player ?: return
        if (exo.isPlaying) exo.pause() else exo.play()
    }

    fun seekTo(ms: Long) {
        player?.seekTo(ms.coerceAtLeast(0L))
        _state.update { it.copy(positionMs = ms.coerceAtLeast(0L)) }
    }

    fun next() {
        val exo = player ?: return
        if (exo.hasNextMediaItem()) exo.seekToNextMediaItem() else if (exo.mediaItemCount > 0) exo.seekTo(0, 0L)
    }

    fun previous() {
        val exo = player ?: return
        if (exo.currentPosition > 3500L) {
            exo.seekTo(0L)
        } else if (exo.hasPreviousMediaItem()) {
            exo.seekToPreviousMediaItem()
        }
    }

    fun skipToIndex(index: Int) {
        val exo = player ?: return
        if (index in 0 until exo.mediaItemCount) {
            exo.seekTo(index, 0L)
            exo.play()
        }
    }

    fun toggleShuffle() {
        val exo = player ?: return
        val nextVal = !exo.shuffleModeEnabled
        exo.shuffleModeEnabled = nextVal
        _state.update { it.copy(shuffleEnabled = nextVal) }
    }

    fun cycleRepeatMode() {
        val exo = player ?: return
        val nextMode = when (exo.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        exo.repeatMode = nextMode
        _state.update { it.copy(repeatMode = nextMode) }
    }

    fun stopAndClear() {
        player?.stop()
        player?.clearMediaItems()
        _state.update { it.copy(queue = emptyList(), currentIndex = -1, isPlaying = false, positionMs = 0L) }
    }

    private fun attachAudioEffectsIfNeeded(sessionId: Int) {
        if (sessionId <= 0) return
        if (equalizer != null) return
        runCatching {
            val eq = Equalizer(0, sessionId)
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            val bands = List(eq.numberOfBands.toInt()) { i ->
                EqBandState(
                    index = i,
                    centerFreqHz = eq.getCenterFreq(i.toShort()) / 1000,
                    levelMb = eq.getBandLevel(i.toShort()).toInt(),
                    minMb = minMb,
                    maxMb = maxMb
                )
            }
            eq.enabled = _state.value.eqEnabled
            equalizer = eq

            val bb = BassBoost(0, sessionId)
            bb.enabled = _state.value.eqEnabled && _state.value.bassBoostStrength > 0
            bassBoost = bb

            _state.update { it.copy(eqBands = bands) }
        }
    }

    fun setEqEnabled(enabled: Boolean) {
        runCatching {
            equalizer?.enabled = enabled
            bassBoost?.enabled = enabled && _state.value.bassBoostStrength > 0
        }
        _state.update { it.copy(eqEnabled = enabled) }
    }

    fun setEqBandLevel(bandIndex: Int, levelMb: Int) {
        runCatching {
            equalizer?.setBandLevel(bandIndex.toShort(), levelMb.toShort())
        }
        _state.update { st ->
            st.copy(
                eqBands = st.eqBands.map { if (it.index == bandIndex) it.copy(levelMb = levelMb) else it }
            )
        }
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching {
            bassBoost?.enabled = _state.value.eqEnabled && clamped > 0
            bassBoost?.setStrength(clamped.toShort())
        }
        _state.update { it.copy(bassBoostStrength = clamped) }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingSec = 0) }
            return
        }
        var remaining = minutes * 60
        _state.update { it.copy(sleepTimerRemainingSec = remaining) }
        sleepJob = scope.launch {
            while (remaining > 0 && isActive) {
                delay(1000L)
                remaining--
                _state.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            if (remaining <= 0) {
                player?.pause()
            }
        }
    }

    fun releaseAll() {
        tickerJob?.cancel()
        tickerJob = null
        sleepJob?.cancel()
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
        player?.release()
        player = null
    }
}

class AudioPlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val exo = OmniAudioController.ensurePlayer(this)
        mediaSession = MediaSession.Builder(this, exo).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }
}
