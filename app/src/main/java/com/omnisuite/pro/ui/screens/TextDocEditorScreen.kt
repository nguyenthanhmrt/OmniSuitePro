package com.omnisuite.pro.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SaveAs
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnisuite.pro.ai.AiAssistantEngine
import com.omnisuite.pro.ai.OmniTtsController
import com.omnisuite.pro.data.FileRepository
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.office.DocBlock
import com.omnisuite.pro.office.DocBlockType
import com.omnisuite.pro.office.DocxDocumentModel
import com.omnisuite.pro.office.DocxEngine
import com.omnisuite.pro.ui.components.AiDocumentAssistantDialog
import com.omnisuite.pro.ui.theme.LiquidGlassBackdrop
import com.omnisuite.pro.ui.theme.LocalLiquidGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun TextDocEditorScreen(
    fileItem: OmniFileItem,
    repo: FileRepository,
    aiEngine: AiAssistantEngine,
    onClose: () -> Unit,
    onMessage: (String) -> Unit
) {
    val g = LocalLiquidGlass.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val ttsState by OmniTtsController.state.collectAsState()

    var workingFile by remember { mutableStateOf<File?>(null) }
    var text by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var previewMarkdown by remember { mutableStateOf(fileItem.extension in setOf("md", "markdown")) }
    var monospace by remember { mutableStateOf(fileItem.extension in setOf("json", "xml", "kt", "java", "py", "js", "css", "html", "yaml", "yml")) }
    var hasUnsaved by remember { mutableStateOf(false) }

    val undoStack = remember { mutableStateListOf<String>() }
    val redoStack = remember { mutableStateListOf<String>() }

    var showMoreMenu by remember { mutableStateOf(false) }
    var showFindReplace by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var showAiDialog by remember { mutableStateOf(false) }
    var showSaveAsDialog by remember { mutableStateOf(false) }
    var saveAsName by remember { mutableStateOf(fileItem.name.substringBeforeLast('.') + "_copy") }

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
            if (!spoken.isNullOrBlank()) {
                previewMarkdown = false
                undoStack.add(text)
                if (undoStack.size > 30) undoStack.removeAt(0)
                redoStack.clear()
                text = if (text.isBlank()) spoken else "$text\n$spoken"
                hasUnsaved = true
                onMessage("Đã nhập giọng nói vào văn bản")
            }
        }
    }

    fun launchVoice() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Đọc nội dung tiếng Việt...")
        }
        runCatching { voiceLauncher.launch(intent) }
            .onFailure { onMessage("Thiết bị chưa cài dịch vụ giọng nói Google") }
    }

    fun commitText(next: String, forceRecord: Boolean = false) {
        if (forceRecord || (undoStack.lastOrNull() != text && kotlin.math.abs(next.length - text.length) >= 4)) {
            undoStack.add(text)
            if (undoStack.size > 30) undoStack.removeAt(0)
            redoStack.clear()
        }
        text = next
        hasUnsaved = true
    }

    DisposableEffect(Unit) {
        onDispose { OmniTtsController.stop() }
    }

    LaunchedEffect(fileItem.id) {
        isLoading = true
        val local = repo.ensureLocalFile(fileItem)
        workingFile = local
        if (local != null) {
            text = withContext(Dispatchers.IO) {
                runCatching { local.readText(Charsets.UTF_8) }.getOrDefault("")
            }
        }
        isLoading = false
    }

    fun saveToFile(target: File, syncOriginal: Boolean = false) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                target.parentFile?.mkdirs()
                target.writeText(text, Charsets.UTF_8)
                target
            }.onSuccess { saved ->
                val msg = if (syncOriginal) repo.syncSavedFileBack(fileItem, saved) else "Đã lưu ${saved.name}"
                withContext(Dispatchers.Main) {
                    workingFile = saved
                    hasUnsaved = false
                    onMessage(msg)
                }
            }.onFailure { err ->
                withContext(Dispatchers.Main) { onMessage("Lỗi lưu tệp: ${err.message}") }
            }
        }
    }

    fun exportPdf() {
        scope.launch {
            val blocks = text.lines().mapNotNull { line ->
                val trimmed = line.trim()
                when {
                    trimmed.isEmpty() -> null
                    trimmed.startsWith("# ") -> DocBlock(type = DocBlockType.HEADING1, text = trimmed.drop(2), bold = true)
                    trimmed.startsWith("## ") -> DocBlock(type = DocBlockType.HEADING2, text = trimmed.drop(3), bold = true)
                    trimmed.startsWith("- ") || trimmed.startsWith("* ") -> DocBlock(type = DocBlockType.BULLET, text = trimmed.drop(2))
                    else -> DocBlock(type = DocBlockType.PARAGRAPH, text = line)
                }
            }.ifEmpty { listOf(DocBlock(text = text)) }
            val outPdf = File(repo.getWorkspaceDir(), "${fileItem.name.substringBeforeLast('.')}_text.pdf")
            DocxEngine.exportToPdf(DocxDocumentModel(fileItem.name.substringBeforeLast('.'), blocks), outPdf)
                .onSuccess { onMessage("Đã xuất PDF: ${it.name}") }
                .onFailure { onMessage("Lỗi xuất PDF: ${it.message}") }
        }
    }

    val wordCount = remember(text) { text.trim().split(Regex("\\s+")).count { it.isNotEmpty() } }
    val lineCount = remember(text) { text.lines().size }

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
                            Key.S -> {
                                val target = workingFile ?: File(repo.getWorkspaceDir(), fileItem.name)
                                saveToFile(target, syncOriginal = true)
                                true
                            }
                            Key.Z -> {
                                if (undoStack.isNotEmpty()) {
                                    redoStack.add(text)
                                    text = undoStack.removeAt(undoStack.lastIndex)
                                    hasUnsaved = true
                                }
                                true
                            }
                            Key.Y -> {
                                if (redoStack.isNotEmpty()) {
                                    undoStack.add(text)
                                    text = redoStack.removeAt(redoStack.lastIndex)
                                    hasUnsaved = true
                                }
                                true
                            }
                            Key.F -> { showFindReplace = true; true }
                            else -> false
                        }
                    } else false
                }
        ) {
            // 1 Clean Unified Top Bar
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Quay lại", tint = g.textPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        fileItem.name + if (hasUnsaved) " *" else "",
                        style = MaterialTheme.typography.titleMedium,
                        color = g.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text("$wordCount từ • $lineCount dòng", style = MaterialTheme.typography.labelMedium, color = g.textMuted)
                }
                if (!previewMarkdown) {
                    IconButton(onClick = { launchVoice() }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Mic, contentDescription = "Nhập giọng nói", tint = g.accentViolet, modifier = Modifier.size(19.dp))
                    }
                    IconButton(enabled = undoStack.isNotEmpty(), onClick = {
                        redoStack.add(text)
                        text = undoStack.removeAt(undoStack.lastIndex)
                        hasUnsaved = true
                    }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Undo, contentDescription = "Hoàn tác", tint = if (undoStack.isNotEmpty()) g.textPrimary else g.textMuted.copy(alpha = 0.35f), modifier = Modifier.size(19.dp))
                    }
                    IconButton(enabled = redoStack.isNotEmpty(), onClick = {
                        undoStack.add(text)
                        text = redoStack.removeAt(redoStack.lastIndex)
                        hasUnsaved = true
                    }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Redo, contentDescription = "Làm lại", tint = if (redoStack.isNotEmpty()) g.textPrimary else g.textMuted.copy(alpha = 0.35f), modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = {
                        val target = workingFile ?: File(repo.getWorkspaceDir(), fileItem.name)
                        saveToFile(target, syncOriginal = true)
                    }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Save, contentDescription = "Lưu", tint = g.accentCyan, modifier = Modifier.size(20.dp))
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (previewMarkdown) g.accentCyan.copy(alpha = 0.22f) else g.accentViolet.copy(alpha = 0.22f))
                        .border(1.dp, if (previewMarkdown) g.accentCyan else g.accentViolet, RoundedCornerShape(14.dp))
                        .clickable { previewMarkdown = !previewMarkdown }
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(if (previewMarkdown) Icons.Rounded.Edit else Icons.Rounded.Preview, null, tint = if (previewMarkdown) g.accentCyan else g.accentViolet, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (previewMarkdown) "Sửa" else "Xem", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (previewMarkdown) g.accentCyan else g.accentViolet)
                }
                Box {
                    IconButton(onClick = { showMoreMenu = true }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Thêm", tint = g.textPrimary)
                    }
                    DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(if (ttsState.isSpeaking) Icons.Rounded.StopCircle else Icons.Rounded.RecordVoiceOver, null, tint = g.accentEmerald) },
                            text = { Text(if (ttsState.isSpeaking) "Dừng đọc TTS" else "Đọc to văn bản (TTS)") },
                            onClick = {
                                showMoreMenu = false
                                if (ttsState.isSpeaking) OmniTtsController.stop() else OmniTtsController.speak(ctx, text)
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, tint = g.accentViolet) },
                            text = { Text("Trợ lý AI (Tóm tắt / Dịch / Sửa)") },
                            onClick = { showMoreMenu = false; showAiDialog = true }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Mic, null, tint = g.accentViolet) },
                            text = { Text("Nhập bằng Giọng nói (VI)") },
                            onClick = { showMoreMenu = false; launchVoice() }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.FindReplace, null, tint = g.accentAmber) },
                            text = { Text("Tìm & Thay thế") },
                            onClick = { showMoreMenu = false; showFindReplace = true }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Code, null, tint = g.accentCyan) },
                            text = { Text(if (monospace) "Chuyển font Văn bản" else "Chuyển font Code Monospace") },
                            onClick = { showMoreMenu = false; monospace = !monospace }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.SaveAs, null, tint = g.accentIndigo) },
                            text = { Text("Lưu bản sao tên mới") },
                            onClick = { showMoreMenu = false; showSaveAsDialog = true }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null, tint = Color(0xFFEF4444)) },
                            text = { Text("Xuất ra PDF A4") },
                            onClick = { showMoreMenu = false; exportPdf() }
                        )
                    }
                }
            }

            if (isLoading) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = g.accentViolet)
                }
            } else if (previewMarkdown) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(g.glassSurfaceStrong)
                        .border(1.dp, g.glassBorderTop, RoundedCornerShape(18.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    text.lines().forEach { line ->
                        val t = line.trim()
                        when {
                            t.isEmpty() -> Spacer(Modifier.height(4.dp))
                            t.startsWith("# ") -> Text(t.drop(2), fontSize = 21.sp, fontWeight = FontWeight.Bold, color = g.accentCyan)
                            t.startsWith("## ") -> Text(t.drop(3), fontSize = 17.5.sp, fontWeight = FontWeight.Bold, color = g.textPrimary)
                            t.startsWith("### ") -> Text(t.drop(4), fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = g.textPrimary)
                            t.startsWith("- ") || t.startsWith("* ") -> Text("•  ${t.drop(2)}", fontSize = 14.5.sp, color = g.textSecondary)
                            t.startsWith("```") -> Unit
                            else -> Text(line, fontSize = 14.5.sp, color = g.textPrimary, lineHeight = 21.sp)
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(g.glassSurfaceStrong)
                        .border(1.dp, g.glassBorderTop, RoundedCornerShape(18.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp)
                ) {
                    if (text.isEmpty()) {
                        Text("Bắt đầu nhập văn bản hoặc Markdown...", color = g.textMuted.copy(alpha = 0.6f), fontSize = 14.5.sp)
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = { commitText(it) },
                        textStyle = TextStyle(
                            color = g.textPrimary,
                            fontSize = if (monospace) 13.5.sp else 15.sp,
                            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                            lineHeight = 22.sp
                        ),
                        cursorBrush = SolidColor(g.accentCyan),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showSaveAsDialog) {
        AlertDialog(
            onDismissRequest = { showSaveAsDialog = false },
            title = { Text("Lưu bản sao") },
            text = { OutlinedTextField(value = saveAsName, onValueChange = { saveAsName = it }, label = { Text("Tên tệp mới") }, singleLine = true) },
            confirmButton = {
                Button(enabled = saveAsName.isNotBlank(), onClick = {
                    val safe = saveAsName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
                    val ext = fileItem.extension.ifBlank { "txt" }
                    saveToFile(File(repo.getWorkspaceDir(), "$safe.$ext"), syncOriginal = false)
                    showSaveAsDialog = false
                }) { Text("Lưu mới") }
            },
            dismissButton = { TextButton(onClick = { showSaveAsDialog = false }) { Text("Hủy") } }
        )
    }

    if (showFindReplace) {
        AlertDialog(
            onDismissRequest = { showFindReplace = false },
            title = { Text("Tìm & Thay thế") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = findQuery, onValueChange = { findQuery = it }, label = { Text("Tìm chuỗi") }, singleLine = true)
                    OutlinedTextField(value = replaceQuery, onValueChange = { replaceQuery = it }, label = { Text("Thay bằng") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(enabled = findQuery.isNotEmpty(), onClick = {
                    commitText(text.replace(findQuery, replaceQuery, ignoreCase = true), forceRecord = true)
                    showFindReplace = false
                    onMessage("Đã thay thế văn bản")
                }) { Text("Thay thế") }
            },
            dismissButton = { TextButton(onClick = { showFindReplace = false }) { Text("Đóng") } }
        )
    }

    if (showAiDialog) {
        AiDocumentAssistantDialog(
            aiEngine = aiEngine,
            documentText = text,
            onDismiss = { showAiDialog = false },
            onAppendResult = { aiText ->
                commitText(if (text.isBlank()) aiText else "$text\n\n$aiText", forceRecord = true)
                onMessage("Đã chèn phản hồi từ AI")
            }
        )
    }
}
