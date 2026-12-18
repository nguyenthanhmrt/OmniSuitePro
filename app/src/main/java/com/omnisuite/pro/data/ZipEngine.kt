package com.omnisuite.pro.data

import com.omnisuite.pro.model.ZipEntryItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Hỗ trợ duyệt & giải nén ZIP, TAR, TAR.GZ / TGZ và GZ thuần Kotlin (chống ZipSlip).
 */
object ZipEngine {

    private fun isTarArchive(file: File): Boolean {
        val n = file.name.lowercase()
        return n.endsWith(".tar") || n.endsWith(".tar.gz") || n.endsWith(".tgz")
    }

    private fun isPlainGz(file: File): Boolean {
        val n = file.name.lowercase()
        return n.endsWith(".gz") && !n.endsWith(".tar.gz")
    }

    suspend fun listEntries(archiveFile: File): Result<List<ZipEntryItem>> = withContext(Dispatchers.IO) {
        runCatching {
            when {
                isTarArchive(archiveFile) -> listTarEntries(archiveFile)
                isPlainGz(archiveFile) -> listOf(
                    ZipEntryItem(
                        name = archiveFile.name.removeSuffix(".gz").ifBlank { "decompressed_file" },
                        isDirectory = false,
                        size = archiveFile.length() * 2,
                        compressedSize = archiveFile.length(),
                        lastModified = archiveFile.lastModified()
                    )
                )
                else -> {
                    val result = mutableListOf<ZipEntryItem>()
                    ZipInputStream(FileInputStream(archiveFile)).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            result.add(
                                ZipEntryItem(
                                    name = entry.name,
                                    isDirectory = entry.isDirectory,
                                    size = entry.size.coerceAtLeast(0L),
                                    compressedSize = entry.compressedSize.coerceAtLeast(0L),
                                    lastModified = entry.time
                                )
                            )
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                    result.sortedWith(compareByDescending<ZipEntryItem> { it.isDirectory }.thenBy { it.name.lowercase() })
                }
            }
        }
    }

