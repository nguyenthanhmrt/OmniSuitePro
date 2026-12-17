package com.omnisuite.pro.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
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
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LightMode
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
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
import com.omnisuite.pro.data.FileRepository
import com.omnisuite.pro.model.OmniFileItem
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
    var isDarkPaper by remember { mutableStateOf(g.isDark) }
    var hasUnsaved by remember { mutableStateOf(false) }

    // Undo / Redo stacks (max 30 snapshots)
    val undoStack = remember { mutableStateListOf<List<DocBlock>>() }
    val redoStack = remember { mutableStateListOf<List<DocBlock>>() }

    var showFindReplace by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var showAiDialog by remember { mutableStateOf(false) }
    var showOutlineDialog by remember { mutableStateOf(false) }
    var showSaveAsDialog by remember { mutableStateOf(false) }
    var saveAsName by remember { mutableStateOf(fileItem.name.substringBeforeLast('.') + "_copy") }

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
        val next = blocks.mapIndexed { i, b -> if (i == selectedIdx) transform(b) else b }
        commitBlocks(next)
    }

    fun saveToFile(targetFile: File) {
        scope.launch {
            DocxEngine.save(targetFile, DocxDocumentModel(targetFile.nameWithoutExtension, blocks))
                .onSuccess {
                    workingFile = it
                    hasUnsaved = false
                    onMessage("Đã lưu ${it.name}")
                }
                .onFailure { onMessage("Lỗi lưu tệp: ${it.message}") }
        }
    }

    fun saveFile() {
        val target = workingFile ?: File(repo.getWorkspaceDir(), fileItem.name.substringBeforeLast('.') + ".docx")
        val saveTarget = if (target.extension.equals("docx", true)) target else File(repo.getWorkspaceDir(), "${target.nameWithoutExtension}.docx")
        saveToFile(saveTarget)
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
        ) {
            // Top Bar (Compact + Secondary action row)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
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
                    Text("$totalWords từ • ~${readMin}p đọc • ${blocks.size} khối", style = MaterialTheme.typography.labelMedium, color = g.textMuted)
                }
                IconButton(enabled = undoStack.isNotEmpty(), onClick = { performUndo() }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Undo, contentDescription = "Hoàn tác", tint = if (undoStack.isNotEmpty()) g.textPrimary else g.textMuted.copy(alpha = 0.4f), modifier = Modifier.size(20.dp))
                }
                IconButton(enabled = redoStack.isNotEmpty(), onClick = { performRedo() }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Redo, contentDescription = "Làm lại", tint = if (redoStack.isNotEmpty()) g.textPrimary else g.textMuted.copy(alpha = 0.4f), modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { saveFile() }, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Rounded.Save, contentDescription = "Lưu", tint = g.accentCyan)
                }
            }

            // Secondary Quick Tools Strip (TTS, AI, Outline, Find/Replace, Dark Paper, Save As, Export PDF)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DocQuickActionChip(
                    icon = if (ttsState.isSpeaking) Icons.Rounded.StopCircle else Icons.Rounded.RecordVoiceOver,
                    label = if (ttsState.isSpeaking) "Dừng đọc" else "Đọc TTS",
                    tint = if (ttsState.isSpeaking) g.accentRose else g.accentEmerald
                ) {
                    if (ttsState.isSpeaking) OmniTtsController.stop() else OmniTtsController.speak(ctx, fullPlainText)
                }
                DocQuickActionChip(Icons.Rounded.AutoAwesome, "Trợ lý AI", g.accentViolet) { showAiDialog = true }
                DocQuickActionChip(Icons.Rounded.Toc, "Mục lục", g.accentCyan) { showOutlineDialog = true }
                DocQuickActionChip(Icons.Rounded.FindReplace, "Tìm/Thay", g.accentAmber) { showFindReplace = true }
                DocQuickActionChip(if (isDarkPaper) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, if (isDarkPaper) "Giấy sáng" else "Giấy tối", g.textPrimary) {
                    isDarkPaper = !isDarkPaper
                }
                DocQuickActionChip(Icons.Rounded.SaveAs, "Lưu tên mới", g.accentIndigo) { showSaveAsDialog = true }
                DocQuickActionChip(Icons.Rounded.PictureAsPdf, "Xuất PDF", Color(0xFFEF4444)) { exportPdf() }
            }

            Spacer(Modifier.height(4.dp))

            // Document Canvas
            if (isLoading) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = g.accentCyan)
                }
            } else {
                val paperBg = if (isDarkPaper) Color(0xFF0C1222) else Color(0xFFFFFFFF)
                val defaultInk = if (isDarkPaper) Color(0xFFF1F5F9) else Color(0xFF0F172A)

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(paperBg)
                        .border(1.dp, g.glassBorderTop, RoundedCornerShape(20.dp)),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(blocks, key = { _, b -> b.id }) { idx, block ->
                        val isSelected = idx == selectedIdx
                        val borderColor = if (isSelected) g.accentCyan.copy(alpha = 0.7f) else Color.Transparent

                        // Compute automatic numbered list index
                        val numberedOrdinal = if (block.type == DocBlockType.NUMBERED) {
                            var c = 1
                            var k = idx - 1
                            while (k >= 0 && blocks[k].type == DocBlockType.NUMBERED) {
                                c++
                                k--
                            }
                            c
                        } else 0

                        val highlightBg = if (block.highlightHex.length == 6) {
                            runCatching { Color(android.graphics.Color.parseColor("#${block.highlightHex}")).copy(alpha = if (isDarkPaper) 0.35f else 0.75f) }
                                .getOrDefault(Color.Transparent)
                        } else Color.Transparent

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(highlightBg)
                                .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                                .clickable { selectedIdx = idx }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            when {
                                block.type == DocBlockType.DIVIDER -> {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        thickness = 1.5.dp,
                                        color = g.textMuted.copy(alpha = 0.5f)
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
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                            )
                                        }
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
                                    }
                                }

                                block.type == DocBlockType.TABLE -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "Bảng (${block.tableRows.size}×${block.tableRows.firstOrNull()?.size ?: 0})",
                                                fontSize = 11.sp,
                                                color = g.accentCyan,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (isSelected) {
                                                MiniTableBtn("+Hàng") {
                                                    val cols = (block.tableRows.firstOrNull()?.size ?: 3).coerceAtLeast(1)
                                                    val nextRows = block.tableRows + listOf(List(cols) { "" })
                                                    commitBlocks(blocks.mapIndexed { bi, b -> if (bi == idx) b.copy(tableRows = nextRows) else b })
                                                }
                                                MiniTableBtn("-Hàng") {
                                                    if (block.tableRows.size > 1) {
                                                        commitBlocks(blocks.mapIndexed { bi, b -> if (bi == idx) b.copy(tableRows = b.tableRows.dropLast(1)) else b })
                                                    }
                                                }
                                                MiniTableBtn("+Cột") {
                                                    val nextRows = block.tableRows.mapIndexed { r, row ->
                                                        row + if (r == 0) "Cột ${row.size + 1}" else ""
                                                    }
                                                    commitBlocks(blocks.mapIndexed { bi, b -> if (bi == idx) b.copy(tableRows = nextRows) else b })
                                                }
                                                MiniTableBtn("-Cột") {
                                                    if ((block.tableRows.firstOrNull()?.size ?: 0) > 1) {
                                                        val nextRows = block.tableRows.map { it.dropLast(1) }
                                                        commitBlocks(blocks.mapIndexed { bi, b -> if (bi == idx) b.copy(tableRows = nextRows) else b })
                                                    }
                                                }
                                            }
                                        }
                                        block.tableRows.forEachIndexed { rIdx, row ->
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                row.forEachIndexed { cIdx, cellVal ->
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
                                                        textStyle = TextStyle(
                                                            color = defaultInk,
                                                            fontSize = 13.sp,
                                                            fontWeight = if (rIdx == 0) FontWeight.Bold else FontWeight.Normal
                                                        ),
                                                        cursorBrush = SolidColor(g.accentCyan),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .border(1.dp, g.textMuted.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                                                            .background(if (rIdx == 0) g.accentCyan.copy(alpha = 0.14f) else Color.Transparent)
                                                            .padding(6.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                else -> {
                                    val textColor = if (block.colorHex == "FFFFFF" || block.colorHex.length != 6) {
                                        defaultInk
                                    } else {
                                        runCatching { Color(android.graphics.Color.parseColor("#${block.colorHex}")) }.getOrDefault(defaultInk)
                                    }
                                    val resolvedSize = when {
                                        block.fontSizeSp in 10..32 -> block.fontSizeSp.sp
                                        block.type == DocBlockType.HEADING1 -> 22.sp
                                        block.type == DocBlockType.HEADING2 -> 17.5.sp
                                        block.type == DocBlockType.QUOTE -> 15.sp
                                        else -> 15.sp
                                    }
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

                                    Row(verticalAlignment = Alignment.Top) {
                                        if (block.type == DocBlockType.QUOTE) {
                                            Box(
                                                modifier = Modifier
                                                    .width(4.dp)
                                                    .height(26.dp)
                                                    .clip(CircleShape)
                                                    .background(g.accentCyan)
                                            )
                                            Spacer(Modifier.width(10.dp))
                                        } else if (block.type == DocBlockType.BULLET) {
                                            Text("•  ", color = g.accentCyan, fontSize = resolvedSize, fontWeight = FontWeight.Bold)
                                        } else if (block.type == DocBlockType.NUMBERED) {
                                            Text("$numberedOrdinal.  ", color = g.accentCyan, fontSize = resolvedSize, fontWeight = FontWeight.Bold)
                                        }

                                        BasicTextField(
                                            value = block.text,
                                            onValueChange = { txt ->
                                                selectedIdx = idx
                                                blocks = blocks.mapIndexed { bi, b -> if (bi == idx) b.copy(text = txt) else b }
                                                hasUnsaved = true
                                            },
                                            textStyle = TextStyle(
                                                color = textColor,
                                                fontSize = resolvedSize,
                                                fontWeight = if (block.bold || block.type == DocBlockType.HEADING1 || block.type == DocBlockType.HEADING2) FontWeight.Bold else FontWeight.Normal,
                                                fontStyle = if (block.italic || block.type == DocBlockType.QUOTE) FontStyle.Italic else FontStyle.Normal,
                                                textDecoration = decoration,
                                                textAlign = textAlign,
                                                lineHeight = resolvedSize * 1.45f
                                            ),
                                            cursorBrush = SolidColor(g.accentCyan),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Pro 2-Row Liquid Glass Formatting Toolbar
            val cur = blocks.getOrNull(selectedIdx)
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                cornerRadius = 18.dp,
                strong = true
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    // Row 1: Typography, Lists, Quote, Divider, Alignment
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        ToolbarIcon(Icons.Rounded.FormatBold, cur?.bold == true) {
                            updateSelected { it.copy(bold = !it.bold) }
                        }
                        ToolbarIcon(Icons.Rounded.FormatItalic, cur?.italic == true) {
                            updateSelected { it.copy(italic = !it.italic) }
                        }
                        ToolbarIcon(Icons.Rounded.FormatUnderlined, cur?.underline == true) {
                            updateSelected { it.copy(underline = !it.underline) }
                        }
                        ToolbarIcon(Icons.Rounded.FormatStrikethrough, cur?.strikethrough == true) {
                            updateSelected { it.copy(strikethrough = !it.strikethrough) }
                        }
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
                        ToolbarIcon(Icons.Rounded.FormatAlignLeft, cur?.alignment == DocAlignment.LEFT) {
                            updateSelected { it.copy(alignment = DocAlignment.LEFT) }
                        }
                        ToolbarIcon(Icons.Rounded.FormatAlignCenter, cur?.alignment == DocAlignment.CENTER) {
                            updateSelected { it.copy(alignment = DocAlignment.CENTER) }
                        }
                        ToolbarIcon(Icons.Rounded.FormatAlignRight, cur?.alignment == DocAlignment.RIGHT) {
                            updateSelected { it.copy(alignment = DocAlignment.RIGHT) }
                        }
                    }

                    // Row 2: Text Colors, Highlights, Block Reorder/Duplicate, Insert Paragraph/Divider/Image/Table/Delete
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text("Chữ:", fontSize = 10.sp, color = g.textMuted)
                        listOf("FFFFFF", "38BDF8", "EF4444", "10B981", "F59E0B", "A855F7").forEach { hex ->
                            val c = if (hex == "FFFFFF") g.textPrimary else Color(android.graphics.Color.parseColor("#$hex"))
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(if (cur?.colorHex == hex) 2.dp else 1.dp, if (cur?.colorHex == hex) g.accentCyan else g.glassBorderTop, CircleShape)
                                    .clickable { updateSelected { it.copy(colorHex = hex) } }
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text("Nền:", fontSize = 10.sp, color = g.textMuted)
                        listOf("", "FEF08A", "BAE6FD", "BBF7D0", "FECDD3").forEach { hi ->
                            val c = if (hi.isEmpty()) Color.Transparent else Color(android.graphics.Color.parseColor("#$hi"))
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(c)
                                    .border(if (cur?.highlightHex == hi) 2.dp else 1.dp, if (cur?.highlightHex == hi) g.accentCyan else g.textMuted, RoundedCornerShape(5.dp))
                                    .clickable { updateSelected { it.copy(highlightHex = hi) } },
                                contentAlignment = Alignment.Center
                            ) {
                                if (hi.isEmpty()) Text("×", fontSize = 10.sp, color = g.textMuted)
                            }
                        }

                        Spacer(Modifier.width(4.dp))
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
                                val next = blocks.toMutableList().apply { add(selectedIdx + 1, dup) }
                                commitBlocks(next)
                                selectedIdx++
                            }
                        }
                        ToolbarIcon(Icons.Rounded.Add, false) {
                            val insertAt = (selectedIdx + 1).coerceIn(0, blocks.size)
                            val next = blocks.toMutableList().apply { add(insertAt, DocBlock(text = "")) }
                            commitBlocks(next)
                            selectedIdx = insertAt
                        }
                        ToolbarIcon(Icons.Rounded.HorizontalRule, false) {
                            val insertAt = (selectedIdx + 1).coerceIn(0, blocks.size)
                            val next = blocks.toMutableList().apply { add(insertAt, DocBlock(type = DocBlockType.DIVIDER)) }
                            commitBlocks(next)
                            selectedIdx = insertAt
                        }
                        ToolbarIcon(Icons.Rounded.Image, false) {
                            imagePicker.launch(arrayOf("image/*"))
                        }
                        ToolbarIcon(Icons.Rounded.TableChart, false) {
                            val insertAt = (selectedIdx + 1).coerceIn(0, blocks.size)
                            val tbl = DocBlock(
                                type = DocBlockType.TABLE,
                                tableRows = listOf(
                                    listOf("Cột 1", "Cột 2", "Cột 3"),
                                    listOf("Dữ liệu 1", "Dữ liệu 2", "Dữ liệu 3"),
                                    listOf("", "", "")
                                )
                            )
                            val next = blocks.toMutableList().apply { add(insertAt, tbl) }
                            commitBlocks(next)
                            selectedIdx = insertAt
                        }
                        ToolbarIcon(Icons.Rounded.DeleteOutline, false) {
                            if (blocks.size > 1 && selectedIdx in blocks.indices) {
                                val next = blocks.toMutableList().apply { removeAt(selectedIdx) }
                                commitBlocks(next)
                                selectedIdx = (selectedIdx - 1).coerceAtLeast(0)
                            }
                        }
                    }
                }
            }
        }
    }

    // Document Outline Dialog (Mục lục tự động)
    if (showOutlineDialog) {
        val headings = blocks.mapIndexedNotNull { idx, b ->
            if (b.type == DocBlockType.HEADING1 || b.type == DocBlockType.HEADING2) idx to b else null
        }
        AlertDialog(
            onDismissRequest = { showOutlineDialog = false },
            title = { Text("Mục lục tự động (${headings.size})") },
            text = {
                if (headings.isEmpty()) {
                    Text("Tài liệu chưa có Tiêu đề 1 / Tiêu đề 2 nào. Hãy bấm nút T để tạo tiêu đề.")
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

    // Save As Dialog
    if (showSaveAsDialog) {
        AlertDialog(
            onDismissRequest = { showSaveAsDialog = false },
            title = { Text("Lưu bản sao (.docx)") },
            text = {
                OutlinedTextField(
                    value = saveAsName,
                    onValueChange = { saveAsName = it },
                    label = { Text("Tên tệp mới") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(enabled = saveAsName.isNotBlank(), onClick = {
                    val safe = saveAsName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
                    val target = File(repo.getWorkspaceDir(), "$safe.docx")
                    saveToFile(target)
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
}

@Composable
private fun DocQuickActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    val g = LocalLiquidGlass.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(g.glassSurface)
            .border(1.dp, g.glassBorderBottom, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 11.5.sp, color = g.textPrimary)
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
