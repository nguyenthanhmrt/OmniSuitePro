package com.omnisuite.pro.data

import com.omnisuite.pro.model.ZipEntryItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ZipEngine {

    suspend fun listEntries(zipFile: File): Result<List<ZipEntryItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val result = mutableListOf<ZipEntryItem>()
            ZipInputStream(FileInputStream(zipFile)).use { zis ->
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

    suspend fun extractAll(zipFile: File, destDir: File): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            destDir.mkdirs()
            val canonicalDest = destDir.canonicalPath
            var count = 0
            ZipInputStream(FileInputStream(zipFile)).use { zis ->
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

    suspend fun extractSingleEntry(zipFile: File, entryName: String, destDir: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                destDir.mkdirs()
                val canonicalDest = destDir.canonicalPath
                ZipInputStream(FileInputStream(zipFile)).use { zis ->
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
}
