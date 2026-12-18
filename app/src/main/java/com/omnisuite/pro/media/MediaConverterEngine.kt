package com.omnisuite.pro.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import de.sciss.jump3r.Main as Jump3rMain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.math.roundToInt

enum class VideoOutputFormat(val labelVi: String, val ext: String, val videoMime: String) {
    MP4_H264("MP4 (H.264 — Phổ biến nhất)", "mp4", MimeTypes.VIDEO_H264),
    MP4_H265("MP4 (H.265 HEVC — Siêu nhẹ)", "mp4", MimeTypes.VIDEO_H265),
    WEBM_VP9("WEBM (VP9 — Tối ưu Web)", "webm", MimeTypes.VIDEO_VP9),
    GP3_COMPACT("3GP (Di động siêu nhẹ)", "3gp", MimeTypes.VIDEO_H264)
}

enum class VideoResolutionPreset(val labelVi: String, val heightPx: Int) {
    ORIGINAL("Giữ nguyên gốc", 0),
    HD_1080("1080p Full HD", 1080),
    HD_720("720p HD", 720),
    SD_480("480p Nhẹ gửi Zalo", 480)
}

enum class AudioOutputFormat(val labelVi: String, val ext: String) {
    MP3("MP3 (Chuẩn quốc tế)", "mp3"),
    M4A("M4A (AAC chất lượng cao)", "m4a"),
    WAV("WAV (PCM Lossless không nén)", "wav")
}

enum class ImageBatchFormat(val labelVi: String, val ext: String) {
    WEBP("WebP (Siêu nhẹ)", "webp"),
    JPEG("JPG (Tương thích cao)", "jpg"),
    PNG("PNG (Không nén)", "png")
}

object MediaConverterEngine {

