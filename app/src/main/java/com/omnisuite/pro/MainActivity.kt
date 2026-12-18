package com.omnisuite.pro

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.omnisuite.pro.media.OmniAudioController
import com.omnisuite.pro.model.ActiveViewer
import com.omnisuite.pro.model.AppThemeMode
import com.omnisuite.pro.model.FileCategory
import com.omnisuite.pro.model.MainTab
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.model.formatFileSize
import com.omnisuite.pro.model.tabKeyOrNull
import com.omnisuite.pro.ui.OmniViewModel
import com.omnisuite.pro.ui.screens.DocumentScannerScreen
import com.omnisuite.pro.ui.screens.DocxEditorScreen
import com.omnisuite.pro.ui.screens.EpubReaderScreen
import com.omnisuite.pro.ui.screens.FilesScreen
import com.omnisuite.pro.ui.screens.HomeScreen
import com.omnisuite.pro.ui.screens.ImageViewerScreen
import com.omnisuite.pro.ui.screens.MediaConverterScreen
import com.omnisuite.pro.ui.screens.MediaHubScreen
import com.omnisuite.pro.ui.screens.MusicPlayerScreen
import com.omnisuite.pro.ui.screens.PdfStudioScreen
import com.omnisuite.pro.ui.screens.PhotoCollageScreen
import com.omnisuite.pro.ui.screens.PptxEditorScreen
import com.omnisuite.pro.ui.screens.QrStudioScreen
import com.omnisuite.pro.ui.screens.TextDocEditorScreen
import com.omnisuite.pro.ui.screens.ToolsScreen
import com.omnisuite.pro.ui.screens.VaultScreen
import com.omnisuite.pro.ui.screens.VideoPlayerScreen
import com.omnisuite.pro.ui.screens.XlsxEditorScreen
import com.omnisuite.pro.ui.screens.ZipExplorerScreen
import com.omnisuite.pro.ui.theme.GlassBottomNavBar
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LiquidGlassBackdrop
import com.omnisuite.pro.ui.theme.LocalLiquidGlass
import com.omnisuite.pro.ui.theme.MiniAudioPlayerBar
import com.omnisuite.pro.ui.theme.OmniSuiteTheme
import com.omnisuite.pro.ui.theme.OpenDocumentTabsBar

class MainActivity : ComponentActivity() {

    private val viewModel: OmniViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        applyRefreshRate(viewModel.uiState.value.highRefreshRate)
        handleIncomingIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsState()

            LaunchedEffect(state.highRefreshRate) {
                applyRefreshRate(state.highRefreshRate)
            }

            // Runtime Media & Notification permissions
            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) {
                viewModel.refreshFiles()
            }

            LaunchedEffect(Unit) {
                val perms = buildList {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.READ_MEDIA_IMAGES)
                        add(Manifest.permission.READ_MEDIA_VIDEO)
                        add(Manifest.permission.READ_MEDIA_AUDIO)
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        add(Manifest.permission.READ_EXTERNAL_STORAGE)
                        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
                            add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        }
                    }
                }
                permissionLauncher.launch(perms.toTypedArray())
            }

            val openDocumentLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                if (uri != null) {
                    runCatching {
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    viewModel.openExternalUri(uri)
                }
            }

            val importBackupLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                if (uri != null) viewModel.importAppBackup(uri)
            }

            OmniSuiteTheme(themeMode = state.themeMode) {
                OmniSuiteRoot(
                    viewModel = viewModel,
                    openSystemPicker = { openDocumentLauncher.launch(arrayOf("*/*")) },
                    importBackupPicker = { importBackupLauncher.launch(arrayOf("*/*")) },
                    requestFullStorage = { openAllFilesPermissionSettings() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshFiles()
    }

    override fun onStop() {
        super.onStop()
        // Auto-lock encrypted vault when leaving the app
        if (viewModel.uiState.value.vaultUnlocked) {
            viewModel.lockVault()
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val dataUri = intent.data ?: return
                viewModel.openExternalUri(dataUri, intent.type)
            }
            "com.omnisuite.pro.SHORTCUT_SCANNER" -> viewModel.openDocumentScanner()
            "com.omnisuite.pro.SHORTCUT_NEW_WORD" -> viewModel.createNewDocument(FileCategory.WORD, "TaiLieu_${System.currentTimeMillis() % 1000}")
            "com.omnisuite.pro.SHORTCUT_MEDIA" -> viewModel.openMediaConverter(2)
            "com.omnisuite.pro.SHORTCUT_VAULT" -> viewModel.selectTab(MainTab.VAULT)
        }
    }

    private fun openAllFilesPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }.onFailure {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        }
    }

    private fun applyRefreshRate(highRefresh: Boolean) {
        runCatching {
            val disp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else @Suppress("DEPRECATION") windowManager.defaultDisplay
            val modes = disp?.supportedModes ?: return
            val targetMode = if (highRefresh) {
                modes.maxByOrNull { it.refreshRate }
            } else {
                modes.minByOrNull { kotlin.math.abs(it.refreshRate - 60f) }
            }
            if (targetMode != null) {
                val attrs = window.attributes
                attrs.preferredDisplayModeId = targetMode.modeId
                window.attributes = attrs
            }
        }
    }
}

