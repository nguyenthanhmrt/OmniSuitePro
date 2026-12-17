package com.omnisuite.pro.data

import android.content.Context
import com.omnisuite.pro.model.FileCategory
import com.omnisuite.pro.model.OmniFileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.UUID

data class DuplicateGroup(
    val hashKey: String,
    val sizeBytes: Long,
    val items: List<OmniFileItem>
) {
    val reclaimableBytes: Long get() = sizeBytes * (items.size - 1).coerceAtLeast(0)
}

data class TrashEntry(
    val id: String,
    val originalName: String,
    val originalPath: String,
    val trashFileName: String,
    val category: FileCategory,
    val sizeBytes: Long,
    val deletedAt: Long
)

/**
 * Quản lý Thùng rác khôi phục 30 ngày & Quét tệp trùng lặp / tệp nặng.
 */
class StorageProManager(private val context: Context) {

    private val prefs = context.getSharedPreferences("omnisuite_trash_prefs", Context.MODE_PRIVATE)
    private val trashDir: File get() = File(context.filesDir, "recycle_bin").apply { mkdirs() }
    private val retentionMs = 30L * 24L * 60L * 60L * 1000L

    fun listTrash(): List<TrashEntry> {
        val now = System.currentTimeMillis()
        val raw = prefs.getString("trash_index_json", "[]") ?: "[]"
        val kept = mutableListOf<TrashEntry>()
        var changed = false

        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val deletedAt = o.optLong("deletedAt", now)
                val fName = o.optString("trashFileName")
                val f = File(trashDir, fName)
                if (!f.exists() || now - deletedAt > retentionMs) {
                    if (f.exists()) f.delete()
                    changed = true
                    continue
                }
                kept.add(
                    TrashEntry(
                        id = o.optString("id"),
                        originalName = o.optString("originalName"),
                        originalPath = o.optString("originalPath"),
                        trashFileName = fName,
                        category = runCatching { FileCategory.valueOf(o.optString("category")) }.getOrDefault(FileCategory.OTHER),
                        sizeBytes = o.optLong("sizeBytes"),
                        deletedAt = deletedAt
                    )
                )
            }
        }
        if (changed) saveTrash(kept)
        return kept.sortedByDescending { it.deletedAt }
    }

    private fun saveTrash(entries: List<TrashEntry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("originalName", e.originalName)
                    put("originalPath", e.originalPath)
                    put("trashFileName", e.trashFileName)
                    put("category", e.category.name)
                    put("sizeBytes", e.sizeBytes)
                    put("deletedAt", e.deletedAt)
                }
            )
        }
        prefs.edit().putString("trash_index_json", arr.toString()).apply()
    }

    suspend fun moveToTrash(item: OmniFileItem): Result<TrashEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(item.path)
            require(src.exists() && src.isFile) { "Không tìm thấy tệp gốc để chuyển vào thùng rác" }
            val id = UUID.randomUUID().toString()
            val trashName = "${id}_${src.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")}"
            val dest = File(trashDir, trashName)
            src.copyTo(dest, overwrite = true)
            src.delete()
            val entry = TrashEntry(
                id = id,
                originalName = item.name,
                originalPath = item.path,
                trashFileName = trashName,
                category = item.category,
                sizeBytes = dest.length(),
                deletedAt = System.currentTimeMillis()
            )
            saveTrash(listOf(entry) + listTrash())
            entry
        }
    }

    suspend fun restoreFromTrash(entry: TrashEntry, fallbackDir: File): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(trashDir, entry.trashFileName)
            require(src.exists()) { "Tệp trong thùng rác không còn tồn tại" }
            val orig = File(entry.originalPath)
            val target = if (orig.parentFile?.exists() == true && orig.parentFile?.canWrite() == true) {
                orig
            } else {
                fallbackDir.mkdirs()
                File(fallbackDir, entry.originalName)
            }
            src.copyTo(target, overwrite = true)
            src.delete()
            saveTrash(listTrash().filterNot { it.id == entry.id })
            target
        }
    }

    fun deletePermanently(entry: TrashEntry) {
        File(trashDir, entry.trashFileName).delete()
        saveTrash(listTrash().filterNot { it.id == entry.id })
    }

    fun emptyTrash() {
        trashDir.listFiles()?.forEach { it.delete() }
        saveTrash(emptyList())
    }

    /**
     * Quét tệp trùng lặp theo kích thước + băm SHA-256 thông minh.
     */
    suspend fun findDuplicates(files: List<OmniFileItem>): List<DuplicateGroup> = withContext(Dispatchers.IO) {
        val bySize = files
            .filter { it.sizeBytes > 1024L && it.path.isNotBlank() && File(it.path).exists() }
            .groupBy { it.sizeBytes }
            .filterValues { it.size >= 2 }

        val groups = mutableListOf<DuplicateGroup>()
        for ((size, candidates) in bySize) {
            val byHash = candidates.groupBy { quickHash(File(it.path)) }
            for ((hash, dupes) in byHash) {
                if (hash.isNotEmpty() && dupes.size >= 2) {
                    groups.add(DuplicateGroup(hash, size, dupes))
                }
            }
        }
        groups.sortedByDescending { it.reclaimableBytes }
    }

    fun findLargeFiles(files: List<OmniFileItem>, minBytes: Long = 10L * 1024L * 1024L): List<OmniFileItem> {
        return files.filter { it.sizeBytes >= minBytes }.sortedByDescending { it.sizeBytes }
    }

    private fun quickHash(file: File): String {
        return runCatching {
            val md = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { fis ->
                val buf = ByteArray(16 * 1024)
                var totalRead = 0
                while (totalRead < 256 * 1024) {
                    val r = fis.read(buf)
                    if (r <= 0) break
                    md.update(buf, 0, r)
                    totalRead += r
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        }.getOrDefault("")
    }
}