    /**
     * Đổi đuôi, nén độ phân giải và cắt Video tăng tốc phần cứng bằng Media3 Transformer.
     */
    @OptIn(UnstableApi::class)
    suspend fun convertOrTrimVideo(
        context: Context,
        inputUri: Uri,
        outputFile: File,
        format: VideoOutputFormat,
        resolution: VideoResolutionPreset,
        startMs: Long = 0L,
        endMs: Long = -1L,
        removeAudio: Boolean = false,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.Main) {
        runCatching {
            outputFile.parentFile?.mkdirs()
            if (outputFile.exists()) outputFile.delete()

            val mediaItemBuilder = MediaItem.Builder().setUri(inputUri)
            if (startMs > 0L || endMs > 0L) {
                val clipBuilder = MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startMs.coerceAtLeast(0L))
                if (endMs > startMs) {
                    clipBuilder.setEndPositionMs(endMs)
                }
                mediaItemBuilder.setClippingConfiguration(clipBuilder.build())
            }

            val videoEffects = buildList {
                if (resolution.heightPx > 0) {
                    add(Presentation.createForHeight(resolution.heightPx))
                }
            }

            val editedItem = EditedMediaItem.Builder(mediaItemBuilder.build())
                .setRemoveAudio(removeAudio)
                .setEffects(Effects(emptyList(), videoEffects))
                .build()

            val audioMime = if (format == VideoOutputFormat.WEBM_VP9) MimeTypes.AUDIO_OPUS else MimeTypes.AUDIO_AAC
            val transformerBuilder = Transformer.Builder(context)
                .setVideoMimeType(format.videoMime)
            if (!removeAudio) {
                transformerBuilder.setAudioMimeType(audioMime)
            }

            suspendCancellableCoroutine<File> { cont ->
                val handler = Handler(Looper.getMainLooper())
                val holder = ProgressHolder()
                var pollRunnable: Runnable? = null

                val transformer = transformerBuilder
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            pollRunnable?.let { handler.removeCallbacks(it) }
                            onProgress(1f)
                            if (cont.isActive) cont.resume(outputFile)
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            pollRunnable?.let { handler.removeCallbacks(it) }
                            if (cont.isActive) cont.cancel(exportException)
                        }
                    })
                    .build()

                pollRunnable = object : Runnable {
                    override fun run() {
                        val state = transformer.getProgress(holder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            onProgress((holder.progress / 100f).coerceIn(0f, 0.99f))
                        }
                        if (cont.isActive) {
                            handler.postDelayed(this, 250L)
                        }
                    }
                }

                transformer.start(editedItem, outputFile.absolutePath)
                handler.postDelayed(pollRunnable, 250L)

                cont.invokeOnCancellation {
                    pollRunnable.let { handler.removeCallbacks(it) }
                    transformer.cancel()
                }
            }
        }
    }

    /**
     * Xuất M4A (AAC) chất lượng cao từ Video hoặc Audio bất kỳ bằng Media3 Transformer (hỗ trợ cắt start..end).
     */
    @OptIn(UnstableApi::class)
    suspend fun convertToM4aViaTransformer(
        context: Context,
        inputUri: Uri,
        outputFile: File,
        startMs: Long = 0L,
        endMs: Long = -1L,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.Main) {
        runCatching {
            outputFile.parentFile?.mkdirs()
            if (outputFile.exists()) outputFile.delete()

            val itemBuilder = MediaItem.Builder().setUri(inputUri)
            if (startMs > 0L || endMs > 0L) {
                val clip = MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startMs.coerceAtLeast(0L))
                if (endMs > startMs) clip.setEndPositionMs(endMs)
                itemBuilder.setClippingConfiguration(clip.build())
            }

            val edited = EditedMediaItem.Builder(itemBuilder.build())
                .setRemoveVideo(true)
                .build()

            suspendCancellableCoroutine<File> { cont ->
                val handler = Handler(Looper.getMainLooper())
                val holder = ProgressHolder()
                var poll: Runnable? = null

                val transformer = Transformer.Builder(context)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            poll?.let { handler.removeCallbacks(it) }
                            onProgress(1f)
                            if (cont.isActive) cont.resume(outputFile)
                        }

                        override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                            poll?.let { handler.removeCallbacks(it) }
                            if (cont.isActive) cont.cancel(exportException)
                        }
                    })
                    .build()

                poll = object : Runnable {
                    override fun run() {
                        if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                            onProgress((holder.progress / 100f).coerceIn(0f, 0.99f))
                        }
                        if (cont.isActive) handler.postDelayed(this, 250L)
                    }
                }
                transformer.start(edited, outputFile.absolutePath)
                handler.postDelayed(poll, 250L)

                cont.invokeOnCancellation {
                    poll.let { handler.removeCallbacks(it) }
                    transformer.cancel()
                }
            }
        }
    }

    /**
     * Cắt MP3 siêu tốc ở mức khung (Frame-Accurate Lossless MP3 Cutter — không mã hóa lại, giữ 100% chất lượng gốc).
     */
    suspend fun trimMp3Lossless(
        sourceMp3: File,
        outputMp3: File,
        startMs: Long,
        endMs: Long,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(sourceMp3.exists()) { "Không tìm thấy tệp MP3 nguồn" }
            outputMp3.parentFile?.mkdirs()
            val data = sourceMp3.readBytes()
            require(data.size > 128) { "Tệp MP3 không hợp lệ" }

            var offset = 0
            // Skip ID3v2 header if present
            if (data.size >= 10 && data[0] == 'I'.code.toByte() && data[1] == 'D'.code.toByte() && data[2] == '3'.code.toByte()) {
                val tagSize = ((data[6].toInt() and 0x7F) shl 21) or
                    ((data[7].toInt() and 0x7F) shl 14) or
                    ((data[8].toInt() and 0x7F) shl 7) or
                    (data[9].toInt() and 0x7F)
                offset = (10 + tagSize).coerceAtMost(data.size)
            }

            val bitrateTableV1L3 = intArrayOf(0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 0)
            val bitrateTableV2L3 = intArrayOf(0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160, 0)
            val sampleRateV1 = intArrayOf(44100, 48000, 32000, 0)
            val sampleRateV2 = intArrayOf(22050, 24000, 16000, 0)
            val sampleRateV25 = intArrayOf(11025, 12000, 8000, 0)

            var currentTimeMs = 0.0
            var framesWritten = 0

            FileOutputStream(outputMp3).use { fos ->
                while (offset + 4 <= data.size) {
                    val b0 = data[offset].toInt() and 0xFF
                    val b1 = data[offset + 1].toInt() and 0xFF
                    if (b0 != 0xFF || (b1 and 0xE0) != 0xE0) {
                        offset++
                        continue
                    }

                    val versionBits = (b1 shr 3) and 0x03
                    val layerBits = (b1 shr 1) and 0x03
                    if (versionBits == 1 || layerBits != 1) { // Layer III only
                        offset++
                        continue
                    }

                    val b2 = data[offset + 2].toInt() and 0xFF
                    val bitrateIdx = (b2 shr 4) and 0x0F
                    val srIdx = (b2 shr 2) and 0x03
                    val padding = (b2 shr 1) and 0x01

                    val isV1 = versionBits == 3
                    val bitrateKbps = if (isV1) bitrateTableV1L3[bitrateIdx] else bitrateTableV2L3[bitrateIdx]
                    val sampleRate = when (versionBits) {
                        3 -> sampleRateV1[srIdx]
                        2 -> sampleRateV2[srIdx]
                        0 -> sampleRateV25[srIdx]
                        else -> 0
                    }
                    if (bitrateKbps == 0 || sampleRate == 0) {
                        offset++
                        continue
                    }

                    val samplesPerFrame = if (isV1) 1152 else 576
                    val frameLen = ((if (isV1) 144000 else 72000) * bitrateKbps) / sampleRate + padding
                    if (frameLen <= 4 || offset + frameLen > data.size) break

                    val frameDurationMs = (samplesPerFrame * 1000.0) / sampleRate
                    val inWindow = currentTimeMs >= startMs && (endMs <= startMs || currentTimeMs <= endMs)
                    if (inWindow) {
                        fos.write(data, offset, frameLen)
                        framesWritten++
                    }

                    currentTimeMs += frameDurationMs
                    offset += frameLen
                    if (framesWritten % 80 == 0) {
                        onProgress((offset.toFloat() / data.size.toFloat()).coerceIn(0f, 0.99f))
                    }
                    if (endMs > startMs && currentTimeMs > endMs + 100.0) break
                }
            }

            require(framesWritten > 0) { "Không đọc được khung MP3 trong đoạn thời gian đã chọn" }
            onProgress(1f)
            outputMp3
        }
    }

    /**
     * Chuyển đổi BẤT KỲ Video hoặc Audio nào sang MP3 (LAME 128–320 kbps), WAV (PCM 16-bit), hoặc M4A (AAC),
     * đồng thời hỗ trợ Cắt thời gian (startMs..endMs), Tăng/Giảm âm lượng (gainFactor) và Fade In / Fade Out!
     */
    suspend fun convertAudioOrVideo(
        context: Context,
        inputUri: Uri,
        inputPath: String,
        outputFile: File,
        format: AudioOutputFormat,
        mp3BitrateKbps: Int = 192,
        startMs: Long = 0L,
        endMs: Long = -1L,
        volumeGain: Float = 1.0f,
        applyFadeInOut: Boolean = false,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        if (format == AudioOutputFormat.M4A && volumeGain == 1.0f && !applyFadeInOut) {
            return@withContext convertToM4aViaTransformer(context, inputUri, outputFile, startMs, endMs, onProgress)
        }

        // Fast lossless path for MP3 -> MP3 cut without volume/fade DSP
        if (format == AudioOutputFormat.MP3 &&
            inputPath.lowercase().endsWith(".mp3") &&
            File(inputPath).exists() &&
            volumeGain == 1.0f &&
            !applyFadeInOut &&
            (startMs > 0L || endMs > 0L)
        ) {
            val fast = trimMp3Lossless(File(inputPath), outputFile, startMs, endMs, onProgress)
            if (fast.isSuccess) return@withContext fast
        }

        runCatching {
            outputFile.parentFile?.mkdirs()
            val tempWav = if (format == AudioOutputFormat.WAV) {
                outputFile
            } else {
                File(context.cacheDir, "omni_pcm_${System.currentTimeMillis()}.wav")
            }

            // Step 1: Decode audio track to WAV (0% -> 60% progress)
            decodeToWav(
                context = context,
                inputUri = inputUri,
                inputPath = inputPath,
                outputWav = tempWav,
                startMs = startMs,
                endMs = endMs,
                volumeGain = volumeGain,
                applyFadeInOut = applyFadeInOut
            ) { p ->
                val cap = if (format == AudioOutputFormat.WAV) 1.0f else 0.62f
                onProgress((p * cap).coerceIn(0f, cap))
            }

            when (format) {
                AudioOutputFormat.WAV -> {
                    onProgress(1f)
                    outputFile
                }

                AudioOutputFormat.MP3 -> {
                    onProgress(0.70f)
                    if (outputFile.exists()) outputFile.delete()
                    val code = Jump3rMain().run(
                        arrayOf(
                            "-b", mp3BitrateKbps.coerceIn(96, 320).toString(),
                            "-q", "5",
                            "--silent",
                            tempWav.absolutePath,
                            outputFile.absolutePath
                        )
                    )
                    tempWav.delete()
                    require(code == 0 && outputFile.exists() && outputFile.length() > 0L) {
                        "Mã hóa MP3 thất bại (mã $code)"
                    }
                    onProgress(1f)
                    outputFile
                }

                AudioOutputFormat.M4A -> {
                    val res = convertToM4aViaTransformer(
                        context = context,
                        inputUri = Uri.fromFile(tempWav),
                        outputFile = outputFile,
                        onProgress = { p -> onProgress(0.62f + p * 0.38f) }
                    )
                    tempWav.delete()
                    res.getOrThrow()
                }
            }
        }
    }

    /**
     * Ghép nhiều tệp nhạc (MP3 / M4A / WAV / FLAC / OGG) thành 1 tệp MP3 liền mạch.
     */
    suspend fun mergeAudiosToMp3(
        context: Context,
        inputs: List<Pair<Uri, String>>,
        outputMp3: File,
        mp3BitrateKbps: Int = 192,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(inputs.size >= 2) { "Vui lòng chọn ít nhất 2 bài nhạc để ghép" }
            outputMp3.parentFile?.mkdirs()

            val mergedWav = File(context.cacheDir, "omni_merge_${System.currentTimeMillis()}.wav")
            var targetSampleRate = 44100
            var targetChannels = 2
            var totalPcmBytes = 0L

            FileOutputStream(mergedWav).use { fos ->
                fos.write(ByteArray(44)) // Placeholder WAV header

                inputs.forEachIndexed { idx, (uri, path) ->
                    val pieceWav = File(context.cacheDir, "omni_piece_${idx}_${System.currentTimeMillis()}.wav")
                    val info = decodeToWav(
                        context = context,
                        inputUri = uri,
                        inputPath = path,
                        outputWav = pieceWav,
                        startMs = 0L,
                        endMs = -1L,
                        volumeGain = 1.0f,
                        applyFadeInOut = false
                    ) { p ->
                        val overall = ((idx + p) / inputs.size) * 0.68f
                        onProgress(overall.coerceIn(0f, 0.68f))
                    }
                    if (idx == 0) {
                        targetSampleRate = info.first
                        targetChannels = info.second
                    }
                    FileInputStream(pieceWav).use { fis ->
                        fis.skip(44)
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val r = fis.read(buf)
                            if (r <= 0) break
                            fos.write(buf, 0, r)
                            totalPcmBytes += r
                        }
                    }
                    pieceWav.delete()
                }
            }

            writeWavHeader(mergedWav, totalPcmBytes, targetSampleRate, targetChannels)
            onProgress(0.75f)
            if (outputMp3.exists()) outputMp3.delete()
            val exitCode = Jump3rMain().run(
                arrayOf(
                    "-b", mp3BitrateKbps.coerceIn(96, 320).toString(),
                    "-q", "5",
                    "--silent",
                    mergedWav.absolutePath,
                    outputMp3.absolutePath
                )
            )
            mergedWav.delete()
            require(exitCode == 0 && outputMp3.exists() && outputMp3.length() > 0L) {
                "Lỗi mã hóa tệp ghép MP3 (mã $exitCode)"
            }
            onProgress(1f)
            outputMp3
        }
    }

    /**
     * Giải mã luồng âm thanh bất kỳ (Video hoặc Audio) thành PCM WAV 16-bit bằng MediaExtractor + MediaCodec.
     * Hỗ trợ cắt thời gian chính xác, chỉnh âm lượng và Fade In/Out mượt mà.
     */
    private fun decodeToWav(
        context: Context,
        inputUri: Uri,
        inputPath: String,
        outputWav: File,
        startMs: Long,
        endMs: Long,
        volumeGain: Float,
        applyFadeInOut: Boolean,
        onProgress: (Float) -> Unit
    ): Pair<Int, Int> {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            if (inputPath.isNotBlank() && File(inputPath).exists()) {
                extractor.setDataSource(inputPath)
            } else {
                extractor.setDataSource(context, inputUri, null)
            }

            var audioTrack = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    format = fmt
                    break
                }
            }
            require(audioTrack >= 0 && format != null) { "Không tìm thấy luồng âm thanh trong tệp nguồn" }
            extractor.selectTrack(audioTrack)

            val mime = format.getString(MediaFormat.KEY_MIME)!!
            var sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
            var channelCount = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2
            val totalDurationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L

            val startUs = (startMs.coerceAtLeast(0L)) * 1000L
            val endUs = if (endMs > startMs) endMs * 1000L else if (totalDurationUs > 0L) totalDurationUs else Long.MAX_VALUE
            val targetDurationUs = (endUs - startUs).coerceAtLeast(1_000_000L)

            if (startUs > 0L) {
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var totalPcmBytes = 0L

            val fadeDurationUs = 1_800_000L // 1.8s smooth fade in/out

            FileOutputStream(outputWav).use { fos ->
                fos.write(ByteArray(44)) // Reserve WAV header

                while (!outputDone) {
                    if (!inputDone) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)!!
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            val sampleTimeUs = extractor.sampleTime
                            if (sampleSize < 0 || sampleTimeUs > endUs) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, sampleTimeUs, 0)
                                extractor.advance()
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFmt = codec.outputFormat
                            if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) channelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                        outIdx >= 0 -> {
                            val ptsUs = bufferInfo.presentationTimeUs
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && bufferInfo.size > 0 && ptsUs >= startUs && ptsUs <= endUs) {
                                val chunk = ByteArray(bufferInfo.size)
                                outBuf.position(bufferInfo.offset)
                                outBuf.get(chunk)

                                val effectiveGain = computeEffectiveGain(
                                    baseGain = volumeGain,
                                    applyFade = applyFadeInOut,
                                    relUs = ptsUs - startUs,
                                    totalUs = targetDurationUs,
                                    fadeUs = fadeDurationUs
                                )
                                if (effectiveGain != 1.0f) {
                                    applyPcm16Gain(chunk, effectiveGain)
                                }
                                fos.write(chunk)
                                totalPcmBytes += chunk.size

                                if (targetDurationUs > 0L && targetDurationUs < Long.MAX_VALUE / 2) {
                                    onProgress(((ptsUs - startUs).toFloat() / targetDurationUs.toFloat()).coerceIn(0f, 0.98f))
                                }
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputDone = true
                            }
                        }
                    }
                }
            }

            require(totalPcmBytes > 0L) { "Không trích xuất được dữ liệu âm thanh PCM" }
            writeWavHeader(outputWav, totalPcmBytes, sampleRate, channelCount)
            return sampleRate to channelCount
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun computeEffectiveGain(
        baseGain: Float,
        applyFade: Boolean,
        relUs: Long,
        totalUs: Long,
        fadeUs: Long
    ): Float {
        if (!applyFade) return baseGain
        var fade = 1f
        if (relUs in 0 until fadeUs) {
            fade = (relUs.toFloat() / fadeUs.toFloat()).coerceIn(0.05f, 1f)
        } else if (totalUs > fadeUs * 2 && relUs > totalUs - fadeUs) {
            fade = ((totalUs - relUs).toFloat() / fadeUs.toFloat()).coerceIn(0.05f, 1f)
        }
        return baseGain * fade
    }

    private fun applyPcm16Gain(pcmBytes: ByteArray, gain: Float) {
        val bb = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        var i = 0
        while (i + 1 < pcmBytes.size) {
            val sample = bb.getShort(i).toInt()
            val scaled = (sample * gain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            bb.putShort(i, scaled.toShort())
            i += 2
        }
    }

    private fun writeWavHeader(wavFile: File, pcmDataLen: Long, sampleRate: Int, channels: Int) {
        val byteRate = sampleRate * channels * 2
        val totalDataLen = pcmDataLen + 36
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen.toInt())
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort((channels * 2).toShort()) // block align
            putShort(16) // bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmDataLen.toInt())
        }.array()

        RandomAccessFile(wavFile, "rw").use { raf ->
            raf.seek(0)
            raf.write(header)
        }
    }

    /**
     * Ghép 2 hoặc nhiều Video nối tiếp nhau bằng Media3 Transformer Composition.
     */
    @OptIn(UnstableApi::class)
    suspend fun mergeVideos(
        context: Context,
        inputUris: List<Uri>,
        outputFile: File,
        resolution: VideoResolutionPreset = VideoResolutionPreset.HD_720,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.Main) {
        runCatching {
            require(inputUris.size >= 2) { "Vui lòng chọn ít nhất 2 video để ghép" }
            outputFile.parentFile?.mkdirs()
            if (outputFile.exists()) outputFile.delete()

            val videoEffects = buildList {
                if (resolution.heightPx > 0) add(Presentation.createForHeight(resolution.heightPx))
            }
            val editedItems = inputUris.map { uri ->
                EditedMediaItem.Builder(MediaItem.fromUri(uri))
                    .setEffects(Effects(emptyList(), videoEffects))
                    .build()
            }
            val sequence = EditedMediaItemSequence.Builder(editedItems).build()
            val composition = Composition.Builder(listOf(sequence)).build()

            runTransformerComposition(
                context = context,
                composition = composition,
                outputFile = outputFile,
                videoMime = MimeTypes.VIDEO_H264,
                audioMime = MimeTypes.AUDIO_AAC,
                onProgress = onProgress
            )
        }
    }

    /**
     * Ghép / Thay nhạc nền MP3/M4A/WAV vào Video bằng Media3 Composition đa rãnh (Video + Audio song song).
     */
    @OptIn(UnstableApi::class)
    suspend fun muxAudioIntoVideo(
        context: Context,
        videoUri: Uri,
        audioUri: Uri,
        outputFile: File,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.Main) {
        runCatching {
            outputFile.parentFile?.mkdirs()
            if (outputFile.exists()) outputFile.delete()

            val videoOnly = EditedMediaItem.Builder(MediaItem.fromUri(videoUri))
                .setRemoveAudio(true)
                .build()
            val audioOnly = EditedMediaItem.Builder(MediaItem.fromUri(audioUri))
                .setRemoveVideo(true)
                .build()

            val videoSeq = EditedMediaItemSequence.Builder(listOf(videoOnly)).build()
            val audioSeq = EditedMediaItemSequence.Builder(listOf(audioOnly)).build()
            val composition = Composition.Builder(listOf(videoSeq, audioSeq)).build()

            runTransformerComposition(
                context = context,
                composition = composition,
                outputFile = outputFile,
                videoMime = MimeTypes.VIDEO_H264,
                audioMime = MimeTypes.AUDIO_AAC,
                onProgress = onProgress
            )
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun runTransformerComposition(
        context: Context,
        composition: Composition,
        outputFile: File,
        videoMime: String,
        audioMime: String,
        onProgress: (Float) -> Unit
    ): File = suspendCancellableCoroutine { cont ->
        val handler = Handler(Looper.getMainLooper())
        val holder = ProgressHolder()
        var pollRunnable: Runnable? = null

        val transformer = Transformer.Builder(context)
            .setVideoMimeType(videoMime)
            .setAudioMimeType(audioMime)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(comp: Composition, exportResult: ExportResult) {
                    pollRunnable?.let { handler.removeCallbacks(it) }
                    onProgress(1f)
                    if (cont.isActive) cont.resume(outputFile)
                }

                override fun onError(comp: Composition, exportResult: ExportResult, exportException: ExportException) {
                    pollRunnable?.let { handler.removeCallbacks(it) }
                    if (cont.isActive) cont.cancel(exportException)
                }
            })
            .build()

        pollRunnable = object : Runnable {
            override fun run() {
                if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress((holder.progress / 100f).coerceIn(0f, 0.99f))
                }
                if (cont.isActive) handler.postDelayed(this, 250L)
            }
        }

        transformer.start(composition, outputFile.absolutePath)
        handler.postDelayed(pollRunnable, 250L)

        cont.invokeOnCancellation {
            pollRunnable.let { handler.removeCallbacks(it) }
            transformer.cancel()
        }
    }

    /**
     * Nén & đổi định dạng ảnh hàng loạt (WebP / JPG / PNG) kèm tùy chọn thu nhỏ kích thước tối đa.
     */
    suspend fun batchConvertImages(
        sourceFiles: List<File>,
        outputDir: File,
        format: ImageBatchFormat,
        quality: Int = 82,
        maxDimPx: Int = 1920,
        onProgress: (Float) -> Unit = {}
    ): Result<List<File>> = withContext(Dispatchers.IO) {
        runCatching {
            require(sourceFiles.isNotEmpty()) { "Chưa chọn ảnh nào để nén" }
            outputDir.mkdirs()
            val outFiles = mutableListOf<File>()
            val compressFmt = when (format) {
                ImageBatchFormat.JPEG -> Bitmap.CompressFormat.JPEG
                ImageBatchFormat.PNG -> Bitmap.CompressFormat.PNG
                ImageBatchFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
            }
            val safeQuality = quality.coerceIn(35, 100)

            sourceFiles.forEachIndexed { idx, src ->
                if (!src.exists()) return@forEachIndexed
                val raw = BitmapFactory.decodeFile(src.absolutePath) ?: return@forEachIndexed
                val scaled = if (maxDimPx > 0 && (raw.width > maxDimPx || raw.height > maxDimPx)) {
                    val ratio = minOf(maxDimPx.toFloat() / raw.width, maxDimPx.toFloat() / raw.height)
                    val nw = (raw.width * ratio).roundToInt().coerceAtLeast(1)
                    val nh = (raw.height * ratio).roundToInt().coerceAtLeast(1)
                    Bitmap.createScaledBitmap(raw, nw, nh, true).also {
                        if (it !== raw) raw.recycle()
                    }
                } else {
                    raw
                }
                val dst = File(outputDir, "${src.nameWithoutExtension}_opt_${System.currentTimeMillis() % 10000}.${format.ext}")
                FileOutputStream(dst).use { fos ->
                    scaled.compress(compressFmt, safeQuality, fos)
                }
                scaled.recycle()
                outFiles.add(dst)
                onProgress((idx + 1).toFloat() / sourceFiles.size.toFloat())
            }
            outFiles
        }
    }
}