@Composable
private fun OmniSuiteRoot(
    viewModel: OmniViewModel,
    openSystemPicker: () -> Unit,
    importBackupPicker: () -> Unit,
    requestFullStorage: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val audioState by OmniAudioController.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingCreateCategory by remember { mutableStateOf<FileCategory?>(null) }
    var newDocTitle by remember { mutableStateOf("") }
    var selectedFileForMenu by remember { mutableStateOf<OmniFileItem?>(null) }
    var fileToRename by remember { mutableStateOf<OmniFileItem?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var fileToLockVault by remember { mutableStateOf<OmniFileItem?>(null) }
    var deleteOrigOnVault by remember { mutableStateOf(false) }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearMessage()
    }

    BackHandler(enabled = state.activeViewer != ActiveViewer.None) {
        viewModel.closeViewer()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val viewer = state.activeViewer) {
            ActiveViewer.None -> {
                val hasMiniPlayer = audioState.currentTrack != null
                val bottomPad = PaddingValues(bottom = if (hasMiniPlayer) 168.dp else 104.dp)

                LiquidGlassBackdrop {
                    AnimatedContent(
                        targetState = state.selectedTab,
                        label = "tabSwitch",
                        modifier = Modifier.fillMaxSize()
                    ) { tab ->
                        when (tab) {
                            MainTab.HOME -> HomeScreen(
                                state = state,
                                onRefresh = { viewModel.refreshFiles() },
                                onToggleTheme = {
                                    val next = when (state.themeMode) {
                                        AppThemeMode.AMOLED_DARK -> AppThemeMode.LIGHT_FROST
                                        AppThemeMode.LIGHT_FROST -> AppThemeMode.SYSTEM
                                        AppThemeMode.SYSTEM -> AppThemeMode.AMOLED_DARK
                                    }
                                    viewModel.setThemeMode(next)
                                },
                                onOpenSystemPicker = openSystemPicker,
                                onRequestFullStorage = requestFullStorage,
                                onSearchClick = { viewModel.selectTab(MainTab.FILES) },
                                onCategoryClick = { viewModel.selectCategoryAndOpenFiles(it) },
                                onQuickCreate = { cat ->
                                    pendingCreateCategory = cat
                                    newDocTitle = ""
                                },
                                onFileClick = { viewModel.openFile(it) },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onFileMoreClick = { selectedFileForMenu = it },
                                onOpenUpdateDialog = { viewModel.openUpdateDialog() },
                                contentBottomPadding = bottomPad
                            )

                            MainTab.FILES -> FilesScreen(
                                state = state,
                                onSearchChange = { viewModel.updateSearch(it) },
                                onSelectCategory = { viewModel.selectCategory(it) },
                                onSelectSort = { viewModel.setSortMode(it) },
                                onOpenSystemPicker = openSystemPicker,
                                onCreateNewClick = {
                                    pendingCreateCategory = FileCategory.WORD
                                    newDocTitle = ""
                                },
                                onFileClick = { viewModel.openFile(it) },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onFileMoreClick = { selectedFileForMenu = it },
                                bottomPadding = bottomPad
                            )

                            MainTab.MEDIA -> MediaHubScreen(
                                state = state,
                                repo = viewModel.repo,
                                onOpenFile = { viewModel.openFile(it) },
                                onPlayMusicQueue = { q, idx -> viewModel.openMusicQueue(q, idx) },
                                onCreatePlaylist = { viewModel.createPlaylist(it) },
                                onAddTrackToPlaylist = { pid, path -> viewModel.addTrackToPlaylist(pid, path) },
                                onDeletePlaylist = { viewModel.deletePlaylist(it) },
                                onOpenPhotoCollage = { picks -> viewModel.openPhotoCollage(picks) },
                                onBatchDeleteToTrash = { picks -> viewModel.deleteItemsToTrash(picks) },
                                onBatchPermanentDeleted = { viewModel.refreshFiles() },
                                onBatchImagesToPdf = { picks -> viewModel.convertImagesToPdf(picks, "AnhGhep_${System.currentTimeMillis() % 1000}") },
                                onBatchLockVault = { picks -> viewModel.lockMultipleIntoVault(picks) },
                                onMessage = { viewModel.showMessage(it) },
                                bottomPadding = bottomPad
                            )

                            MainTab.TOOLS -> ToolsScreen(
                                state = state,
                                onCreateOfficeDoc = { cat ->
                                    pendingCreateCategory = cat
                                    newDocTitle = ""
                                },
                                onCreateWordTemplate = { tpl, title -> viewModel.createWordFromTemplate(tpl, title) },
                                onOpenScanner = { viewModel.openDocumentScanner() },
                                onOpenMediaConverter = { tabIdx -> viewModel.openMediaConverter(tabIdx) },
                                onOpenQrStudio = { initial -> viewModel.openQrStudio(initial) },
                                onOpenPhotoCollage = { viewModel.openPhotoCollage() },
                                onOpenSystemPicker = openSystemPicker,
                                onMergePdfs = { items, out -> viewModel.mergePdfs(items, out) },
                                onSplitPdf = { item, range, out -> viewModel.splitPdf(item, range, out) },
                                onImagesToPdf = { imgs, out -> viewModel.convertImagesToPdf(imgs, out) },
                                onWatermarkPdf = { item, text, alpha -> viewModel.watermarkPdf(item, text, alpha) },
                                onCompressPdf = { item, level -> viewModel.compressPdf(item, level) },
                                onConvertImage = { item, fmt, q -> viewModel.convertImageFormat(item, fmt, q) },
                                onBatchConvertImages = { items, fmt, q, maxDim -> viewModel.batchConvertImages(items, fmt, q, maxDim) },
                                onExportAppBackup = { viewModel.exportAppBackup() },
                                onImportAppBackup = importBackupPicker,
                                onCreateZip = { items, name -> viewModel.createZipArchive(items, name) },
                                onScanDuplicates = { viewModel.scanDuplicates() },
                                onDeleteDuplicateFile = { viewModel.deleteItem(it) },
                                onRestoreTrash = { viewModel.restoreTrash(it) },
                                onDeleteTrashPermanent = { viewModel.deleteTrashPermanently(it) },
                                onEmptyTrash = { viewModel.emptyTrash() },
                                onToggleWifiShare = { viewModel.toggleWifiLanServer() },
                                onSaveAiConfig = { viewModel.saveAiConfig(it) },
                                onSelectTheme = { viewModel.setThemeMode(it) },
                                onToggleHighRefresh = { viewModel.setHighRefreshRate(it) },
                                onRequestFullStorage = requestFullStorage,
                                onCheckForUpdate = { viewModel.checkForUpdates(manual = true) },
                                onToggleAutoUpdate = { viewModel.setAutoUpdateCheck(it) },
                                bottomPadding = bottomPad
                            )

                            MainTab.VAULT -> VaultScreen(
                                state = state,
                                onBiometricSuccess = { viewModel.unlockVault() },
                                onSetPin = { viewModel.setVaultPin(it) },
                                onVerifyPin = { viewModel.verifyVaultPin(it) },
                                onLockNow = { viewModel.lockVault() },
                                onAddFileToVault = { item, del -> viewModel.lockItemIntoVault(item, del) },
                                onOpenVaultEntry = { viewModel.openVaultEntry(it) },
                                onRestoreVaultEntry = { viewModel.restoreVaultEntry(it) },
                                onDeleteVaultEntry = { viewModel.deleteVaultEntry(it) },
                                bottomPadding = bottomPad
                            )
                        }
                    }

                    // Docked Mini-Player + Glass Bottom Navigation
                    Column(
                        modifier = Modifier.align(Alignment.BottomCenter),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasMiniPlayer) {
                            MiniAudioPlayerBar(
                                audioState = audioState,
                                onOpenFullPlayer = { viewModel.openCurrentMusicPlayer() },
                                onTogglePlay = { OmniAudioController.togglePlayPause() },
                                onNext = { OmniAudioController.next() },
                                onClose = { OmniAudioController.stopAndClear() }
                            )
                        }
                        GlassBottomNavBar(
                            selectedTab = state.selectedTab,
                            onSelectTab = { viewModel.selectTab(it) }
                        )
                    }
                }
            }

            is ActiveViewer.Docx,
            is ActiveViewer.Xlsx,
            is ActiveViewer.Pptx,
            is ActiveViewer.Text,
            is ActiveViewer.Epub,
            is ActiveViewer.Pdf -> {
                val showTabsBar = state.openDocTabs.size >= 2
                Column(modifier = Modifier.fillMaxSize()) {
                    if (showTabsBar) {
                        OpenDocumentTabsBar(
                            tabs = state.openDocTabs,
                            activeKey = viewer.tabKeyOrNull(),
                            onSelectTab = { viewModel.switchToDocTab(it) },
                            onCloseTab = { viewModel.closeDocTab(it) },
                            onAddTab = { viewModel.closeViewer() }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .then(if (showTabsBar) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier)
                    ) {
                        when (viewer) {
                            is ActiveViewer.Docx -> DocxEditorScreen(
                                fileItem = viewer.file,
                                repo = viewModel.repo,
                                aiEngine = viewModel.aiEngine,
                                backupManager = viewModel.backupManager,
                                onClose = { viewModel.closeViewer() },
                                onMessage = { viewModel.showMessage(it) }
                            )

                            is ActiveViewer.Xlsx -> XlsxEditorScreen(
                                fileItem = viewer.file,
                                repo = viewModel.repo,
                                backupManager = viewModel.backupManager,
                                onClose = { viewModel.closeViewer() },
                                onMessage = { viewModel.showMessage(it) }
                            )

                            is ActiveViewer.Pptx -> PptxEditorScreen(
                                fileItem = viewer.file,
                                repo = viewModel.repo,
                                onClose = { viewModel.closeViewer() },
                                onMessage = { viewModel.showMessage(it) }
                            )

                            is ActiveViewer.Text -> TextDocEditorScreen(
                                fileItem = viewer.file,
                                repo = viewModel.repo,
                                aiEngine = viewModel.aiEngine,
                                onClose = { viewModel.closeViewer() },
                                onMessage = { viewModel.showMessage(it) }
                            )

                            is ActiveViewer.Epub -> EpubReaderScreen(
                                fileItem = viewer.file,
                                resolveFile = { viewModel.repo.ensureLocalFile(it) },
                                onBack = { viewModel.closeViewer() }
                            )

                            is ActiveViewer.Pdf -> PdfStudioScreen(
                                fileItem = viewer.file,
                                repo = viewModel.repo,
                                onClose = { viewModel.closeViewer() },
                                onMessage = { viewModel.showMessage(it) }
                            )

                            else -> Unit
                        }
                    }
                }
            }

            is ActiveViewer.QrStudio -> QrStudioScreen(
                initialText = viewer.initialText,
                onBack = { viewModel.closeViewer() }
            )

            is ActiveViewer.Image -> ImageViewerScreen(
                initialItem = viewer.file,
                gallery = viewer.gallery,
                repo = viewModel.repo,
                onToggleFavorite = { viewModel.toggleFavorite(it) },
                onDeleteToTrash = { viewModel.deleteItem(it) },
                onDeletePermanentDone = { viewModel.refreshFiles() },
                onRenamePhoto = { item, newName -> viewModel.renameItem(item, newName) },
                onLockInVault = { viewModel.lockItemIntoVault(it, deleteOriginal = false) },
                onExportToPdf = { viewModel.exportSingleImageToPdf(it) },
                onPhotosChanged = { viewModel.refreshFiles() },
                onClose = { viewModel.closeViewer() },
                onMessage = { viewModel.showMessage(it) }
            )

            is ActiveViewer.PhotoCollage -> PhotoCollageScreen(
                allPhotos = state.allFiles.filter { it.category == FileCategory.IMAGE },
                initialPhotos = viewer.initialPhotos,
                repo = viewModel.repo,
                onCollageCreated = { f -> viewModel.openCreatedImageFile(f) },
                onClose = { viewModel.closeViewer() },
                onMessage = { viewModel.showMessage(it) }
            )

            is ActiveViewer.Video -> VideoPlayerScreen(
                fileItem = viewer.file,
                repo = viewModel.repo,
                onClose = { viewModel.closeViewer() },
                onMessage = { viewModel.showMessage(it) }
            )

            is ActiveViewer.Music -> MusicPlayerScreen(
                onClose = { viewModel.closeViewer() }
            )

            is ActiveViewer.Zip -> ZipExplorerScreen(
                fileItem = viewer.file,
                repo = viewModel.repo,
                onOpenExtractedFile = { extracted -> viewModel.openFile(extracted) },
                onClose = { viewModel.closeViewer() },
                onMessage = { viewModel.showMessage(it) }
            )

            ActiveViewer.Scanner -> DocumentScannerScreen(
                repo = viewModel.repo,
                onPdfCreated = { pdf ->
                    viewModel.showMessage("Đã tạo PDF quét: ${pdf.name}")
                    viewModel.openGeneratedPdf(pdf)
                },
                onClose = { viewModel.closeViewer() },
                onMessage = { viewModel.showMessage(it) }
            )

            is ActiveViewer.MediaConverter -> MediaConverterScreen(
                allFiles = state.allFiles,
                initialTab = viewer.initialTab,
                preselectedFile = viewer.preselectedFile,
                repo = viewModel.repo,
                onOpenResultFile = { file, cat -> viewModel.openCreatedMediaFile(file, cat) },
                onClose = { viewModel.closeViewer() },
                onMessage = { viewModel.showMessage(it) }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 94.dp, start = 16.dp, end = 16.dp)
        )
    }

    // Create New Office Document Dialog
    pendingCreateCategory?.let { cat ->
        AlertDialog(
            onDismissRequest = { pendingCreateCategory = null },
            title = { Text("Tạo mới ${cat.labelVi} (.${cat.shortBadge.lowercase()})") },
            text = {
                OutlinedTextField(
                    value = newDocTitle,
                    onValueChange = { newDocTitle = it },
                    label = { Text("Nhập tên tài liệu") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.createNewDocument(cat, newDocTitle)
                    pendingCreateCategory = null
                }) { Text("Tạo & Mở") }
            },
            dismissButton = {
                TextButton(onClick = { pendingCreateCategory = null }) { Text("Hủy") }
            }
        )
    }

    // File Context Menu Dialog
    selectedFileForMenu?.let { item ->
        val g = LocalLiquidGlass.current
        AlertDialog(
            onDismissRequest = { selectedFileForMenu = null },
            title = { Text(item.name, maxLines = 2) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionMenuRow(Icons.Rounded.OpenInNew, "Mở tệp", g.accentCyan) {
                        selectedFileForMenu = null
                        viewModel.openFile(item)
                    }
                    if (item.category == FileCategory.VIDEO || item.category == FileCategory.AUDIO) {
                        ActionMenuRow(Icons.Rounded.SwapHoriz, "Đổi đuôi / Cắt MP3 & Video", g.accentViolet) {
                            selectedFileForMenu = null
                            val tab = if (item.category == FileCategory.VIDEO) 0 else 2
                            viewModel.openMediaConverter(tab, item)
                        }
                    }
                    ActionMenuRow(Icons.Rounded.Star, if (item.isFavorite) "Bỏ yêu thích" else "Thêm vào yêu thích", g.accentAmber) {
                        selectedFileForMenu = null
                        viewModel.toggleFavorite(item)
                    }
                    ActionMenuRow(Icons.Rounded.DriveFileRenameOutline, "Đổi tên", g.accentIndigo) {
                        selectedFileForMenu = null
                        fileToRename = item
                        renameInput = item.name.substringBeforeLast('.')
                    }
                    ActionMenuRow(Icons.Rounded.Share, "Chia sẻ tệp", g.accentEmerald) {
                        selectedFileForMenu = null
                        viewModel.repo.shareFile(item)
                    }
                    ActionMenuRow(Icons.Rounded.Lock, "Đưa vào Kho Bảo Mật AES-256", g.accentViolet) {
                        selectedFileForMenu = null
                        deleteOrigOnVault = false
                        fileToLockVault = item
                    }
                    ActionMenuRow(Icons.Rounded.Delete, "Xóa tệp", g.accentRose) {
                        selectedFileForMenu = null
                        viewModel.deleteItem(item)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedFileForMenu = null }) { Text("Đóng") }
            }
        )
    }

    // Rename Dialog
    fileToRename?.let { item ->
        AlertDialog(
            onDismissRequest = { fileToRename = null },
            title = { Text("Đổi tên tệp") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("Tên mới") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.renameItem(item, renameInput)
                    fileToRename = null
                }) { Text("Lưu") }
            },
            dismissButton = {
                TextButton(onClick = { fileToRename = null }) { Text("Hủy") }
            }
        )
    }

    // Lock into Vault Confirmation Dialog
    fileToLockVault?.let { item ->
        AlertDialog(
            onDismissRequest = { fileToLockVault = null },
            title = { Text("Mã hóa AES-256 vào Kho ẩn") },
            text = {
                Column {
                    Text("Tệp \"${item.name}\" sẽ được mã hóa bằng AndroidKeyStore AES-256-GCM và cất an toàn trong Kho Bảo Mật.")
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = deleteOrigOnVault, onCheckedChange = { deleteOrigOnVault = it })
                        Text("Xóa bản gốc ngoài bộ nhớ sau khi khóa")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.lockItemIntoVault(item, deleteOrigOnVault)
                    fileToLockVault = null
                }) { Text("Mã hóa ngay") }
            },
            dismissButton = {
                TextButton(onClick = { fileToLockVault = null }) { Text("Hủy") }
            }
        )
    }

    // Global Auto-Update Dialog (GitHub Releases)
    val updState = state.updateState
    val updInfo = updState.availableUpdate
    if (updState.showDialog && updInfo != null) {
        AlertDialog(
            onDismissRequest = { if (!updState.isDownloading) viewModel.dismissUpdateDialog() },
            title = { Text("Cập nhật mới: ${updInfo.title}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Phiên bản hiện tại: v${updState.currentVersion}  →  Mới: v${updInfo.latestVersion}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (updInfo.apkSizeBytes > 0L) {
                        Text("Dung lượng APK: ${formatFileSize(updInfo.apkSizeBytes)}", style = MaterialTheme.typography.labelMedium)
                    }
                    Text(updInfo.releaseNotes, style = MaterialTheme.typography.bodyMedium)
                    if (updState.isDownloading) {
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { updState.downloadProgress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Đang tải xuống: ${(updState.downloadProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !updState.isDownloading,
                    onClick = { viewModel.downloadAndInstallUpdate() }
                ) {
                    Text(if (updState.isDownloading) "Đang tải..." else "Tải & Cài đặt ngay")
                }
            },
            dismissButton = {
                if (!updState.isDownloading) {
                    TextButton(onClick = { viewModel.dismissUpdateDialog() }) { Text("Để sau") }
                }
            }
        )
    }
}

@Composable
private fun ActionMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    val g = LocalLiquidGlass.current
    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint)
            Text(label, style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
        }
    }
}
