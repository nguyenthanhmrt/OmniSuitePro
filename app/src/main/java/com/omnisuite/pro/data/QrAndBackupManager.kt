package com.omnisuite.pro.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object QrTools {

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank()) return null
        return runCatching {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix[x, y]) Color.parseColor("#0F172A") else Color.WHITE)
                }
            }
            bmp
        }.getOrNull()
    }

    fun decodeFromBitmap(bitmap: Bitmap): String? {
        return runCatching {
            val w = bitmap.width
            val h = bitmap.height
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            val source = RGBLuminanceSource(w, h, pixels)
            val binary = BinaryBitmap(HybridBinarizer(source))
            MultiFormatReader().decode(binary).text
        }.getOrNull()
    }
}

data class DocVersionSnapshot(
    val file: File,
    val savedAtMs: Long,
    val sizeBytes: Long
)

/**
 * Lịch sử phiên bản tự động cho tài liệu Word/Excel + Sao lưu/Khôi phục gói dữ liệu ứng dụng (.omni_backup).
 */
class BackupAndHistoryManager(private val context: Context) {

    private val historyRoot: File get() = File(context.filesDir, "doc_version_history").apply { mkdirs() }

    private fun docBucketDir(docKey: String): File {
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(docKey.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(16)
        return File(historyRoot, hash).apply { mkdirs() }
    }

    suspend fun recordSnapshot(docKey: String, currentFile: File) = withContext(Dispatchers.IO) {
        if (!currentFile.exists() || currentFile.length() <= 0L) return@withContext
        runCatching {
            val dir = docBucketDir(docKey)
            val stamp = System.currentTimeMillis()
            val ext = currentFile.extension.ifBlank { "bak" }
            val snap = File(dir, "v_${stamp}.$ext")
            currentFile.copyTo(snap, overwrite = true)

            // Keep only latest 10 snapshots per file
            val all = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return@runCatching
            all.drop(10).forEach { it.delete() }
        }
    }

    suspend fun listSnapshots(docKey: String): List<DocVersionSnapshot> = withContext(Dispatchers.IO) {
        val dir = docBucketDir(docKey)
        dir.listFiles()
            ?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }
            ?.map { DocVersionSnapshot(it, it.lastModified(), it.length()) }
            ?: emptyList()
    }

    /**
     * Xuất toàn bộ cài đặt, Playlist, Yêu thích, cấu hình AI và Kho Bảo Mật AES-256 ra 1 gói .omni_backup.
     */
    suspend fun exportAppBackup(destDir: File): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            destDir.mkdirs()
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val outFile = File(destDir, "OmniSuite_Backup_$stamp.omni_backup")
            val prefsDir = File(context.applicationInfo.dataDir, "shared_prefs")
            val vaultDir = File(context.filesDir, "encrypted_vault")

            ZipOutputStream(FileOutputStream(outFile)).use { zos ->
                prefsDir.listFiles()?.filter { it.isFile && it.name.startsWith("omnisuite_") }?.forEach { pf ->
                    zos.putNextEntry(ZipEntry("prefs/${pf.name}"))
                    FileInputStream(pf).use { it.copyTo(zos) }
                    zos.closeEntry()
                }
                vaultDir.listFiles()?.filter { it.isFile }?.forEach { vf ->
                    zos.putNextEntry(ZipEntry("vault/${vf.name}"))
                    FileInputStream(vf).use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
            outFile
        }
    }

    suspend fun importAppBackup(backupFile: File): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(backupFile.exists()) { "Không tìm thấy tệp sao lưu" }
            val prefsDir = File(context.applicationInfo.dataDir, "shared_prefs").apply { mkdirs() }
            val vaultDir = File(context.filesDir, "encrypted_vault").apply { mkdirs() }
            var restoredCount = 0

            ZipInputStream(FileInputStream(backupFile)).use { zis ->
                var e = zis.nextEntry
                while (e != null) {
                    if (!e.isDirectory) {
                        val target = when {
                            e.name.startsWith("prefs/") -> File(prefsDir, e.name.removePrefix("prefs/").substringAfterLast('/'))
                            e.name.startsWith("vault/") -> File(vaultDir, e.name.removePrefix("vault/").substringAfterLast('/'))
                            else -> null
                        }
                        if (target != null) {
                            FileOutputStream(target).use { fos -> zis.copyTo(fos) }
                            restoredCount++
                        }
                    }
                    zis.closeEntry()
                    e = zis.nextEntry
                }
            }
            restoredCount
        }
    }
}
