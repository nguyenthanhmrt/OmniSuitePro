package com.omnisuite.pro.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.omnisuite.pro.OmniSuiteApp
import com.omnisuite.pro.ai.AiAssistantEngine
import com.omnisuite.pro.ai.AiConfig
import com.omnisuite.pro.data.AppUpdater
import com.omnisuite.pro.data.BackupAndHistoryManager
import com.omnisuite.pro.data.DuplicateGroup
import com.omnisuite.pro.data.FileRepository
import com.omnisuite.pro.data.StorageProManager
import com.omnisuite.pro.data.TrashEntry
import com.omnisuite.pro.data.UpdateUiState
import com.omnisuite.pro.data.VaultManager
import com.omnisuite.pro.data.WifiLanServer
import com.omnisuite.pro.data.ZipEngine
import com.omnisuite.pro.media.ImageBatchFormat
import com.omnisuite.pro.media.ImageExportFormat
import com.omnisuite.pro.media.MediaConverterEngine
import com.omnisuite.pro.media.MediaProTools
import com.omnisuite.pro.media.OmniAudioController
import com.omnisuite.pro.model.ActiveViewer
import com.omnisuite.pro.model.AppThemeMode
import com.omnisuite.pro.model.AudioPlaylist
import com.omnisuite.pro.model.FileCategory
import com.omnisuite.pro.model.MainTab
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.model.SortMode
import com.omnisuite.pro.model.StorageStats
import com.omnisuite.pro.model.VaultEntry
import com.omnisuite.pro.model.tabKeyOrNull
import com.omnisuite.pro.office.DocxEngine
import com.omnisuite.pro.office.PptxEngine
import com.omnisuite.pro.office.WordTemplateType
import com.omnisuite.pro.office.XlsxEngine
import com.omnisuite.pro.pdf.PdfCompressLevel
import com.omnisuite.pro.pdf.PdfEngine
import com.omnisuite.pro.pdf.PdfProTools
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class OmniUiState(
    val selectedTab: MainTab = MainTab.HOME,
    val allFiles: List<OmniFileItem> = emptyList(),
    val recentFiles: List<OmniFileItem> = emptyList(),
    val favoriteFiles: List<OmniFileItem> = emptyList(),
    val storageStats: StorageStats = StorageStats(),
    val isScanning: Boolean = false,
    val searchQuery: String = "",
    val selectedCategory: FileCategory = FileCategory.ALL,
    val sortMode: SortMode = SortMode.DATE_DESC,
    val themeMode: AppThemeMode = AppThemeMode.AMOLED_DARK,
    val highRefreshRate: Boolean = true,
    val playlists: List<AudioPlaylist> = emptyList(),
    val vaultUnlocked: Boolean = false,
    val vaultEntries: List<VaultEntry> = emptyList(),
    val hasVaultPin: Boolean = false,
    val activeViewer: ActiveViewer = ActiveViewer.None,
    val openDocTabs: List<ActiveViewer> = emptyList(),
    val statusMessage: String? = null,
    val hasFullStoragePermission: Boolean = false,
    val trashEntries: List<TrashEntry> = emptyList(),
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val largeFiles: List<OmniFileItem> = emptyList(),
    val isScanningDuplicates: Boolean = false,
    val aiConfig: AiConfig = AiConfig(),
    val updateState: UpdateUiState = UpdateUiState()
)

class OmniViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as OmniSuiteApp
    val repo: FileRepository = app.fileRepository
    val vault: VaultManager = app.vaultManager
    val aiEngine: AiAssistantEngine = app.aiEngine
    val storagePro: StorageProManager = app.storagePro
    val backupManager: BackupAndHistoryManager = app.backupManager

    private val _uiState = MutableStateFlow(
        OmniUiState(
            themeMode = repo.getThemeMode(),
            highRefreshRate = repo.isHighRefreshRateEnabled(),
            playlists = repo.getPlaylists(),
            vaultEntries = vault.listEntries(),
            hasVaultPin = vault.hasPinConfigured(),
            hasFullStoragePermission = repo.hasFullStorageAccess(),
            trashEntries = storagePro.listTrash(),
            aiConfig = aiEngine.loadConfig(),
            updateState = UpdateUiState(autoCheckEnabled = AppUpdater.isAutoCheckEnabled(application))
        )
    )
    val uiState: StateFlow<OmniUiState> = _uiState.asStateFlow()

    init {
        refreshFiles()
        if (AppUpdater.isAutoCheckEnabled(application)) {
            checkForUpdates(manual = false)
        }
    }

    fun refreshFiles() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, hasFullStoragePermission = repo.hasFullStorageAccess()) }
            val files = repo.scanAllFiles()
            val byPath = files.associateBy { it.path.ifBlank { it.id } }
            val recents = repo.getRecentPaths().mapNotNull { byPath[it] }
            val favorites = files.filter { it.isFavorite }
            val stats = repo.getStorageStats(files)
            _uiState.update {
                it.copy(
                    allFiles = files,
                    recentFiles = recents,
                    favoriteFiles = favorites,
                    storageStats = stats,
                    isScanning = false,
                    vaultEntries = vault.listEntries(),
                    hasVaultPin = vault.hasPinConfigured(),
                    trashEntries = storagePro.listTrash(),
                    largeFiles = storagePro.findLargeFiles(files)
                )
            }
            WifiLanServer.updateFiles(files)
        }
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun updateSearch(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectCategory(cat: FileCategory) {
        _uiState.update { it.copy(selectedCategory = cat) }
    }

    fun selectCategoryAndOpenFiles(cat: FileCategory) {
        _uiState.update { it.copy(selectedCategory = cat, selectedTab = MainTab.FILES) }
    }

    fun setSortMode(mode: SortMode) {
        _uiState.update { it.copy(sortMode = mode) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        repo.setThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setHighRefreshRate(enabled: Boolean) {
        repo.setHighRefreshRateEnabled(enabled)
        _uiState.update { it.copy(highRefreshRate = enabled) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(statusMessage = msg) }
    }

    fun toggleFavorite(item: OmniFileItem) {
        val key = item.path.ifBlank { item.id }
        val updatedFavs = repo.toggleFavorite(key)
        _uiState.update { st ->
            val updatedAll = st.allFiles.map { f ->
                val fKey = f.path.ifBlank { f.id }
                f.copy(isFavorite = fKey in updatedFavs)
            }
            st.copy(
                allFiles = updatedAll,
                favoriteFiles = updatedAll.filter { it.isFavorite },
                recentFiles = st.recentFiles.map { f ->
                    val fKey = f.path.ifBlank { f.id }
                    f.copy(isFavorite = fKey in updatedFavs)
                }
            )
        }
    }

    fun openFile(item: OmniFileItem) {
        viewModelScope.launch {
            if (!item.isVaultTemp && item.path.isNotBlank()) {
                repo.recordRecent(item.path)
            }
            val viewer: ActiveViewer = when (item.category) {
                FileCategory.WORD -> ActiveViewer.Docx(item)
                FileCategory.EXCEL -> ActiveViewer.Xlsx(item)
                FileCategory.PPT -> ActiveViewer.Pptx(item)
                FileCategory.PDF -> ActiveViewer.Pdf(item)
                FileCategory.TEXT -> ActiveViewer.Text(item)
                FileCategory.EBOOK -> ActiveViewer.Epub(item)
                FileCategory.IMAGE -> {
                    val images = _uiState.value.allFiles.filter { it.category == FileCategory.IMAGE }
                    val gallery = if (images.any { it.id == item.id }) images else listOf(item) + images
                    ActiveViewer.Image(item, gallery)
                }
                FileCategory.VIDEO -> ActiveViewer.Video(item)
                FileCategory.AUDIO -> {
                    val tracks = _uiState.value.allFiles.filter { it.category == FileCategory.AUDIO }
                    val queue = if (tracks.any { it.id == item.id }) tracks else listOf(item) + tracks
                    val startIdx = queue.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                    OmniAudioController.playQueue(getApplication(), queue, startIdx)
                    ActiveViewer.Music(item, queue)
                }
                FileCategory.ZIP -> ActiveViewer.Zip(item)
                else -> ActiveViewer.Text(item)
            }
            _uiState.update { st ->
                val key = viewer.tabKeyOrNull()
                val nextTabs = if (key != null) {
                    val exists = st.openDocTabs.any { it.tabKeyOrNull() == key }
                    if (exists) st.openDocTabs.map { if (it.tabKeyOrNull() == key) viewer else it }
                    else (st.openDocTabs + viewer).takeLast(8)
                } else {
                    st.openDocTabs
                }
                st.copy(activeViewer = viewer, openDocTabs = nextTabs)
            }
        }
    }

    fun switchToDocTab(viewer: ActiveViewer) {
        _uiState.update { it.copy(activeViewer = viewer) }
    }

    fun closeDocTab(viewer: ActiveViewer) {
        val targetKey = viewer.tabKeyOrNull() ?: return
        _uiState.update { st ->
            val remaining = st.openDocTabs.filterNot { it.tabKeyOrNull() == targetKey }
            val nextActive = if (st.activeViewer.tabKeyOrNull() == targetKey) {
                remaining.lastOrNull() ?: ActiveViewer.None
            } else {
                st.activeViewer
            }
            st.copy(openDocTabs = remaining, activeViewer = nextActive)
        }
    }

    fun openQrStudio(initialText: String = "") {
        _uiState.update { it.copy(activeViewer = ActiveViewer.QrStudio(initialText)) }
    }

    fun openPhotoCollage(initialPhotos: List<OmniFileItem> = emptyList()) {
        _uiState.update { it.copy(activeViewer = ActiveViewer.PhotoCollage(initialPhotos)) }
    }

    fun openCreatedImageFile(file: File) {
        refreshFiles()
        openFile(
            OmniFileItem(
                id = file.absolutePath,
                name = file.name,
                path = file.absolutePath,
                uriString = Uri.fromFile(file).toString(),
                extension = file.extension.lowercase(),
                mimeType = "image/jpeg",
                sizeBytes = file.length(),
                lastModified = file.lastModified(),
                category = FileCategory.IMAGE
            )
        )
    }

    fun deleteItemsToTrash(items: List<OmniFileItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            var count = 0
            items.forEach { item ->
                if (storagePro.moveToTrash(item).isSuccess || repo.deleteFile(item)) count++
            }
            withContext(Dispatchers.Main) {
                showMessage("Đã chuyển $count/${items.size} ảnh vào Thùng rác (lưu 30 ngày)")
                refreshFiles()
            }
        }
    }

    fun lockMultipleIntoVault(items: List<OmniFileItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            var count = 0
            items.forEach { item ->
                val local = repo.ensureLocalFile(item)
                if (local != null && vault.lockFile(item, local, deleteOriginal = false).isSuccess) {
                    count++
                }
            }
            withContext(Dispatchers.Main) {
                showMessage("Đã mã hóa AES-256 $count ảnh vào Kho Bảo Mật")
                refreshFiles()
            }
        }
    }

    fun exportSingleImageToPdf(item: OmniFileItem) {
        convertImagesToPdf(listOf(item), "${item.name.substringBeforeLast('.')}_pdf")
    }

    fun exportAppBackup() {
        viewModelScope.launch {
            val dest = File(repo.getWorkspaceDir(), "Backups")
            backupManager.exportAppBackup(dest)
                .onSuccess { f ->
                    showMessage("Đã xuất gói sao lưu: ${f.name} (Documents/OmniSuitePro/Backups)")
                    refreshFiles()
                }
                .onFailure { err -> showMessage("Lỗi sao lưu: ${err.message}") }
        }
    }

    fun importAppBackup(uri: Uri) {
        viewModelScope.launch {
            val temp = withContext(Dispatchers.IO) {
                runCatching {
                    val out = File(app.cacheDir, "restore_${System.currentTimeMillis()}.omni_backup")
                    app.contentResolver.openInputStream(uri)?.use { inp ->
                        out.outputStream().use { inp.copyTo(it) }
                    }
                    out
                }.getOrNull()
            }
            if (temp == null || !temp.exists()) {
                showMessage("Không thể đọc tệp .omni_backup đã chọn")
                return@launch
            }
            backupManager.importAppBackup(temp)
                .onSuccess { count ->
                    temp.delete()
                    showMessage("Đã khôi phục $count mục cài đặt & Kho ẩn! Đang làm mới...")
                    _uiState.update {
                        it.copy(
                            playlists = repo.getPlaylists(),
                            vaultEntries = vault.listEntries(),
                            hasVaultPin = vault.hasPinConfigured(),
                            aiConfig = aiEngine.loadConfig()
                        )
                    }
                    refreshFiles()
                }
                .onFailure { err ->
                    temp.delete()
                    showMessage("Lỗi khôi phục: ${err.message}")
                }
        }
    }

    fun batchConvertImages(items: List<OmniFileItem>, format: ImageBatchFormat, quality: Int, maxDimPx: Int) {
        viewModelScope.launch {
            val files = items.mapNotNull { repo.ensureLocalFile(it) }
            if (files.isEmpty()) {
                showMessage("Không có ảnh hợp lệ để nén")
                return@launch
            }
            showMessage("Đang nén ${files.size} ảnh sang ${format.ext.uppercase()}...")
            val outDir = File(repo.getWorkspaceDir(), "AnhDaNen")
            MediaConverterEngine.batchConvertImages(
                sourceFiles = files,
                outputDir = outDir,
                format = format,
                quality = quality,
                maxDimPx = maxDimPx
            ).onSuccess { done ->
                showMessage("Đã nén xong ${done.size} ảnh lưu tại Documents/OmniSuitePro/AnhDaNen")
                refreshFiles()
            }.onFailure { err ->
                showMessage("Lỗi nén ảnh hàng loạt: ${err.message}")
            }
        }
    }

    fun openMusicQueue(queue: List<OmniFileItem>, startIndex: Int) {
        if (queue.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, queue.lastIndex)
        OmniAudioController.playQueue(getApplication(), queue, safeIdx)
        _uiState.update { it.copy(activeViewer = ActiveViewer.Music(queue[safeIdx], queue)) }
    }

    fun openCurrentMusicPlayer() {
        val st = OmniAudioController.state.value
        val track = st.currentTrack ?: return
        _uiState.update { it.copy(activeViewer = ActiveViewer.Music(track, st.queue)) }
    }

    fun closeViewer() {
        _uiState.update { it.copy(activeViewer = ActiveViewer.None) }
        refreshFiles()
    }

    fun openExternalUri(uri: Uri, mimeType: String? = null) {
        viewModelScope.launch {
            val item = repo.resolveIncomingUri(uri, mimeType)
            if (item != null) {
                openFile(item)
            } else {
                showMessage("Không thể đọc tệp từ đường dẫn đã chọn")
            }
        }
    }

    fun createNewDocument(category: FileCategory, rawTitle: String) {
        viewModelScope.launch {
            val title = rawTitle.trim().ifBlank { "TaiLieu_${System.currentTimeMillis() % 10000}" }
            val safeName = title.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            val dir = repo.getWorkspaceDir()

            val created: File? = withContext(Dispatchers.IO) {
                when (category) {
                    FileCategory.WORD -> {
                        val f = File(dir, "$safeName.docx")
                        DocxEngine.save(f, DocxEngine.createDefaultTemplate(title)).getOrNull()
                    }
                    FileCategory.EXCEL -> {
                        val f = File(dir, "$safeName.xlsx")
                        XlsxEngine.save(f, XlsxEngine.createDefaultTemplate(title)).getOrNull()
                    }
                    FileCategory.PPT -> {
                        val f = File(dir, "$safeName.pptx")
                        PptxEngine.save(f, PptxEngine.createDefaultTemplate(title)).getOrNull()
                    }
                    else -> {
                        val f = File(dir, "$safeName.md")
                        f.writeText("# $title\n\nGhi chú được tạo bởi OmniSuite Pro.\n", Charsets.UTF_8)
                        f
                    }
                }
            }

            if (created != null && created.exists()) {
                val item = OmniFileItem(
                    id = created.absolutePath,
                    name = created.name,
                    path = created.absolutePath,
                    uriString = Uri.fromFile(created).toString(),
                    extension = created.extension.lowercase(),
                    mimeType = repo.defaultMimeForCategory(category),
                    sizeBytes = created.length(),
                    lastModified = created.lastModified(),
                    category = category
                )
                refreshFiles()
                openFile(item)
            } else {
                showMessage("Không thể tạo tệp mới")
            }
        }
    }

    fun renameItem(item: OmniFileItem, newName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = repo.renameFile(item, newName)
            withContext(Dispatchers.Main) {
                showMessage(if (ok) "Đã đổi tên tệp" else "Không thể đổi tên tệp này")
                if (ok) refreshFiles()
            }
        }
    }

    fun deleteItem(item: OmniFileItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val trashed = storagePro.moveToTrash(item)
            if (trashed.isSuccess) {
                withContext(Dispatchers.Main) {
                    showMessage("Đã chuyển \"${item.name}\" vào Thùng rác (lưu 30 ngày)")
                    refreshFiles()
                }
            } else {
                val ok = repo.deleteFile(item)
                withContext(Dispatchers.Main) {
                    showMessage(if (ok) "Đã xóa ${item.name}" else "Không thể xóa tệp (thiếu quyền ghi)")
                    if (ok) refreshFiles()
                }
            }
        }
    }

    fun openDocumentScanner() {
        _uiState.update { it.copy(activeViewer = ActiveViewer.Scanner) }
    }

    fun openMediaConverter(initialTab: Int = 0, preselected: OmniFileItem? = null) {
        _uiState.update { it.copy(activeViewer = ActiveViewer.MediaConverter(initialTab, preselected)) }
    }

    fun openCreatedMediaFile(file: File, category: FileCategory) {
        refreshFiles()
        openFile(
            OmniFileItem(
                id = file.absolutePath,
                name = file.name,
                path = file.absolutePath,
                uriString = Uri.fromFile(file).toString(),
                extension = file.extension.lowercase(),
                mimeType = repo.defaultMimeForCategory(category),
                sizeBytes = file.length(),
                lastModified = file.lastModified(),
                category = category
            )
        )
    }

    fun openGeneratedPdf(file: File) {
        refreshFiles()
        openFile(
            OmniFileItem(
                id = file.absolutePath,
                name = file.name,
                path = file.absolutePath,
                uriString = Uri.fromFile(file).toString(),
                extension = "pdf",
                mimeType = "application/pdf",
                sizeBytes = file.length(),
                lastModified = file.lastModified(),
                category = FileCategory.PDF
            )
        )
    }

    fun createWordFromTemplate(template: WordTemplateType, rawTitle: String) {
        viewModelScope.launch {
            val title = rawTitle.trim().ifBlank { template.labelVi }
            val safeName = title.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            val outFile = File(repo.getWorkspaceDir(), "$safeName.docx")
            val created = withContext(Dispatchers.IO) {
                DocxEngine.save(outFile, DocxEngine.createFromTemplate(template, title)).getOrNull()
            }
            if (created != null) {
                refreshFiles()
                openFile(
                    OmniFileItem(
                        id = created.absolutePath,
                        name = created.name,
                        path = created.absolutePath,
                        uriString = Uri.fromFile(created).toString(),
                        extension = "docx",
                        mimeType = repo.defaultMimeForCategory(FileCategory.WORD),
                        sizeBytes = created.length(),
                        lastModified = created.lastModified(),
                        category = FileCategory.WORD
                    )
                )
            } else {
                showMessage("Không thể tạo mẫu Word")
            }
        }
    }

    fun saveAiConfig(config: AiConfig) {
        aiEngine.saveConfig(config)
        _uiState.update { it.copy(aiConfig = config) }
        showMessage("Đã lưu cấu hình Trợ lý AI (${config.provider.labelVi})")
    }

    fun watermarkPdf(item: OmniFileItem, wmText: String, alphaPct: Int) {
        viewModelScope.launch {
            val src = repo.ensureLocalFile(item) ?: return@launch
            val out = File(repo.getWorkspaceDir(), "${item.name.substringBeforeLast('.')}_watermark.pdf")
            PdfProTools.addWatermark(src, wmText, alphaPct, "#EF4444", out)
                .onSuccess {
                    showMessage("Đã chèn Watermark: ${it.name}")
                    openGeneratedPdf(it)
                }
                .onFailure { showMessage("Lỗi chèn Watermark: ${it.message}") }
        }
    }

    fun compressPdf(item: OmniFileItem, level: PdfCompressLevel) {
        viewModelScope.launch {
            val src = repo.ensureLocalFile(item) ?: return@launch
            val out = File(repo.getWorkspaceDir(), "${item.name.substringBeforeLast('.')}_compressed.pdf")
            PdfProTools.compressPdf(src, level, out)
                .onSuccess { (file, summary) ->
                    showMessage("Đã nén PDF ($summary): ${file.name}")
                    openGeneratedPdf(file)
                }
                .onFailure { showMessage("Lỗi nén PDF: ${it.message}") }
        }
    }

    fun convertImageFormat(item: OmniFileItem, format: ImageExportFormat, quality: Int) {
        viewModelScope.launch {
            val src = repo.ensureLocalFile(item) ?: return@launch
            val out = File(repo.getWorkspaceDir(), "${item.name.substringBeforeLast('.')}_conv.${format.ext}")
            MediaProTools.convertImage(src, format, quality, out)
                .onSuccess {
                    showMessage("Đã chuyển đổi sang ${format.ext.uppercase()}: ${it.name}")
                    refreshFiles()
                }
                .onFailure { showMessage("Lỗi chuyển đổi ảnh: ${it.message}") }
        }
    }

    fun createZipArchive(items: List<OmniFileItem>, zipName: String) {
        viewModelScope.launch {
            val files = items.mapNotNull { repo.ensureLocalFile(it) }
            val safe = zipName.trim().ifBlank { "OmniArchive_${System.currentTimeMillis() % 10000}" }
            val out = File(repo.getWorkspaceDir(), "$safe.zip")
            ZipEngine.createZip(files, out)
                .onSuccess {
                    showMessage("Đã nén ${files.size} tệp thành ${it.name}")
                    refreshFiles()
                }
                .onFailure { showMessage("Lỗi nén ZIP: ${it.message}") }
        }
    }

    fun scanDuplicates() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningDuplicates = true) }
            val dupes = storagePro.findDuplicates(_uiState.value.allFiles)
            val large = storagePro.findLargeFiles(_uiState.value.allFiles)
            _uiState.update { it.copy(duplicateGroups = dupes, largeFiles = large, isScanningDuplicates = false) }
            showMessage("Tìm thấy ${dupes.size} nhóm trùng lặp & ${large.size} tệp lớn")
        }
    }

    fun restoreTrash(entry: TrashEntry) {
        viewModelScope.launch {
            storagePro.restoreFromTrash(entry, File(repo.getWorkspaceDir(), "KhoiPhuc"))
                .onSuccess {
                    showMessage("Đã khôi phục: ${it.name}")
                    refreshFiles()
                }
                .onFailure { showMessage("Lỗi khôi phục: ${it.message}") }
        }
    }

    fun deleteTrashPermanently(entry: TrashEntry) {
        storagePro.deletePermanently(entry)
        _uiState.update { it.copy(trashEntries = storagePro.listTrash()) }
    }

    fun emptyTrash() {
        storagePro.emptyTrash()
        _uiState.update { it.copy(trashEntries = emptyList()) }
        showMessage("Đã dọn sạch Thùng rác")
    }

    fun toggleWifiLanServer() {
        if (WifiLanServer.state.value.isRunning) {
            WifiLanServer.stop()
        } else {
            val inbox = File(repo.getWorkspaceDir(), "WiFi_Inbox")
            WifiLanServer.start(_uiState.value.allFiles, inbox) {
                refreshFiles()
            }
        }
    }

    fun setAutoUpdateCheck(enabled: Boolean) {
        AppUpdater.setAutoCheckEnabled(getApplication(), enabled)
        _uiState.update { it.copy(updateState = it.updateState.copy(autoCheckEnabled = enabled)) }
    }

    fun checkForUpdates(manual: Boolean = true) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    updateState = it.updateState.copy(
                        isChecking = true,
                        lastStatusText = "Đang kiểm tra bản mới trên GitHub..."
                    )
                )
            }
            AppUpdater.checkForUpdate()
                .onSuccess { info ->
                    if (info != null) {
                        _uiState.update {
                            it.copy(
                                updateState = it.updateState.copy(
                                    isChecking = false,
                                    availableUpdate = info,
                                    showDialog = true,
                                    lastStatusText = "Có bản mới v${info.latestVersion}!"
                                )
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                updateState = it.updateState.copy(
                                    isChecking = false,
                                    availableUpdate = null,
                                    lastStatusText = "Bạn đang dùng phiên bản mới nhất (v${it.updateState.currentVersion})"
                                )
                            )
                        }
                        if (manual) showMessage("OmniSuite Pro đang ở phiên bản mới nhất!")
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            updateState = it.updateState.copy(
                                isChecking = false,
                                lastStatusText = "Chưa kiểm tra được: ${err.message ?: "Mất mạng"}"
                            )
                        )
                    }
                    if (manual) showMessage("Không kiểm tra được cập nhật: ${err.message}")
                }
        }
    }

    fun openUpdateDialog() {
        _uiState.update { it.copy(updateState = it.updateState.copy(showDialog = true)) }
    }

    fun dismissUpdateDialog() {
        _uiState.update { it.copy(updateState = it.updateState.copy(showDialog = false)) }
    }

    fun downloadAndInstallUpdate() {
        val info = _uiState.value.updateState.availableUpdate ?: return
        if (_uiState.value.updateState.isDownloading) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    updateState = it.updateState.copy(
                        isDownloading = true,
                        downloadProgress = 0f,
                        lastStatusText = "Đang tải ${info.apkFileName}..."
                    )
                )
            }
            AppUpdater.downloadApk(getApplication(), info) { pct ->
                _uiState.update { st ->
                    st.copy(updateState = st.updateState.copy(downloadProgress = pct))
                }
            }.onSuccess { apkFile ->
                _uiState.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            isDownloading = false,
                            downloadProgress = 1f,
                            lastStatusText = "Đã tải xong ${apkFile.name}"
                        )
                    )
                }
                AppUpdater.installApk(getApplication(), apkFile)
                    .onSuccess { launched ->
                        if (!launched) {
                            showMessage("Hãy bật \"Cho phép từ nguồn này\" rồi bấm Cài đặt lại")
                        }
                    }
                    .onFailure { showMessage("Không mở được trình cài đặt: ${it.message}") }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        updateState = it.updateState.copy(
                            isDownloading = false,
                            lastStatusText = "Tải thất bại: ${err.message}"
                        )
                    )
                }
                showMessage("Lỗi tải bản cập nhật: ${err.message}")
            }
        }
    }

    fun lockItemIntoVault(item: OmniFileItem, deleteOriginal: Boolean) {
        viewModelScope.launch {
            val localFile = repo.ensureLocalFile(item)
            if (localFile == null) {
                showMessage("Không thể truy cập dữ liệu tệp")
                return@launch
            }
            val res = vault.lockFile(item, localFile, deleteOriginal)
            if (res.isSuccess) {
                _uiState.update { it.copy(vaultEntries = vault.listEntries()) }
                showMessage("Đã mã hóa AES-256 và đưa vào Kho ẩn")
                if (deleteOriginal) refreshFiles()
            } else {
                showMessage("Lỗi mã hóa: ${res.exceptionOrNull()?.message}")
            }
        }
    }

    fun unlockVault() {
        _uiState.update { it.copy(vaultUnlocked = true, vaultEntries = vault.listEntries()) }
    }

    fun lockVault() {
        vault.clearPreviewCache()
        _uiState.update { it.copy(vaultUnlocked = false) }
    }

    fun setVaultPin(pin: String) {
        vault.setPin(pin)
        _uiState.update { it.copy(hasVaultPin = true, vaultUnlocked = true, vaultEntries = vault.listEntries()) }
        showMessage("Đã thiết lập mã PIN Kho Bảo Mật")
    }

    fun verifyVaultPin(pin: String): Boolean {
        val ok = vault.verifyPin(pin)
        if (ok) unlockVault()
        return ok
    }

    fun openVaultEntry(entry: VaultEntry) {
        viewModelScope.launch {
            val res = vault.decryptToPreview(entry)
            res.onSuccess { tempItem -> openFile(tempItem) }
                .onFailure { showMessage("Không thể giải mã: ${it.message}") }
        }
    }

    fun restoreVaultEntry(entry: VaultEntry) {
        viewModelScope.launch {
            val dest = File(repo.getWorkspaceDir(), "KhoiPhuc")
            val res = vault.restoreEntry(entry, dest)
            res.onSuccess { out ->
                _uiState.update { it.copy(vaultEntries = vault.listEntries()) }
                showMessage("Đã khôi phục về ${out.name}")
                refreshFiles()
            }.onFailure {
                showMessage("Lỗi khôi phục: ${it.message}")
            }
        }
    }

    fun deleteVaultEntry(entry: VaultEntry) {
        vault.deleteEntry(entry)
        _uiState.update { it.copy(vaultEntries = vault.listEntries()) }
        showMessage("Đã xóa vĩnh viễn khỏi Kho ẩn")
    }

    // Playlists
    fun createPlaylist(name: String, trackPaths: List<String> = emptyList()) {
        val clean = name.trim().ifBlank { return }
        val updated = _uiState.value.playlists + AudioPlaylist(
            id = UUID.randomUUID().toString(),
            name = clean,
            trackPaths = trackPaths
        )
        repo.savePlaylists(updated)
        _uiState.update { it.copy(playlists = updated) }
        showMessage("Đã tạo danh sách phát \"$clean\"")
    }

    fun addTrackToPlaylist(playlistId: String, trackPath: String) {
        val updated = _uiState.value.playlists.map { pl ->
            if (pl.id == playlistId && trackPath !in pl.trackPaths) {
                pl.copy(trackPaths = pl.trackPaths + trackPath)
            } else pl
        }
        repo.savePlaylists(updated)
        _uiState.update { it.copy(playlists = updated) }
        showMessage("Đã thêm vào danh sách phát")
    }

    fun deletePlaylist(playlistId: String) {
        val updated = _uiState.value.playlists.filterNot { it.id == playlistId }
        repo.savePlaylists(updated)
        _uiState.update { it.copy(playlists = updated) }
    }

    // PDF Pro Batch Tools
    fun mergePdfs(items: List<OmniFileItem>, outputName: String) {
        viewModelScope.launch {
            val files = items.mapNotNull { repo.ensureLocalFile(it) }
            val out = File(repo.getWorkspaceDir(), "${outputName.trim().ifBlank { "GhepPDF_${System.currentTimeMillis() % 10000}" }}.pdf")
            val res = PdfEngine.mergePdfs(files, out)
            res.onSuccess { file ->
                showMessage("Đã ghép thành công: ${file.name}")
                refreshFiles()
                openFile(
                    OmniFileItem(
                        id = file.absolutePath,
                        name = file.name,
                        path = file.absolutePath,
                        uriString = Uri.fromFile(file).toString(),
                        extension = "pdf",
                        mimeType = "application/pdf",
                        sizeBytes = file.length(),
                        lastModified = file.lastModified(),
                        category = FileCategory.PDF
                    )
                )
            }.onFailure { showMessage("Lỗi ghép PDF: ${it.message}") }
        }
    }

    fun splitPdf(item: OmniFileItem, rangeSpec: String, outputName: String) {
        viewModelScope.launch {
            val src = repo.ensureLocalFile(item)
            if (src == null) {
                showMessage("Không đọc được tệp PDF nguồn")
                return@launch
            }
            val out = File(repo.getWorkspaceDir(), "${outputName.trim().ifBlank { "TachPDF_${System.currentTimeMillis() % 10000}" }}.pdf")
            val res = PdfEngine.splitPdf(src, rangeSpec, out)
            res.onSuccess { file ->
                showMessage("Đã tách thành công: ${file.name}")
                refreshFiles()
                openFile(
                    OmniFileItem(
                        id = file.absolutePath,
                        name = file.name,
                        path = file.absolutePath,
                        uriString = Uri.fromFile(file).toString(),
                        extension = "pdf",
                        mimeType = "application/pdf",
                        sizeBytes = file.length(),
                        lastModified = file.lastModified(),
                        category = FileCategory.PDF
                    )
                )
            }.onFailure { showMessage("Lỗi tách PDF: ${it.message}") }
        }
    }

    fun convertImagesToPdf(images: List<OmniFileItem>, outputName: String) {
        viewModelScope.launch {
            val files = images.mapNotNull { repo.ensureLocalFile(it) }
            val out = File(repo.getWorkspaceDir(), "${outputName.trim().ifBlank { "AnhSangPDF_${System.currentTimeMillis() % 10000}" }}.pdf")
            val res = PdfEngine.imagesToPdf(files, out)
            res.onSuccess { file ->
                showMessage("Đã tạo PDF từ ${files.size} ảnh: ${file.name}")
                refreshFiles()
                openFile(
                    OmniFileItem(
                        id = file.absolutePath,
                        name = file.name,
                        path = file.absolutePath,
                        uriString = Uri.fromFile(file).toString(),
                        extension = "pdf",
                        mimeType = "application/pdf",
                        sizeBytes = file.length(),
                        lastModified = file.lastModified(),
                        category = FileCategory.PDF
                    )
                )
            }.onFailure { showMessage("Lỗi tạo PDF từ ảnh: ${it.message}") }
        }
    }
}
