package com.omnisuite.pro.ui.screens

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.FormatStrikethrough
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SaveAs
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Toc
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnisuite.pro.ai.AiAssistantEngine
import com.omnisuite.pro.ai.OmniTtsController
import com.omnisuite.pro.data.BackupAndHistoryManager
import com.omnisuite.pro.data.DocVersionSnapshot
import com.omnisuite.pro.data.FileRepository
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.model.formatFileSize
import com.omnisuite.pro.model.formatShortDate
import com.omnisuite.pro.office.DocAlignment
import com.omnisuite.pro.office.DocBlock
import com.omnisuite.pro.office.DocBlockType
import com.omnisuite.pro.office.DocxDocumentModel
import com.omnisuite.pro.office.DocxEngine
import com.omnisuite.pro.ui.components.AiDocumentAssistantDialog
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LiquidGlassBackdrop
import com.omnisuite.pro.ui.theme.LocalLiquidGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

@Composable
fun DocxEditorScreen(
    fileItem: OmniFileItem,
    repo: FileRepository,
    aiEngine: AiAssistantEngine,
    backupManager: BackupAndHistoryManager? = null,
    onClose: () -> Unit,
    onMessage: (String) -> Unit
) {
    val g = LocalLiquidGlass.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val ttsState by OmniTtsController.state.collectAsState()

    var workingFile by remember { mutableStateOf<File?>(null) }
    var blocks by remember { mutableStateOf<List<DocBlock>>(emptyList()) }
    var selectedIdx by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var isEditMode by remember { mutableStateOf(false) }
    var isDarkPaper by remember { mutableStateOf(false) } // Authentic bright paper by default on open
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var hasUnsaved by remember { mutableStateOf(false) }

    // Ribbon state (3 focused tabs: 0=Chữ, 1=Đoạn, 2=Chèn & Khối)
    var activeRibbonTab by remember { mutableIntStateOf(0) }
    var ribbonExpanded by remember { mutableStateOf(true) }

    // Undo / Redo stacks
    val undoStack = remember { mutableStateListOf<List<DocBlock>>() }
    val redoStack = remember { mutableStateListOf<List<DocBlock>>() }

    var showMoreMenu by remember { mutableStateOf(false) }
    var showFindReplace by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var showAiDialog by remember { mutableStateOf(false) }
    var showOutlineDialog by remember { mutableStateOf(false) }
    var showSaveAsDialog by remember { mutableStateOf(false) }
    var saveAsName by remember { mutableStateOf(fileItem.name.substringBeforeLast('.') + "_copy") }
    var showVersionHistory by remember { mutableStateOf(false) }
    var versionSnapshots by remember { mutableStateOf<List<DocVersionSnapshot>>(emptyList()) }

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
            if (!spoken.isNullOrBlank()) {
                isEditMode = true
                if (selectedIdx in blocks.indices && blocks[selectedIdx].type != DocBlockType.IMAGE && blocks[selectedIdx].type != DocBlockType.TABLE) {
                    val cur = blocks[selectedIdx]
                    val merged = if (cur.text.isBlank()) spoken else "${cur.text} $spoken"
                    val next = blocks.mapIndexed { i, b -> if (i == selectedIdx) b.copy(text = merged) else b }
                    undoStack.add(blocks)
                    if (undoStack.size > 30) undoStack.removeAt(0)
                    redoStack.clear()
                    blocks = next
                    hasUnsaved = true
                } else {
                    val next = blocks + DocBlock(text = spoken)
                    undoStack.add(blocks)
                    if (undoStack.size > 30) undoStack.removeAt(0)
                    redoStack.clear()
                    blocks = next
                    selectedIdx = next.lastIndex
                    hasUnsaved = true
                }
                onMessage("Đã nhập giọng nói vào tài liệu")
            }
        }
    }

    fun launchVietnameseVoice() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Đọc nội dung tiếng Việt để chèn vào Word...")
        }
        runCatching { voiceLauncher.launch(intent) }
            .onFailure { onMessage("Thiết bị chưa cài dịch vụ nhận diện giọng nói Google") }
    }

    fun commitBlocks(next: List<DocBlock>, recordUndo: Boolean = true) {
        if (recordUndo && blocks != next) {
            undoStack.add(blocks)
            if (undoStack.size > 30) undoStack.removeAt(0)
            redoStack.clear()
        }
        blocks = next
        hasUnsaved = true
    }

    fun performUndo() {
        if (undoStack.isEmpty()) return
        redoStack.add(blocks)
        blocks = undoStack.removeAt(undoStack.lastIndex)
        selectedIdx = selectedIdx.coerceIn(0, (blocks.size - 1).coerceAtLeast(0))
        hasUnsaved = true
    }

    fun performRedo() {
        if (redoStack.isEmpty()) return
        undoStack.add(blocks)
        blocks = redoStack.removeAt(redoStack.lastIndex)
        selectedIdx = selectedIdx.coerceIn(0, (blocks.size - 1).coerceAtLeast(0))
        hasUnsaved = true
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    val imgDir = File(repo.getWorkspaceDir(), ".doc_images").apply { mkdirs() }
                    val outImg = File(imgDir, "img_${System.currentTimeMillis()}.jpg")
                    ctx.contentResolver.openInputStream(uri)?.use { inp ->
                        FileOutputStream(outImg).use { out -> inp.copyTo(out) }
                    }
                    outImg
                }.onSuccess { imgFile ->
                    withContext(Dispatchers.Main) {
                        val insertAt = (selectedIdx + 1).coerceIn(0, blocks.size)
                        val next = blocks.toMutableList().apply {
                            add(insertAt, DocBlock(type = DocBlockType.IMAGE, text = imgFile.name, imagePath = imgFile.absolutePath))
                        }
                        commitBlocks(next)
                        selectedIdx = insertAt
                        onMessage("Đã chèn hình ảnh vào tài liệu")
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { OmniTtsController.stop() }
    }

    LaunchedEffect(fileItem.id) {
        isLoading = true
        val local = repo.ensureLocalFile(fileItem)
        workingFile = local
        if (local != null) {
            DocxEngine.load(local).onSuccess { doc ->
                blocks = doc.blocks
            }.onFailure {
                onMessage("Không thể đọc DOCX: ${it.message}")
                blocks = listOf(DocBlock(text = ""))
            }
        }
        isLoading = false
    }

    fun updateSelected(transform: (DocBlock) -> DocBlock) {
        if (selectedIdx !in blocks.indices) return
        commitBlocks(blocks.mapIndexed { i, b -> if (i == selectedIdx) transform(b) else b })
    }

    fun saveToFile(targetFile: File, syncOriginal: Boolean = false) {
        scope.launch {
            if (targetFile.exists()) {
                backupManager?.recordSnapshot(fileItem.id, targetFile)
            }
            DocxEngine.save(targetFile, DocxDocumentModel(targetFile.nameWithoutExtension, blocks))
                .onSuccess { saved ->
                    workingFile = saved
                    hasUnsaved = false
                    val msg = if (syncOriginal) repo.syncSavedFileBack(fileItem, saved) else "Đã lưu ${saved.name}"
                    onMessage(msg)
                }
                .onFailure { onMessage("Lỗi lưu tệp: ${it.message}") }
        }
    }

    fun saveFile() {
        val target = workingFile ?: File(repo.getWorkspaceDir(), fileItem.name.substringBeforeLast('.') + ".docx")
        val saveTarget = if (target.extension.equals("docx", true)) target else File(repo.getWorkspaceDir(), "${target.nameWithoutExtension}.docx")
        saveToFile(saveTarget, syncOriginal = true)
    }

    fun exportPdf() {
        scope.launch {
            val outPdf = File(repo.getWorkspaceDir(), "${fileItem.name.substringBeforeLast('.')}_export.pdf")
            DocxEngine.exportToPdf(DocxDocumentModel(fileItem.name.substringBeforeLast('.'), blocks), outPdf)
                .onSuccess { onMessage("Đã xuất PDF: ${it.name}") }
                .onFailure { onMessage("Lỗi xuất PDF: ${it.message}") }
        }
    }

    val fullPlainText = remember(blocks) { blocks.joinToString("\n") { it.text } }
    val totalWords = remember(fullPlainText) { fullPlainText.trim().split(Regex("\\s+")).count { it.isNotEmpty() } }
    val readMin = ((totalWords / 200) + 1).coerceAtLeast(1)

    LiquidGlassBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown && ev.isCtrlPressed) {
                        when (ev.key) {
                            Key.S -> { saveFile(); true }
                            Key.Z -> { performUndo(); true }
                            Key.Y -> { performRedo(); true }
                            Key.F -> { showFindReplace = true; true }
                            else -> false
                        }
                    } else false
                }
        ) {
            // 1 Single Unified Top Bar (Clean Office Mobile style)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Quay lại", tint = g.textPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = fileItem.name + if (hasUnsaved) " *" else "",
                        style = MaterialTheme.typography.titleMedium,
                        color = g.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = (if (isEditMode) "Đang sửa" else "Chế độ Đọc") + " • $totalWords từ • ~${readMin}p",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isEditMode) g.accentCyan else g.textMuted
                    )
                }

                if (isEditMode) {
                    IconButton(onClick = { launchVietnameseVoice() }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Mic, contentDescription = "Đọc giọng nói", tint = g.accentViolet, modifier = Modifier.size(19.dp))
                    }
                    IconButton(enabled = undoStack.isNotEmpty(), onClick = { performUndo() }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Undo, contentDescription = "Hoàn tác", tint = if (undoStack.isNotEmpty()) g.textPrimary else g.textMuted.copy(alpha = 0.35f), modifier = Modifier.size(19.dp))
                    }
                    IconButton(enabled = redoStack.isNotEmpty(), onClick = { performRedo() }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Redo, contentDescription = "Làm lại", tint = if (redoStack.isNotEmpty()) g.textPrimary else g.textMuted.copy(alpha = 0.35f), modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = { saveFile() }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Save, contentDescription = "Lưu", tint = g.accentCyan, modifier = Modifier.size(20.dp))
                    }
                }

                // Glowing Mode Toggle Pill: "Sửa" / "Xong"
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isEditMode) g.accentEmerald.copy(alpha = 0.22f) else g.accentCyan.copy(alpha = 0.22f))
                        .border(1.dp, if (isEditMode) g.accentEmerald else g.accentCyan, RoundedCornerShape(14.dp))
                        .clickable { isEditMode = !isEditMode }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isEditMode) Icons.Rounded.Check else Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = if (isEditMode) g.accentEmerald else g.accentCyan,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isEditMode) "Xong" else "Sửa",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isEditMode) g.accentEmerald else g.accentCyan
                    )
                }

                // Overflow Menu (TTS, AI, Outline, Find/Replace, Paper, Save As, Export PDF)
                Box {
                    IconButton(onClick = { showMoreMenu = true }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Thêm", tint = g.textPrimary)
                    }
                    DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(if (ttsState.isSpeaking) Icons.Rounded.StopCircle else Icons.Rounded.RecordVoiceOver, null, tint = g.accentEmerald) },
                            text = { Text(if (ttsState.isSpeaking) "Dừng đọc TTS" else "Đọc to tài liệu (TTS)") },
                            onClick = {
                                showMoreMenu = false
                                if (ttsState.isSpeaking) OmniTtsController.stop() else OmniTtsController.speak(ctx, fullPlainText)
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, tint = g.accentViolet) },
                            text = { Text("Trợ lý AI (Tóm tắt / Dịch / Sửa)") },
                            onClick = { showMoreMenu = false; showAiDialog = true }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Toc, null, tint = g.accentCyan) },
                            text = { Text("Mục lục tự động") },
                            onClick = { showMoreMenu = false; showOutlineDialog = true }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.FindReplace, null, tint = g.accentAmber) },
                            text = { Text("Tìm & Thay thế") },
                            onClick = { showMoreMenu = false; showFindReplace = true }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(if (isDarkPaper) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, null) },
                            text = { Text(if (isDarkPaper) "Chuyển giấy Trắng chuẩn A4" else "Chuyển giấy Tối đọc đêm") },
                            onClick = { showMoreMenu = false; isDarkPaper = !isDarkPaper }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Mic, null, tint = g.accentViolet) },
                            text = { Text("Nhập văn bản bằng Giọng nói (VI)") },
                            onClick = { showMoreMenu = false; launchVietnameseVoice() }
                        )
                        if (backupManager != null) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.History, null, tint = g.accentCyan) },
                                text = { Text("Lịch sử phiên bản (Auto-Backup)") },
                                onClick = {
                                    showMoreMenu = false
                                    scope.launch {
                                        versionSnapshots = backupManager.listSnapshots(fileItem.id)
                                        showVersionHistory = true
                                    }
                                }
                            )
                        }
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.SaveAs, null, tint = g.accentIndigo) },
                            text = { Text("Lưu bản sao (.docx)") },
                            onClick = { showMoreMenu = false; showSaveAsDialog = true }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null, tint = Color(0xFFEF4444)) },
                            text = { Text("Xuất tài liệu ra PDF A4") },
                            onClick = { showMoreMenu = false; exportPdf() }
                        )
                    }
                }
            }

            // Main Paper Sheet Viewport (Takes 80%+ screen!)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (isLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = g.accentCyan)
                    }
                } else {
                    val paperBg = if (isDarkPaper) Color(0xFF0E1525) else Color(0xFFFFFFFF)
                    val defaultInk = if (isDarkPaper) Color(0xFFF1F5F9) else Color(0xFF111827)

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = if (isEditMode) 8.dp else 12.dp, vertical = 4.dp)
                            .shadow(elevation = 8.dp, shape = RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .background(paperBg)
                            .border(1.dp, if (isDarkPaper) g.glassBorderTop else Color(0xFFE2E8F0), RoundedCornerShape(16.dp)),
                        contentPadding = PaddingValues(
                            horizontal = if (isEditMode) 14.dp else 18.dp,
                            vertical = 16.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        itemsIndexed(blocks, key = { _, b -> b.id }) { idx, block ->
                            val isSelected = isEditMode && idx == selectedIdx
                            val topExtraPad = when {
                                idx == 0 -> 0.dp
                                block.type == DocBlockType.HEADING1 -> 10.dp
                                block.type == DocBlockType.HEADING2 || block.type == DocBlockType.TABLE -> 6.dp
                                else -> 0.dp
                            }
                            val numberedOrdinal = if (block.type == DocBlockType.NUMBERED) {
                                var c = 1
                                var k = idx - 1
                                while (k >= 0 && blocks[k].type == DocBlockType.NUMBERED) {
                                    c++; k--
                                }
                                c
                            } else 0

                            val highlightBg = if (block.highlightHex.length == 6) {
                                runCatching {
                                    Color(android.graphics.Color.parseColor("#${block.highlightHex}"))
                                        .copy(alpha = if (isDarkPaper) 0.35f else 0.72f)
                                }.getOrDefault(Color.Transparent)
                            } else Color.Transparent

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = topExtraPad)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected && highlightBg == Color.Transparent) g.accentCyan.copy(alpha = 0.08f) else highlightBg)
                                    .clickable {
                                        selectedIdx = idx
                                    }
                                    .padding(horizontal = if (isEditMode) 6.dp else 2.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                // Clean left-edge active indicator in Edit Mode (no boxy border clutter)
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(24.dp)
                                            .clip(CircleShape)
                                            .background(g.accentCyan)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }

                                Box(modifier = Modifier.weight(1f)) {
                                    when {
                                        block.type == DocBlockType.DIVIDER -> {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(vertical = 8.dp),
                                                thickness = 1.5.dp,
                                                color = if (isDarkPaper) Color(0xFF334155) else Color(0xFFCBD5E1)
                                            )
                                        }

                                        block.type == DocBlockType.IMAGE && block.imagePath.isNotBlank() -> {
                                            val imgBmp = remember(block.imagePath) {
                                                runCatching { BitmapFactory.decodeFile(block.imagePath) }.getOrNull()
                                            }
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                if (imgBmp != null) {
                                                    Image(
                                                        bitmap = imgBmp.asImageBitmap(),
                                                        contentDescription = block.text,
                                                        contentScale = ContentScale.FillWidth,
                                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                                    )
                                                }
                                                if (isEditMode) {
                                                    BasicTextField(
                                                        value = block.text,
                                                        onValueChange = { cap ->
                                                            selectedIdx = idx
                                                            blocks = blocks.mapIndexed { bi, b -> if (bi == idx) b.copy(text = cap) else b }
                                                            hasUnsaved = true
                                                        },
                                                        textStyle = TextStyle(color = g.textMuted, fontSize = 11.5.sp, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center),
                                                        cursorBrush = SolidColor(g.accentCyan),
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                } else if (block.text.isNotBlank()) {
                                                    Text(block.text, color = g.textMuted, fontSize = 12.sp, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                                                }
                                            }
                                        }

                                        block.type == DocBlockType.TABLE -> {
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                if (isSelected) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            "Bảng ${block.tableRows.size}×${block.tableRows.firstOrNull()?.size ?: 0}",
                                                            fontSize = 11.sp,
                                                            color = g.accentCyan,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        MiniTableBtn("+Hàng") {
                                                            val cols = (block.tableRows.firstOrNull()?.size ?: 3).coerceAtLeast(1)
                                                            commitBlocks(blocks.mapIndexed { bi, b -> if (bi == idx) b.copy(tableRows = b.tableRows + listOf(List(cols) { "" })) else b })
                                                        }
                                                        MiniTableBtn("-Hàng") {
                                                            if (block.tableRows.size > 1) commitBlocks(blocks.mapIndexed { bi, b -> if (bi == idx) b.copy(tableRows = b.tableRows.dropLast(1)) else b })
                                                        }
                                                        MiniTableBtn("+Cột") {
                                                            val nextRows = block.tableRows.mapIndexed { r, row -> row + if (r == 0) "Cột ${row.size + 1}" else "" }
                                                            commitBlocks(blocks.mapIndexed { bi, b -> if (bi == idx) b.copy(tableRows = nextRows) else b })
                                                        }
                                                        MiniTableBtn("-Cột") {
                                                            if ((block.tableRows.firstOrNull()?.size ?: 0) > 1) {
                                                                commitBlocks(blocks.mapIndexed { bi, b -> if (bi == idx) b.copy(tableRows = b.tableRows.map { it.dropLast(1) }) else b })
                                                            }
                                                        }
                                                    }
                                                }
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .border(1.dp, if (isDarkPaper) Color(0xFF334155) else Color(0xFFCBD5E1), RoundedCornerShape(8.dp))
                                                ) {
                                                    block.tableRows.forEachIndexed { rIdx, row ->
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .background(
                                                                    when {
                                                                        rIdx == 0 -> if (isDarkPaper) Color(0xFF1E293B) else Color(0xFFEFF6FF)
                                                                        rIdx % 2 == 1 -> Color.Transparent
                                                                        else -> if (isDarkPaper) Color(0xFF131D31) else Color(0xFFF8FAFC)
                                                                    }
                                                                )
                                                        ) {
                                                            row.forEachIndexed { cIdx, cellVal ->
                                                                val cellStyle = TextStyle(
                                                                    color = defaultInk,
                                                                    fontSize = (13f * zoomScale).sp,
                                                                    fontWeight = if (rIdx == 0) FontWeight.Bold else FontWeight.Normal
                                                                )
                                                                Box(
                                                                    modifier = Modifier
                                                                        .weight(1f)
                                                                        .border(0.5.dp, if (isDarkPaper) Color(0xFF334155) else Color(0xFFE2E8F0))
                                                                        .padding(horizontal = 8.dp, vertical = 7.dp)
                                                                ) {
                                                                    if (isEditMode) {
                                                                        BasicTextField(
                                                                            value = cellVal,
                                                                            onValueChange = { newVal ->
                                                                                selectedIdx = idx
                                                                                val newRows = block.tableRows.mapIndexed { ri, r ->
                                                                                    if (ri == rIdx) r.mapIndexed { ci, cv -> if (ci == cIdx) newVal else cv } else r
                                                                                }
                                                                                blocks = blocks.mapIndexed { bi, b -> if (bi == idx) b.copy(tableRows = newRows) else b }
                                                                                hasUnsaved = true
                                                                            },
                                                                            textStyle = cellStyle,
                                                                            cursorBrush = SolidColor(g.accentCyan),
                                                                            modifier = Modifier.fillMaxWidth()
                                                                        )
                                                                    } else {
                                                                        Text(cellVal, style = cellStyle)
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        else -> {
                                            val upperHex = block.colorHex.uppercase()
                                            val textColor = when {
                                                upperHex == "FFFFFF" || upperHex == "000000" || upperHex.length != 6 -> defaultInk
                                                isDarkPaper && upperHex in setOf("111827", "0F172A", "1E293B", "222222", "333333") -> defaultInk
                                                !isDarkPaper && upperHex in setOf("F8FAFC", "F1F5F9", "E2E8F0") -> defaultInk
                                                else -> runCatching { Color(android.graphics.Color.parseColor("#$upperHex")) }.getOrDefault(defaultInk)
                                            }
                                            val baseSp = when {
                                                block.fontSizeSp in 10..32 -> block.fontSizeSp.toFloat()
                                                block.type == DocBlockType.HEADING1 -> 22f
                                                block.type == DocBlockType.HEADING2 -> 17.5f
                                                else -> 15f
                                            }
                                            val resolvedSize = (baseSp * zoomScale).sp
                                            val textAlign = when (block.alignment) {
                                                DocAlignment.CENTER -> TextAlign.Center
                                                DocAlignment.RIGHT -> TextAlign.End
                                                DocAlignment.LEFT -> TextAlign.Start
                                            }
                                            val decoration = when {
                                                block.underline && block.strikethrough -> TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
                                                block.underline -> TextDecoration.Underline
                                                block.strikethrough -> TextDecoration.LineThrough
                                                else -> TextDecoration.None
                                            }
                                            val composedStyle = TextStyle(
                                                color = textColor,
                                                fontSize = resolvedSize,
                                                fontWeight = if (block.bold || block.type == DocBlockType.HEADING1 || block.type == DocBlockType.HEADING2) FontWeight.Bold else FontWeight.Normal,
                                                fontStyle = if (block.italic || block.type == DocBlockType.QUOTE) FontStyle.Italic else FontStyle.Normal,
                                                textDecoration = decoration,
                                                textAlign = textAlign,
                                                lineHeight = resolvedSize * 1.38f
                                            )

                                            Row(verticalAlignment = Alignment.Top) {
                                                if (block.type == DocBlockType.QUOTE) {
                                                    Box(
                                                        modifier = Modifier
                                                            .width(4.dp)
                                                            .height(22.dp)
                                                            .clip(CircleShape)
                                                            .background(g.accentCyan)
                                                    )
                                                    Spacer(Modifier.width(10.dp))
                                                } else if (block.type == DocBlockType.BULLET) {
                                                    Text("•  ", color = g.accentCyan, fontSize = resolvedSize, fontWeight = FontWeight.Bold)
                                                } else if (block.type == DocBlockType.NUMBERED) {
                                                    Text("$numberedOrdinal.  ", color = g.accentCyan, fontSize = resolvedSize, fontWeight = FontWeight.Bold)
                                                }

                                                if (isEditMode) {
                                                    Box(modifier = Modifier.fillMaxWidth()) {
                                                        if (block.text.isEmpty()) {
                                                            Text(
                                                                text = "Nhập nội dung đoạn này...",
                                                                style = composedStyle.copy(color = g.textMuted.copy(alpha = 0.55f))
                                                            )
                                                        }
                                                        BasicTextField(
                                                            value = block.text,
                                                            onValueChange = { txt ->
                                                                selectedIdx = idx
                                                                blocks = blocks.mapIndexed { bi, b -> if (bi == idx) b.copy(text = txt) else b }
                                                                hasUnsaved = true
                                                            },
                                                            textStyle = composedStyle,
                                                            cursorBrush = SolidColor(g.accentCyan),
                                                            modifier = Modifier.fillMaxWidth()
                                                        )
                                                    }
                                                } else {
                                                    Text(
                                                        text = block.text,
                                                        style = composedStyle,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Clean Floating Reader Zoom & Quick Tools Pill in View Mode
                    if (!isEditMode) {
                        GlassCard(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 12.dp),
                            cornerRadius = 24.dp,
                            strong = true
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(onClick = { zoomScale = (zoomScale - 0.12f).coerceAtLeast(0.75f) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.ZoomOut, contentDescription = "Thu nhỏ", tint = g.textPrimary, modifier = Modifier.size(18.dp))
                                }
                                Text("${(zoomScale * 100).toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = g.accentCyan)
                                IconButton(onClick = { zoomScale = (zoomScale + 0.12f).coerceAtMost(1.5f) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.ZoomIn, contentDescription = "Phóng to", tint = g.textPrimary, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                IconButton(onClick = { showOutlineDialog = true }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.Toc, contentDescription = "Mục lục", tint = g.textPrimary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { isDarkPaper = !isDarkPaper }, modifier = Modifier.size(32.dp)) {
                                    Icon(if (isDarkPaper) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, contentDescription = "Nền giấy", tint = g.textPrimary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = {
                                    if (ttsState.isSpeaking) OmniTtsController.stop() else OmniTtsController.speak(ctx, fullPlainText)
                                }, modifier = Modifier.size(32.dp)) {
                                    Icon(
                                        if (ttsState.isSpeaking) Icons.Rounded.StopCircle else Icons.Rounded.RecordVoiceOver,
                                        contentDescription = "Đọc TTS",
                                        tint = if (ttsState.isSpeaking) g.accentRose else g.accentEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Contextual Collapsible 3-Tab Ribbon (Only shown in Edit Mode!)
            AnimatedVisibility(visible = isEditMode) {
                val cur = blocks.getOrNull(selectedIdx)
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    cornerRadius = 18.dp,
                    strong = true
                ) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                        // Ribbon Header Tabs + Collapse Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Chữ", "Đoạn", "Chèn & Khối").forEachIndexed { idx, label ->
                                val active = activeRibbonTab == idx && ribbonExpanded
                                Text(
                                    text = label,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) g.accentCyan else g.textSecondary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) g.accentCyan.copy(alpha = 0.2f) else Color.Transparent)
                                        .clickable {
                                            activeRibbonTab = idx
                                            ribbonExpanded = true
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { ribbonExpanded = !ribbonExpanded }, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    if (ribbonExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                                    contentDescription = "Thu gọn thanh công cụ",
                                    tint = g.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        AnimatedVisibility(visible = ribbonExpanded) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(top = 4.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                when (activeRibbonTab) {
                                    0 -> { // Chữ
                                        ToolbarIcon(Icons.Rounded.FormatBold, cur?.bold == true) { updateSelected { it.copy(bold = !it.bold) } }
                                        ToolbarIcon(Icons.Rounded.FormatItalic, cur?.italic == true) { updateSelected { it.copy(italic = !it.italic) } }
                                        ToolbarIcon(Icons.Rounded.FormatUnderlined, cur?.underline == true) { updateSelected { it.copy(underline = !it.underline) } }
                                        ToolbarIcon(Icons.Rounded.FormatStrikethrough, cur?.strikethrough == true) { updateSelected { it.copy(strikethrough = !it.strikethrough) } }
                                        ToolbarIcon(Icons.Rounded.TextDecrease, false) {
                                            updateSelected {
                                                val base = if (it.fontSizeSp in 10..32) it.fontSizeSp else 15
                                                it.copy(fontSizeSp = (base - 2).coerceAtLeast(10))
                                            }
                                        }
                                        ToolbarIcon(Icons.Rounded.TextIncrease, false) {
                                            updateSelected {
                                                val base = if (it.fontSizeSp in 10..32) it.fontSizeSp else 15
                                                it.copy(fontSizeSp = (base + 2).coerceAtMost(32))
                                            }
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        listOf("FFFFFF", "2563EB", "EF4444", "059669", "D97706", "7C3AED").forEach { hex ->
                                            val c = if (hex == "FFFFFF") g.textPrimary else Color(android.graphics.Color.parseColor("#$hex"))
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(c)
                                                    .border(if (cur?.colorHex == hex) 2.dp else 1.dp, if (cur?.colorHex == hex) g.accentCyan else g.glassBorderTop, CircleShape)
                                                    .clickable { updateSelected { it.copy(colorHex = hex) } }
                                            )
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        listOf("", "FEF08A", "BAE6FD", "BBF7D0", "FECDD3").forEach { hi ->
                                            val c = if (hi.isEmpty()) Color.Transparent else Color(android.graphics.Color.parseColor("#$hi"))
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(c)
                                                    .border(if (cur?.highlightHex == hi) 2.dp else 1.dp, if (cur?.highlightHex == hi) g.accentCyan else g.textMuted, RoundedCornerShape(5.dp))
                                                    .clickable { updateSelected { it.copy(highlightHex = hi) } },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (hi.isEmpty()) Text("×", fontSize = 10.sp, color = g.textMuted)
                                            }
                                        }
                                    }

                                    1 -> { // Đoạn
                                        ToolbarIcon(Icons.Rounded.Title, cur?.type == DocBlockType.HEADING1 || cur?.type == DocBlockType.HEADING2) {
                                            updateSelected {
                                                val next = when (it.type) {
                                                    DocBlockType.PARAGRAPH -> DocBlockType.HEADING1
                                                    DocBlockType.HEADING1 -> DocBlockType.HEADING2
                                                    else -> DocBlockType.PARAGRAPH
                                                }
                                                it.copy(type = next, fontSizeSp = 0)
                                            }
                                        }
                                        ToolbarIcon(Icons.Rounded.FormatListBulleted, cur?.type == DocBlockType.BULLET) {
                                            updateSelected { it.copy(type = if (it.type == DocBlockType.BULLET) DocBlockType.PARAGRAPH else DocBlockType.BULLET) }
                                        }
                                        ToolbarIcon(Icons.Rounded.FormatListNumbered, cur?.type == DocBlockType.NUMBERED) {
                                            updateSelected { it.copy(type = if (it.type == DocBlockType.NUMBERED) DocBlockType.PARAGRAPH else DocBlockType.NUMBERED) }
                                        }
                                        ToolbarIcon(Icons.Rounded.FormatQuote, cur?.type == DocBlockType.QUOTE) {
                                            updateSelected { it.copy(type = if (it.type == DocBlockType.QUOTE) DocBlockType.PARAGRAPH else DocBlockType.QUOTE) }
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        ToolbarIcon(Icons.Rounded.FormatAlignLeft, cur?.alignment == DocAlignment.LEFT) { updateSelected { it.copy(alignment = DocAlignment.LEFT) } }
                                        ToolbarIcon(Icons.Rounded.FormatAlignCenter, cur?.alignment == DocAlignment.CENTER) { updateSelected { it.copy(alignment = DocAlignment.CENTER) } }
                                        ToolbarIcon(Icons.Rounded.FormatAlignRight, cur?.alignment == DocAlignment.RIGHT) { updateSelected { it.copy(alignment = DocAlignment.RIGHT) } }
                                    }

                                    else -> { // Chèn & Khối
                                        ToolbarIcon(Icons.Rounded.Add, false) {
                                            val insertAt = (selectedIdx + 1).coerceIn(0, blocks.size)
                                            commitBlocks(blocks.toMutableList().apply { add(insertAt, DocBlock(text = "")) })
                                            selectedIdx = insertAt
                                        }
                                        ToolbarIcon(Icons.Rounded.TableChart, false) {
                                            val insertAt = (selectedIdx + 1).coerceIn(0, blocks.size)
                                            val tbl = DocBlock(
                                                type = DocBlockType.TABLE,
                                                tableRows = listOf(listOf("Cột 1", "Cột 2", "Cột 3"), listOf("", "", ""), listOf("", "", ""))
                                            )
                                            commitBlocks(blocks.toMutableList().apply { add(insertAt, tbl) })
                                            selectedIdx = insertAt
                                        }
                                        ToolbarIcon(Icons.Rounded.Image, false) { imagePicker.launch(arrayOf("image/*")) }
                                        ToolbarIcon(Icons.Rounded.HorizontalRule, false) {
                                            val insertAt = (selectedIdx + 1).coerceIn(0, blocks.size)
                                            commitBlocks(blocks.toMutableList().apply { add(insertAt, DocBlock(type = DocBlockType.DIVIDER)) })
                                            selectedIdx = insertAt
                                        }
                                        ToolbarIcon(Icons.Rounded.ArrowUpward, false) {
                                            if (selectedIdx > 0 && selectedIdx in blocks.indices) {
                                                val next = blocks.toMutableList()
                                                val item = next.removeAt(selectedIdx)
                                                next.add(selectedIdx - 1, item)
                                                commitBlocks(next)
                                                selectedIdx--
                                            }
                                        }
                                        ToolbarIcon(Icons.Rounded.ArrowDownward, false) {
                                            if (selectedIdx in 0 until blocks.lastIndex) {
                                                val next = blocks.toMutableList()
                                                val item = next.removeAt(selectedIdx)
                                                next.add(selectedIdx + 1, item)
                                                commitBlocks(next)
                                                selectedIdx++
                                            }
                                        }
                                        ToolbarIcon(Icons.Rounded.ContentCopy, false) {
                                            if (selectedIdx in blocks.indices) {
                                                val dup = blocks[selectedIdx].copy(id = UUID.randomUUID().toString())
                                                commitBlocks(blocks.toMutableList().apply { add(selectedIdx + 1, dup) })
                                                selectedIdx++
                                            }
                                        }
                                        ToolbarIcon(Icons.Rounded.DeleteOutline, false) {
                                            if (blocks.size > 1 && selectedIdx in blocks.indices) {
                                                commitBlocks(blocks.toMutableList().apply { removeAt(selectedIdx) })
                                                selectedIdx = (selectedIdx - 1).coerceAtLeast(0)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialogs (Outline, Save As, Find/Replace, AI)
    if (showOutlineDialog) {
        val headings = blocks.mapIndexedNotNull { idx, b ->
            if (b.type == DocBlockType.HEADING1 || b.type == DocBlockType.HEADING2) idx to b else null
        }
        AlertDialog(
            onDismissRequest = { showOutlineDialog = false },
            title = { Text("Mục lục tự động (${headings.size})") },
            text = {
                if (headings.isEmpty()) {
                    Text("Tài liệu chưa có Tiêu đề 1 / Tiêu đề 2 nào.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(headings) { _, (blockIdx, hBlock) ->
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 12.dp,
                                onClick = {
                                    selectedIdx = blockIdx
                                    showOutlineDialog = false
                                    scope.launch { listState.animateScrollToItem(blockIdx) }
                                }
                            ) {
                                Text(
                                    text = (if (hBlock.type == DocBlockType.HEADING2) "    ↳ " else "") + hBlock.text.ifBlank { "(Tiêu đề trống)" },
                                    fontWeight = if (hBlock.type == DocBlockType.HEADING1) FontWeight.Bold else FontWeight.Medium,
                                    color = g.textPrimary,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showOutlineDialog = false }) { Text("Đóng") } }
        )
    }

    if (showSaveAsDialog) {
        AlertDialog(
            onDismissRequest = { showSaveAsDialog = false },
            title = { Text("Lưu bản sao (.docx)") },
            text = { OutlinedTextField(value = saveAsName, onValueChange = { saveAsName = it }, label = { Text("Tên tệp mới") }, singleLine = true) },
            confirmButton = {
                Button(enabled = saveAsName.isNotBlank(), onClick = {
                    val safe = saveAsName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
                    saveToFile(File(repo.getWorkspaceDir(), "$safe.docx"))
                    showSaveAsDialog = false
                }) { Text("Lưu mới") }
            },
            dismissButton = { TextButton(onClick = { showSaveAsDialog = false }) { Text("Hủy") } }
        )
    }

    if (showFindReplace) {
        AlertDialog(
            onDismissRequest = { showFindReplace = false },
            title = { Text("Tìm & Thay thế văn bản") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = findQuery, onValueChange = { findQuery = it }, label = { Text("Từ cần tìm") }, singleLine = true)
                    OutlinedTextField(value = replaceQuery, onValueChange = { replaceQuery = it }, label = { Text("Thay thế bằng") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(enabled = findQuery.isNotEmpty(), onClick = {
                    var count = 0
                    val next = blocks.map { b ->
                        if (b.text.contains(findQuery, ignoreCase = true)) {
                            count++
                            b.copy(text = b.text.replace(findQuery, replaceQuery, ignoreCase = true))
                        } else b
                    }
                    if (count > 0) commitBlocks(next)
                    onMessage("Đã thay thế trên $count đoạn văn bản")
                    showFindReplace = false
                }) { Text("Thay thế tất cả") }
            },
            dismissButton = { TextButton(onClick = { showFindReplace = false }) { Text("Đóng") } }
        )
    }

    if (showAiDialog) {
        AiDocumentAssistantDialog(
            aiEngine = aiEngine,
            documentText = blocks.joinToString("\n") { it.text },
            onDismiss = { showAiDialog = false },
            onAppendResult = { aiText ->
                commitBlocks(blocks + DocBlock(type = DocBlockType.PARAGRAPH, text = aiText))
                onMessage("Đã chèn nội dung từ Trợ lý AI")
            }
        )
    }

    if (showVersionHistory) {
        AlertDialog(
            onDismissRequest = { showVersionHistory = false },
            title = { Text("Lịch sử phiên bản tự động (${versionSnapshots.size})") },
            text = {
                if (versionSnapshots.isEmpty()) {
                    Text("Chưa có bản sao lưu tự động nào. Mỗi lần nhấn Lưu, OmniSuite Pro sẽ giữ lại tối đa 10 phiên bản gần nhất.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(versionSnapshots) { idx, snap ->
                            GlassCard(
                                cornerRadius = 12.dp,
                                onClick = {
                                    scope.launch {
                                        DocxEngine.load(snap.file).onSuccess { restored ->
                                            commitBlocks(restored.blocks)
                                            onMessage("Đã khôi phục phiên bản #${idx + 1} (${formatShortDate(snap.savedAtMs)})")
                                            showVersionHistory = false
                                        }.onFailure { err ->
                                            onMessage("Lỗi khôi phục: ${err.message}")
                                        }
                                    }
                                }
                            ) {
                                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Phiên bản #${versionSnapshots.size - idx}", fontWeight = FontWeight.Bold, color = g.textPrimary)
                                        Text("${formatShortDate(snap.savedAtMs)} • ${formatFileSize(snap.sizeBytes)}", fontSize = 12.sp, color = g.textMuted)
                                    }
                                    Text("Khôi phục", color = g.accentCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showVersionHistory = false }) { Text("Đóng") } }
        )
    }
}

@Composable
private fun MiniTableBtn(label: String, onClick: () -> Unit) {
    val g = LocalLiquidGlass.current
    Text(
        text = label,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = g.accentCyan,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(g.accentCyan.copy(alpha = 0.16f))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 3.dp)
    )
}

@Composable
private fun ToolbarIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit
) {
    val g = LocalLiquidGlass.current
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (active) g.accentCyan.copy(alpha = 0.25f) else Color.Transparent)
    ) {
        Icon(icon, contentDescription = null, tint = if (active) g.accentCyan else g.textPrimary, modifier = Modifier.size(19.dp))
    }
}
