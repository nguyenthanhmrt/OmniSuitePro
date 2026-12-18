package com.omnisuite.pro.data

import android.app.PendingIntent
import android.app.WallpaperManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.omnisuite.pro.model.AppThemeMode
import com.omnisuite.pro.model.AudioPlaylist
import com.omnisuite.pro.model.FileCategory
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.model.StorageStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

class FileRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("omnisuite_prefs", Context.MODE_PRIVATE)

    fun getWorkspaceDir(): File {
        val publicDocs = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
        val candidate = File(publicDocs, "OmniSuitePro")
        if (hasFullStorageAccess() || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            if (candidate.exists() || candidate.mkdirs()) {
                return candidate
            }
        }
        val appDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "OmniSuitePro")
        appDir.mkdirs()
        return appDir
    }

    fun hasFullStorageAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    fun getThemeMode(): AppThemeMode {
        val saved = prefs.getString("theme_mode", AppThemeMode.AMOLED_DARK.name)
        return runCatching { AppThemeMode.valueOf(saved ?: "") }.getOrDefault(AppThemeMode.AMOLED_DARK)
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString("theme_mode", mode.name).apply()
    }

    fun isHighRefreshRateEnabled(): Boolean = prefs.getBoolean("high_refresh_120hz", true)

    fun setHighRefreshRateEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("high_refresh_120hz", enabled).apply()
    }

    fun getFavorites(): Set<String> {
        return prefs.getStringSet("favorite_paths", emptySet())?.toSet() ?: emptySet()
    }

    fun toggleFavorite(path: String): Set<String> {
        val current = getFavorites().toMutableSet()
        if (!current.add(path)) current.remove(path)
        prefs.edit().putStringSet("favorite_paths", current).apply()
        return current
    }

    fun getRecentPaths(): List<String> {
        val raw = prefs.getString("recent_paths_json", "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.getString(it) }
        }.getOrDefault(emptyList())
    }

    fun recordRecent(path: String) {
        val list = getRecentPaths().toMutableList()
        list.remove(path)
        list.add(0, path)
        val trimmed = list.take(30)
        val arr = JSONArray()
        trimmed.forEach { arr.put(it) }
        prefs.edit().putString("recent_paths_json", arr.toString()).apply()
    }

    fun getPlaylists(): List<AudioPlaylist> {
        val raw = prefs.getString("playlists_json", "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val tracksArr = obj.optJSONArray("tracks") ?: JSONArray()
                    val tracks = List(tracksArr.length()) { tracksArr.getString(it) }
                    add(
                        AudioPlaylist(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            name = obj.optString("name", "Danh sách phát"),
                            trackPaths = tracks,
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun savePlaylists(playlists: List<AudioPlaylist>) {
        val arr = JSONArray()
        playlists.forEach { pl ->
            val obj = JSONObject()
            obj.put("id", pl.id)
            obj.put("name", pl.name)
            obj.put("createdAt", pl.createdAt)
            val tracks = JSONArray()
            pl.trackPaths.forEach { tracks.put(it) }
            obj.put("tracks", tracks)
            arr.put(obj)
        }
        prefs.edit().putString("playlists_json", arr.toString()).apply()
    }

    suspend fun scanAllFiles(): List<OmniFileItem> = withContext(Dispatchers.IO) {
        val favs = getFavorites()
        val seenPaths = LinkedHashMap<String, OmniFileItem>()

        // 1. Always scan app's own workspace directory
        scanDirectoryRecursive(getWorkspaceDir(), seenPaths, favs, maxDepth = 4)
        val appExternal = context.getExternalFilesDir(null)
        if (appExternal != null) {
            scanDirectoryRecursive(appExternal, seenPaths, favs, maxDepth = 4)
        }

        // 2. Scan MediaStore Images, Videos, Audio
        queryImages(seenPaths, favs)
        queryVideos(seenPaths, favs)
        queryAudio(seenPaths, favs)

        // 3. Scan Documents / Downloads / Office / PDF / ZIP
        if (hasFullStorageAccess()) {
            val root = Environment.getExternalStorageDirectory()
            val priorityDirs = listOf("Documents", "Download", "Downloads", "OmniSuitePro", "Zalo", "Telegram", "Pictures", "DCIM", "Movies", "Music")
            for (name in priorityDirs) {
                val dir = File(root, name)
                if (dir.exists() && dir.isDirectory) {
                    scanDirectoryRecursive(dir, seenPaths, favs, maxDepth = 5)
                }
            }
            // Top-level files on /sdcard
            root.listFiles()?.filter { it.isFile && !it.name.startsWith(".") }?.forEach { file ->
                addFileIfSupported(file, seenPaths, favs)
            }
        } else {
            queryMediaStoreDocuments(seenPaths, favs)
        }

        seenPaths.values.sortedByDescending { it.lastModified }
    }

    private fun scanDirectoryRecursive(
        dir: File,
        out: LinkedHashMap<String, OmniFileItem>,
        favs: Set<String>,
        maxDepth: Int,
        depth: Int = 0
    ) {
        if (depth > maxDepth || !dir.exists() || !dir.isDirectory) return
        if (dir.name.startsWith(".") || dir.name.equals("Android", ignoreCase = true)) return
        val files = dir.listFiles() ?: return
        for (f in files) {
            if (f.name.startsWith(".")) continue
            if (f.isDirectory) {
                scanDirectoryRecursive(f, out, favs, maxDepth, depth + 1)
            } else if (f.isFile && f.length() > 0L) {
                addFileIfSupported(f, out, favs)
            }
        }
    }

    private fun addFileIfSupported(
        file: File,
        out: LinkedHashMap<String, OmniFileItem>,
        favs: Set<String>
    ) {
        val ext = file.extension.lowercase(Locale.ROOT)
        val cat = FileCategory.fromExtension(ext)
        if (cat == FileCategory.OTHER) return
        val key = file.absolutePath
        if (out.containsKey(key)) return
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: defaultMimeForCategory(cat)
        out[key] = OmniFileItem(
            id = key,
            name = file.name,
            path = key,
            uriString = Uri.fromFile(file).toString(),
            extension = ext,
            mimeType = mime,
            sizeBytes = file.length(),
            lastModified = file.lastModified(),
            category = cat,
            isFavorite = key in favs
        )
    }

    private fun queryImages(out: LinkedHashMap<String, OmniFileItem>, favs: Set<String>) {
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATA,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.MIME_TYPE,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT
        )
        runCatching {
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                "${MediaStore.Images.Media.DATE_MODIFIED} DESC"
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val dataCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATA)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val dateCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
                val mimeCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
                val wCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                val hCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                var count = 0
                while (c.moveToNext() && count < 600) {
                    val id = c.getLong(idCol)
                    val name = c.getString(nameCol) ?: continue
                    val path = c.getString(dataCol) ?: ""
                    val contentUri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                    val key = path.ifBlank { contentUri.toString() }
                    val ext = name.substringAfterLast('.', "jpg").lowercase(Locale.ROOT)
                    out[key] = OmniFileItem(
                        id = key,
                        name = name,
                        path = path,
                        uriString = contentUri.toString(),
                        extension = ext,
                        mimeType = c.getString(mimeCol) ?: "image/jpeg",
                        sizeBytes = c.getLong(sizeCol),
                        lastModified = c.getLong(dateCol) * 1000L,
                        category = FileCategory.IMAGE,
                        width = c.getInt(wCol),
                        height = c.getInt(hCol),
                        isFavorite = key in favs
                    )
                    count++
                }
            }
        }
    }

    private fun queryVideos(out: LinkedHashMap<String, OmniFileItem>, favs: Set<String>) {
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT
        )
        runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val dataCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dateCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
                val mimeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val durCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val wCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val hCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                var count = 0
                while (c.moveToNext() && count < 300) {
                    val id = c.getLong(idCol)
                    val name = c.getString(nameCol) ?: continue
                    val path = c.getString(dataCol) ?: ""
                    val contentUri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    val key = path.ifBlank { contentUri.toString() }
                    val ext = name.substringAfterLast('.', "mp4").lowercase(Locale.ROOT)
                    out[key] = OmniFileItem(
                        id = key,
                        name = name,
                        path = path,
                        uriString = contentUri.toString(),
                        extension = ext,
                        mimeType = c.getString(mimeCol) ?: "video/mp4",
                        sizeBytes = c.getLong(sizeCol),
                        lastModified = c.getLong(dateCol) * 1000L,
                        category = FileCategory.VIDEO,
                        durationMs = c.getLong(durCol),
                        width = c.getInt(wCol),
                        height = c.getInt(hCol),
                        isFavorite = key in favs
                    )
                    count++
                }
            }
        }
    }

    private fun queryAudio(out: LinkedHashMap<String, OmniFileItem>, favs: Set<String>) {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DURATION
        )
        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                "${MediaStore.Audio.Media.DATE_MODIFIED} DESC"
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val dataCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val dateCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
                val mimeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                var count = 0
                while (c.moveToNext() && count < 500) {
                    val id = c.getLong(idCol)
                    val displayName = c.getString(nameCol) ?: c.getString(titleCol) ?: continue
                    val path = c.getString(dataCol) ?: ""
                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    val key = path.ifBlank { contentUri.toString() }
                    val ext = displayName.substringAfterLast('.', "mp3").lowercase(Locale.ROOT)
                    val artist = c.getString(artistCol).orEmpty().let { if (it == "<unknown>") "Nghệ sĩ chưa rõ" else it }
                    val album = c.getString(albumCol).orEmpty()
                    out[key] = OmniFileItem(
                        id = key,
                        name = displayName,
                        path = path,
                        uriString = contentUri.toString(),
                        extension = ext,
                        mimeType = c.getString(mimeCol) ?: "audio/mpeg",
                        sizeBytes = c.getLong(sizeCol),
                        lastModified = c.getLong(dateCol) * 1000L,
                        category = FileCategory.AUDIO,
                        durationMs = c.getLong(durCol),
                        artist = artist,
                        album = album,
                        isFavorite = key in favs
                    )
                    count++
                }
            }
        }
    }

    private fun queryMediaStoreDocuments(out: LinkedHashMap<String, OmniFileItem>, favs: Set<String>) {
        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MIME_TYPE
        )
        runCatching {
            context.contentResolver.query(
                uri,
                projection,
                "${MediaStore.Files.FileColumns.SIZE} > 0",
                null,
                "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val dataCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATA)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val dateCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val mimeCol = c.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
                var count = 0
                while (c.moveToNext() && count < 400) {
                    val name = c.getString(nameCol) ?: continue
                    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    val cat = FileCategory.fromExtension(ext)
                    if (cat == FileCategory.OTHER || cat == FileCategory.IMAGE || cat == FileCategory.VIDEO || cat == FileCategory.AUDIO) continue
                    val id = c.getLong(idCol)
                    val path = c.getString(dataCol) ?: ""
                    val contentUri = ContentUris.withAppendedId(uri, id)
                    val key = path.ifBlank { contentUri.toString() }
                    if (out.containsKey(key)) continue
                    out[key] = OmniFileItem(
                        id = key,
                        name = name,
                        path = path,
                        uriString = contentUri.toString(),
                        extension = ext,
                        mimeType = c.getString(mimeCol) ?: defaultMimeForCategory(cat),
                        sizeBytes = c.getLong(sizeCol),
                        lastModified = c.getLong(dateCol) * 1000L,
                        category = cat,
                        isFavorite = key in favs
                    )
                    count++
                }
            }
        }
    }

    /**
     * Resolves an incoming content:// or file:// URI into a local readable OmniFileItem.
     * Copies content:// streams to an editable cache file while keeping uriString for write-back.
     */
    suspend fun resolveIncomingUri(uri: Uri, explicitMime: String? = null): OmniFileItem? = withContext(Dispatchers.IO) {
        runCatching {
            if (uri.scheme == "file") {
                val f = File(uri.path ?: return@runCatching null)
                if (!f.exists()) return@runCatching null
                val ext = f.extension.lowercase(Locale.ROOT)
                val cat = FileCategory.fromExtension(ext).let {
                    if (it == FileCategory.OTHER) FileCategory.fromMimeType(explicitMime) else it
                }
                return@runCatching OmniFileItem(
                    id = f.absolutePath,
                    name = f.name,
                    path = f.absolutePath,
                    uriString = uri.toString(),
                    extension = ext,
                    mimeType = explicitMime ?: defaultMimeForCategory(cat),
                    sizeBytes = f.length(),
                    lastModified = f.lastModified(),
                    category = cat
                )
            }

            var displayName = "document"
            var size = 0L
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
                }
            }

            val resolvedMime = explicitMime ?: context.contentResolver.getType(uri) ?: "*/*"
            var ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (ext.isBlank() || ext == displayName.lowercase(Locale.ROOT)) {
                ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(resolvedMime) ?: "bin"
                displayName = "$displayName.$ext"
            }
            val cat = FileCategory.fromExtension(ext).let {
                if (it == FileCategory.OTHER) FileCategory.fromMimeType(resolvedMime) else it
            }

            // Copy to local working cache so random-access engines (PDF/OOXML/ZIP) work seamlessly
            val importDir = File(context.cacheDir, "opened_external").apply { mkdirs() }
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._\\-\\p{L} ]"), "_")
            val localCopy = File(importDir, "${System.currentTimeMillis()}_$safeName")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(localCopy).use { output -> input.copyTo(output) }
            }

            OmniFileItem(
                id = localCopy.absolutePath,
                name = displayName,
                path = localCopy.absolutePath,
                uriString = uri.toString(),
                extension = ext,
                mimeType = resolvedMime,
                sizeBytes = if (localCopy.exists()) localCopy.length() else size,
                lastModified = System.currentTimeMillis(),
                category = cat
            )
        }.getOrNull()
    }

    /**
     * Ensures we have a real readable local File for any OmniFileItem (handles content:// items seamlessly).
     */
    suspend fun ensureLocalFile(item: OmniFileItem): File? = withContext(Dispatchers.IO) {
        if (item.path.isNotBlank()) {
            val f = File(item.path)
            if (f.exists() && f.canRead()) return@withContext f
        }
        val uriStr = item.uriString ?: return@withContext null
        val uri = Uri.parse(uriStr)
        val cacheDir = File(context.cacheDir, "working_copies").apply { mkdirs() }
        val target = File(cacheDir, item.name.replace(Regex("[^a-zA-Z0-9._\\-\\p{L} ]"), "_"))
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            }
            if (target.exists()) target else null
        }.getOrNull()
    }

    /**
     * Đồng bộ tệp đã lưu ngược lại content:// URI gốc (nếu được cấp quyền ghi),
     * hoặc sao lưu an toàn vào Documents/OmniSuitePro nếu đang sửa trên bản tạm cache.
     */
    suspend fun syncSavedFileBack(item: OmniFileItem, localSavedFile: File): String = withContext(Dispatchers.IO) {
        val uriStr = item.uriString
        if (!uriStr.isNullOrBlank() && uriStr.startsWith("content://")) {
            val wroteBack = runCatching {
                val uri = Uri.parse(uriStr)
                context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                    localSavedFile.inputStream().use { inp -> inp.copyTo(out) }
                } != null
            }.getOrDefault(false)
            if (wroteBack) return@withContext "Đã lưu trực tiếp vào ${item.name}"
        }

        // If the working file is inside cacheDir, copy to permanent Documents/OmniSuitePro
        val cacheRoot = context.cacheDir.canonicalPath
        if (localSavedFile.canonicalPath.startsWith(cacheRoot)) {
            val permTarget = File(getWorkspaceDir(), item.name)
            runCatching {
                localSavedFile.copyTo(permTarget, overwrite = true)
                return@withContext "Đã lưu bản chỉnh sửa tại Documents/OmniSuitePro/${permTarget.name}"
            }
        }
        "Đã lưu ${localSavedFile.name}"
    }

    fun getStorageStats(allFiles: List<OmniFileItem>): StorageStats {
        return runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.totalBytes
            val free = stat.availableBytes
            val officeCount = allFiles.count {
                it.category in setOf(FileCategory.WORD, FileCategory.EXCEL, FileCategory.PPT, FileCategory.PDF, FileCategory.TEXT)
            }
            val mediaCount = allFiles.count {
                it.category in setOf(FileCategory.IMAGE, FileCategory.VIDEO, FileCategory.AUDIO)
            }
            StorageStats(
                totalBytes = total,
                freeBytes = free,
                usedBytes = (total - free).coerceAtLeast(0L),
                officePdfCount = officeCount,
                mediaCount = mediaCount
            )
        }.getOrDefault(StorageStats())
    }

    fun renameFile(item: OmniFileItem, newName: String): Boolean {
        val f = File(item.path)
        if (!f.exists()) return false
        val clean = newName.trim().ifBlank { return false }
        val finalName = if (clean.contains('.')) clean else "$clean.${item.extension}"
        val target = File(f.parentFile, finalName)
        return f.renameTo(target)
    }

    fun notifyMediaScanner(file: File) {
        runCatching {
            MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), null, null)
        }
    }

    fun deleteFile(item: OmniFileItem): Boolean {
        var deleted = false
        val f = File(item.path)
        if (f.exists() && f.delete()) {
            deleted = true
            notifyMediaScanner(f)
        }
        val uriStr = item.uriString
        if (!uriStr.isNullOrBlank() && uriStr.startsWith("content://")) {
            val rows = runCatching {
                context.contentResolver.delete(Uri.parse(uriStr), null, null)
            }.getOrDefault(0)
            if (rows > 0) deleted = true
        }
        return deleted
    }

    /**
     * Tạo PendingIntent xóa chuẩn Android 11+ (MediaStore.createDeleteRequest) khi ứng dụng chưa có quyền ghi trực tiếp.
     */
    fun buildMediaStoreDeleteRequest(items: List<OmniFileItem>): PendingIntent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val uris = items.mapNotNull { it.uriString }
            .filter { it.startsWith("content://") }
            .map { Uri.parse(it) }
        if (uris.isEmpty()) return null
        return runCatching {
            MediaStore.createDeleteRequest(context.contentResolver, uris)
        }.getOrNull()
    }

    fun shareMultipleFiles(items: List<OmniFileItem>) {
        if (items.isEmpty()) return
        if (items.size == 1) {
            shareFile(items.first())
            return
        }
        runCatching {
            val uris = ArrayList<Uri>()
            items.forEach { item ->
                val f = File(item.path)
                val u = if (f.exists()) {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                } else if (!item.uriString.isNullOrBlank()) {
                    Uri.parse(item.uriString)
                } else null
                if (u != null) uris.add(u)
            }
            if (uris.isEmpty()) return
            val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = if (items.all { it.category == FileCategory.IMAGE }) "image/*" else "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Chia sẻ ${uris.size} tệp").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    suspend fun setWallpaperFromItem(item: OmniFileItem): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val local = ensureLocalFile(item) ?: error("Không thể đọc ảnh")
            val bmp = BitmapFactory.decodeFile(local.absolutePath) ?: error("Không giải mã được ảnh")
            try {
                WallpaperManager.getInstance(context).setBitmap(bmp)
            } finally {
                bmp.recycle()
            }
        }
    }

    fun shareFile(item: OmniFileItem) {
        runCatching {
            val file = File(item.path)
            val shareUri = if (file.exists()) {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            } else if (!item.uriString.isNullOrBlank()) {
                Uri.parse(item.uriString)
            } else {
                return
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = item.mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Chia sẻ ${item.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun defaultMimeForCategory(cat: FileCategory): String = when (cat) {
        FileCategory.WORD -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        FileCategory.EXCEL -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        FileCategory.PPT -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        FileCategory.PDF -> "application/pdf"
        FileCategory.TEXT -> "text/plain"
        FileCategory.IMAGE -> "image/*"
        FileCategory.VIDEO -> "video/*"
        FileCategory.AUDIO -> "audio/*"
        FileCategory.ZIP -> "application/zip"
        else -> "application/octet-stream"
    }
}