    suspend fun extractAll(archiveFile: File, destDir: File): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            destDir.mkdirs()
            val canonicalDest = destDir.canonicalPath
            when {
                isTarArchive(archiveFile) -> extractTar(archiveFile, destDir, canonicalDest, onlyName = null).first
                isPlainGz(archiveFile) -> {
                    val outName = archiveFile.name.removeSuffix(".gz").ifBlank { "decompressed_file" }
                    val outFile = File(destDir, outName)
                    GZIPInputStream(FileInputStream(archiveFile)).use { gis ->
                        FileOutputStream(outFile).use { fos -> gis.copyTo(fos) }
                    }
                    1
                }
                else -> {
                    var count = 0
                    ZipInputStream(FileInputStream(archiveFile)).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            val outFile = File(destDir, entry.name)
                            if (!outFile.canonicalPath.startsWith(canonicalDest)) {
                                throw SecurityException("Đường dẫn ZIP không hợp lệ: ${entry.name}")
                            }
                            if (entry.isDirectory) {
                                outFile.mkdirs()
                            } else {
                                outFile.parentFile?.mkdirs()
                                FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                                count++
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                    count
                }
            }
        }
    }

    suspend fun extractSingleEntry(archiveFile: File, entryName: String, destDir: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                destDir.mkdirs()
                val canonicalDest = destDir.canonicalPath
                when {
                    isTarArchive(archiveFile) -> {
                        extractTar(archiveFile, destDir, canonicalDest, onlyName = entryName).second
                            ?: error("Không tìm thấy $entryName trong gói TAR")
                    }
                    isPlainGz(archiveFile) -> {
                        val outFile = File(destDir, entryName.substringAfterLast('/'))
                        GZIPInputStream(FileInputStream(archiveFile)).use { gis ->
                            FileOutputStream(outFile).use { fos -> gis.copyTo(fos) }
                        }
                        outFile
                    }
                    else -> {
                        ZipInputStream(FileInputStream(archiveFile)).use { zis ->
                            var entry = zis.nextEntry
                            while (entry != null) {
                                if (entry.name == entryName && !entry.isDirectory) {
                                    val safeLeaf = entry.name.substringAfterLast('/').ifBlank { "extracted_file" }
                                    val outFile = File(destDir, safeLeaf)
                                    if (!outFile.canonicalPath.startsWith(canonicalDest)) {
                                        throw SecurityException("ZipSlip bị chặn")
                                    }
                                    FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                                    return@runCatching outFile
                                }
                                zis.closeEntry()
                                entry = zis.nextEntry
                            }
                        }
                        error("Không tìm thấy tệp $entryName trong gói nén")
                    }
                }
            }
        }

    suspend fun createZip(files: List<File>, outputZip: File): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            outputZip.parentFile?.mkdirs()
            ZipOutputStream(FileOutputStream(outputZip)).use { zos ->
                files.filter { it.exists() && it.isFile }.forEach { f ->
                    zos.putNextEntry(ZipEntry(f.name))
                    FileInputStream(f).use { fis -> fis.copyTo(zos) }
                    zos.closeEntry()
                }
            }
            outputZip
        }
    }

    private fun openTarStream(file: File): InputStream {
        val raw = BufferedInputStream(FileInputStream(file))
        return if (file.name.lowercase().endsWith(".gz") || file.name.lowercase().endsWith(".tgz")) {
            GZIPInputStream(raw)
        } else raw
    }

    private fun listTarEntries(file: File): List<ZipEntryItem> {
        val list = mutableListOf<ZipEntryItem>()
        openTarStream(file).use { ins ->
            val header = ByteArray(512)
            while (readFully(ins, header)) {
                if (header.all { it == 0.toByte() }) break
                val name = parseTarString(header, 0, 100)
                val size = parseTarOctal(header, 124, 12)
                val mtime = parseTarOctal(header, 136, 12) * 1000L
                val typeFlag = header[156].toInt().toChar()
                val isDir = typeFlag == '5' || name.endsWith("/")
                if (name.isNotBlank()) {
                    list.add(ZipEntryItem(name, isDir, size, size, mtime))
                }
                val padded = ((size + 511L) / 512L) * 512L
                skipBytes(ins, padded)
            }
        }
        return list.sortedWith(compareByDescending<ZipEntryItem> { it.isDirectory }.thenBy { it.name.lowercase() })
    }

    private fun extractTar(file: File, destDir: File, canonicalDest: String, onlyName: String?): Pair<Int, File?> {
        var count = 0
        var matchedFile: File? = null
        openTarStream(file).use { ins ->
            val header = ByteArray(512)
            while (readFully(ins, header)) {
                if (header.all { it == 0.toByte() }) break
                val name = parseTarString(header, 0, 100)
                val size = parseTarOctal(header, 124, 12)
                val typeFlag = header[156].toInt().toChar()
                val isDir = typeFlag == '5' || name.endsWith("/")
                val padded = ((size + 511L) / 512L) * 512L

                val shouldExtract = !isDir && (onlyName == null || name == onlyName)
                if (shouldExtract && name.isNotBlank()) {
                    val outFile = if (onlyName != null) {
                        File(destDir, name.substringAfterLast('/').ifBlank { "tar_entry" })
                    } else {
                        File(destDir, name)
                    }
                    if (!outFile.canonicalPath.startsWith(canonicalDest)) {
                        throw SecurityException("TarSlip bị chặn: $name")
                    }
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { fos -> copyExact(ins, fos, size) }
                    skipBytes(ins, padded - size)
                    count++
                    if (onlyName != null) {
                        matchedFile = outFile
                        break
                    }
                } else {
                    if (isDir && onlyName == null && name.isNotBlank()) {
                        val d = File(destDir, name)
                        if (d.canonicalPath.startsWith(canonicalDest)) d.mkdirs()
                    }
                    skipBytes(ins, padded)
                }
            }
        }
        return count to matchedFile
    }

    private fun readFully(ins: InputStream, buf: ByteArray): Boolean {
        var off = 0
        while (off < buf.size) {
            val r = ins.read(buf, off, buf.size - off)
            if (r <= 0) return false
            off += r
        }
        return true
    }

    private fun copyExact(ins: InputStream, out: FileOutputStream, length: Long) {
        val buf = ByteArray(16 * 1024)
        var rem = length
        while (rem > 0L) {
            val r = ins.read(buf, 0, minOf(buf.size.toLong(), rem).toInt())
            if (r <= 0) break
            out.write(buf, 0, r)
            rem -= r
        }
    }

    private fun skipBytes(ins: InputStream, count: Long) {
        var rem = count
        val discard = ByteArray(4096)
        while (rem > 0L) {
            val r = ins.read(discard, 0, minOf(discard.size.toLong(), rem).toInt())
            if (r <= 0) break
            rem -= r
        }
    }

    private fun parseTarString(buf: ByteArray, offset: Int, len: Int): String {
        var end = offset
        while (end < offset + len && buf[end] != 0.toByte()) end++
        return String(buf, offset, end - offset, Charsets.UTF_8).trim()
    }

    private fun parseTarOctal(buf: ByteArray, offset: Int, len: Int): Long {
        val s = parseTarString(buf, offset, len).trim()
        return s.toLongOrNull(8) ?: 0L
    }
}
