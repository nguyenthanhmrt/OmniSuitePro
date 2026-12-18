package com.omnisuite.pro.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class FileCategory(
    val labelVi: String,
    val shortBadge: String,
    val accentHex: Long,
    val extensions: Set<String>
) {
    ALL("Tất cả", "ALL", 0xFF38BDF8, emptySet()),
    WORD("Word", "DOCX", 0xFF3B82F6, setOf("docx", "doc", "rtf", "odt")),
    EXCEL("Excel", "XLSX", 0xFF10B981, setOf("xlsx", "xls", "csv", "tsv")),
    PPT("Slide", "PPTX", 0xFFF97316, setOf("pptx", "ppt")),
    PDF("PDF", "PDF", 0xFFEF4444, setOf("pdf")),
    TEXT("Văn bản", "TXT", 0xFF8B5CF6, setOf("txt", "md", "markdown", "json", "xml", "html", "htm", "kt", "java", "py", "js", "css", "yaml", "yml", "log", "ini")),
    EBOOK("Sách EPUB", "EPUB", 0xFF14B8A6, setOf("epub")),
    IMAGE("Ảnh", "IMG", 0xFFEC4899, setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")),
    VIDEO("Video", "VID", 0xFF06B6D4, setOf("mp4", "mkv", "webm", "avi", "mov", "3gp", "m4v", "ts", "flv")),
    AUDIO("Nhạc", "MP3", 0xFFA855F7, setOf("mp3", "flac", "wav", "aac", "m4a", "ogg", "opus", "amr", "wma")),
    ZIP("Nén", "ZIP", 0xFFEAB308, setOf("zip", "jar", "cbz", "tar", "gz", "tgz")),
    OTHER("Khác", "FILE", 0xFF64748B, emptySet());

    companion object {
        fun fromExtension(ext: String): FileCategory {
            val clean = ext.lowercase(Locale.ROOT).trimStart('.')
            return entries.firstOrNull { it != ALL && it != OTHER && clean in it.extensions } ?: OTHER
        }

        fun fromMimeType(mime: String?): FileCategory {
            val m = mime?.lowercase(Locale.ROOT) ?: return OTHER
            return when {
                m == "application/pdf" -> PDF
                m.contains("wordprocessingml") || m == "application/msword" -> WORD
                m.contains("spreadsheetml") || m == "application/vnd.ms-excel" || m.contains("csv") -> EXCEL
                m.contains("presentationml") || m == "application/vnd.ms-powerpoint" -> PPT
                m.startsWith("image/") -> IMAGE
                m.startsWith("video/") -> VIDEO
                m.startsWith("audio/") -> AUDIO
                m.contains("epub") -> EBOOK
                m.contains("zip") || m.contains("tar") || m.contains("gzip") -> ZIP
                m.startsWith("text/") || m.contains("json") || m.contains("xml") -> TEXT
                else -> OTHER
            }
        }
    }
}

data class OmniFileItem(
    val id: String,
    val name: String,
    val path: String,
    val uriString: String? = null,
    val extension: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val category: FileCategory,
    val durationMs: Long = 0L,
    val artist: String = "",
    val album: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val isFavorite: Boolean = false,
    val isVaultTemp: Boolean = false
)

enum class SortMode(val labelVi: String) {
    DATE_DESC("Mới nhất"),
    NAME_ASC("Tên A → Z"),
    SIZE_DESC("Dung lượng lớn"),
    TYPE("Theo loại tệp")
}

enum class AppThemeMode(val labelVi: String) {
    AMOLED_DARK("AMOLED Tối"),
    LIGHT_FROST("Kính Sáng"),
    SYSTEM("Theo hệ thống")
}

data class AudioPlaylist(
    val id: String,
    val name: String,
    val trackPaths: List<String>,
    val createdAt: Long = System.currentTimeMillis()
)

data class VaultEntry(
    val id: String,
    val originalName: String,
    val originalPath: String,
    val category: FileCategory,
    val extension: String,
    val sizeBytes: Long,
    val encryptedFileName: String,
    val ivBase64: String,
    val lockedAt: Long
)

data class ZipEntryItem(
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val compressedSize: Long,
    val lastModified: Long
)

data class StorageStats(
    val totalBytes: Long = 0L,
    val freeBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val officePdfCount: Int = 0,
    val mediaCount: Int = 0
)

enum class MainTab(val labelVi: String) {
    HOME("Trang chủ"),
    FILES("Tài liệu"),
    MEDIA("Media"),
    TOOLS("Công cụ"),
    VAULT("Kho ẩn")
}

sealed class ActiveViewer {
    data object None : ActiveViewer()
    data class Docx(val file: OmniFileItem) : ActiveViewer()
    data class Xlsx(val file: OmniFileItem) : ActiveViewer()
    data class Pptx(val file: OmniFileItem) : ActiveViewer()
    data class Text(val file: OmniFileItem) : ActiveViewer()
    data class Epub(val file: OmniFileItem) : ActiveViewer()
    data class Pdf(val file: OmniFileItem) : ActiveViewer()
    data class Image(val file: OmniFileItem, val gallery: List<OmniFileItem>) : ActiveViewer()
    data class Video(val file: OmniFileItem) : ActiveViewer()
    data class Music(val track: OmniFileItem, val queue: List<OmniFileItem>) : ActiveViewer()
    data class Zip(val file: OmniFileItem) : ActiveViewer()
    data object Scanner : ActiveViewer()
    data class MediaConverter(val initialTab: Int = 0, val preselectedFile: OmniFileItem? = null) : ActiveViewer()
    data class QrStudio(val initialText: String = "") : ActiveViewer()
    data class PhotoCollage(val initialPhotos: List<OmniFileItem> = emptyList()) : ActiveViewer()
}

fun ActiveViewer.tabLabelOrNull(): String? = when (this) {
    is ActiveViewer.Docx -> file.name
    is ActiveViewer.Xlsx -> file.name
    is ActiveViewer.Pptx -> file.name
    is ActiveViewer.Text -> file.name
    is ActiveViewer.Epub -> file.name
    is ActiveViewer.Pdf -> file.name
    else -> null
}

fun ActiveViewer.tabKeyOrNull(): String? = when (this) {
    is ActiveViewer.Docx -> "docx_${file.id}"
    is ActiveViewer.Xlsx -> "xlsx_${file.id}"
    is ActiveViewer.Pptx -> "pptx_${file.id}"
    is ActiveViewer.Text -> "text_${file.id}"
    is ActiveViewer.Epub -> "epub_${file.id}"
    is ActiveViewer.Pdf -> "pdf_${file.id}"
    else -> null
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unitIdx = 0
    while (value >= 1024.0 && unitIdx < units.lastIndex) {
        value /= 1024.0
        unitIdx++
    }
    return if (unitIdx <= 1) {
        String.format(Locale.US, "%.0f %s", value, units[unitIdx])
    } else {
        String.format(Locale.US, "%.2f %s", value, units[unitIdx])
    }
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000L
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatShortDate(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
    return fmt.format(Date(epochMs))
}
