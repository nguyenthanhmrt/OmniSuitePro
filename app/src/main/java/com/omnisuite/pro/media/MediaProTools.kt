package com.omnisuite.pro.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer

data class LyricLine(
    val timeMs: Long,
    val text: String
)

enum class ImageExportFormat(val label: String, val ext: String) {
    JPEG("JPG (Nhẹ, phổ biến)", "jpg"),
    PNG("PNG (Không nén mất nét)", "png"),
    WEBP("WEBP (Siêu nhẹ hiện đại)", "webp")
}

object MediaProTools {

    /**
     * Tách luồng âm thanh gốc từ Video (MP4/MOV/MKV/M4V) sang tệp .m4a siêu tốc bằng MediaExtractor + MediaMuxer.
     */
    suspend fun extractAudioFromVideo(
        context: Context,
        videoUri: Uri,
        videoPath: String,
        outputM4a: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            outputM4a.parentFile?.mkdirs()
            val extractor = MediaExtractor()
            try {
                if (videoPath.isNotBlank() && File(videoPath).exists()) {
                    extractor.setDataSource(videoPath)
                } else {
                    extractor.setDataSource(context, videoUri, null)
                }

                var audioTrackIndex = -1
                var audioFormat: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                    if (mime.startsWith("audio/")) {
                        audioTrackIndex = i
                        audioFormat = fmt
                        break
                    }
                }
                require(audioTrackIndex >= 0 && audioFormat != null) { "Video này không có luồng âm thanh" }

                extractor.selectTrack(audioTrackIndex)
                val muxer = MediaMuxer(outputM4a.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                try {
                    val dstTrack = muxer.addTrack(audioFormat)
                    muxer.start()
                    val bufSize = runCatching { audioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) }
                        .getOrDefault(256 * 1024).coerceAtLeast(64 * 1024)
                    val buffer = ByteBuffer.allocate(bufSize)
                    val info = MediaCodec.BufferInfo()

                    while (true) {
                        info.offset = 0
                        info.size = extractor.readSampleData(buffer, 0)
                        if (info.size < 0) break
                        info.presentationTimeUs = extractor.sampleTime
                        val flags = extractor.sampleFlags
                        info.flags = if ((flags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                        muxer.writeSampleData(dstTrack, buffer, info)
                        extractor.advance()
                    }
                    muxer.stop()
                } finally {
                    muxer.release()
                }
            } finally {
                extractor.release()
            }
            outputM4a
        }
    }

    /**
     * Chụp khung hình sắc nét tại vị trí hiện tại của Video.
     */
    suspend fun captureVideoFrame(
        context: Context,
        videoUri: Uri,
        videoPath: String,
        positionMs: Long,
        outputPng: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            outputPng.parentFile?.mkdirs()
            val retriever = MediaMetadataRetriever()
            try {
                if (videoPath.isNotBlank() && File(videoPath).exists()) {
                    retriever.setDataSource(videoPath)
                } else {
                    retriever.setDataSource(context, videoUri)
                }
                val bmp = retriever.getFrameAtTime(positionMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                    ?: retriever.getFrameAtTime(positionMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: error("Không thể chụp khung hình tại thời điểm này")
                FileOutputStream(outputPng).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
                bmp.recycle()
            } finally {
                retriever.release()
            }
            outputPng
        }
    }

    /**
     * Chuyển đổi định dạng & nén dung lượng ảnh (JPG / PNG / WEBP).
     */
    suspend fun convertImage(
        sourceFile: File,
        format: ImageExportFormat,
        quality: Int,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            outputFile.parentFile?.mkdirs()
            val bmp = BitmapFactory.decodeFile(sourceFile.absolutePath) ?: error("Không thể đọc ảnh nguồn")
            val compressFmt = when (format) {
                ImageExportFormat.JPEG -> Bitmap.CompressFormat.JPEG
                ImageExportFormat.PNG -> Bitmap.CompressFormat.PNG
                ImageExportFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
            }
            FileOutputStream(outputFile).use { bmp.compress(compressFmt, quality.coerceIn(20, 100), it) }
            bmp.recycle()
            outputFile
        }
    }

    /**
     * Tìm tự động tệp .lrc cùng tên bên cạnh bài hát và phân tích thành danh sách lời đồng bộ thời gian.
     */
    suspend fun findAndParseLrcForTrack(audioPath: String): List<LyricLine> = withContext(Dispatchers.IO) {
        if (audioPath.isBlank()) return@withContext emptyList()
        val audioFile = File(audioPath)
        val lrcFile = File(audioFile.parentFile, "${audioFile.nameWithoutExtension}.lrc")
        if (!lrcFile.exists()) return@withContext emptyList()
        parseLrcText(runCatching { lrcFile.readText(Charsets.UTF_8) }.getOrDefault(""))
    }

    fun parseLrcText(raw: String): List<LyricLine> {
        val result = mutableListOf<LyricLine>()
        val regex = Regex("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?]")
        for (line in raw.lines()) {
            val matches = regex.findAll(line).toList()
            if (matches.isEmpty()) continue
            val lyricText = line.replace(regex, "").trim()
            if (lyricText.isEmpty()) continue
            for (m in matches) {
                val min = m.groupValues[1].toLongOrNull() ?: 0L
                val sec = m.groupValues[2].toLongOrNull() ?: 0L
                val fracStr = m.groupValues[3]
                val ms = when (fracStr.length) {
                    1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                    3 -> fracStr.toLongOrNull() ?: 0L
                    else -> 0L
                }
                result.add(LyricLine(min * 60_000L + sec * 1000L + ms, lyricText))
            }
        }
        return result.sortedBy { it.timeMs }
    }
}
