package com.omnisuite.pro.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
    var previewMarkdown by remember { mutableStateOf(false) }
    var monospace by remember { mutableStateOf(fileItem.extension in setOf("json", "xml", "kt", "java", "py", "js", "css", "html", "yaml", "yml")) }
    var hasUnsaved by remember { mutableStateOf(false) }
    var showFindReplace by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var showAiDialog by remember { mutableStateOf(false) }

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

    fun saveText() {
        val target = workingFile ?: File(repo.getWorkspaceDir(), fileItem.name)
        scope.launch(Dispatchers.IO) {
            runCatching {
                target.writeText(text, Charsets.UTF_8)
            }.onSuccess {
                withContext(Dispatchers.Main) {
                    hasUnsaved = false
                    onMessage("Đã lưu ${target.name}")
                }
            }.onFailure { err ->
                withContext(Dispatchers.Main) { onMessage("Lỗi lưu tệp: ${err.message}") }
            }
        }
    }

    fun exportPdf() {
        scope.launch {
            val blocks = text.lines().map { line ->
                when {
                    line.startsWith("# ") -> DocBlock(type = DocBlockType.HEADING1, text = line.drop(2), bold = true)
                    line.startsWith("## ") -> DocBlock(type = DocBlockType.HEADING2, text = line.drop(3), bold = true)
                    line.startsWith("- ") || line.startsWith("* ") -> DocBlock(type = DocBlockType.BULLET, text = line.drop(2))
                    else -> DocBlock(type = DocBlockType.PARAGRAPH, text = line)
                }
            }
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
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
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
                    Text("$wordCount từ • $lineCount dòng • ${text.length} ký tự", style = MaterialTheme.typography.labelMedium, color = g.textMuted)
                }
                IconButton(onClick = {
                    if (ttsState.isSpeaking) OmniTtsController.stop() else OmniTtsController.speak(ctx, text)
                }) {
                    Icon(
                        imageVector = if (ttsState.isSpeaking) Icons.Rounded.StopCircle else Icons.Rounded.RecordVoiceOver,
                        contentDescription = "Đọc to TTS",
                        tint = if (ttsState.isSpeaking) g.accentRose else g.accentEmerald
                    )
                }
                IconButton(onClick = { showAiDialog = true }) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = "Trợ lý AI", tint = g.accentViolet)
                }
                IconButton(onClick = { showFindReplace = true }) {
                    Icon(Icons.Rounded.FindReplace, contentDescription = "Tìm & Thay thế", tint = g.textPrimary)
                }
                IconButton(onClick = { monospace = !monospace }) {
                    Icon(Icons.Rounded.Code, contentDescription = "Font Code", tint = if (monospace) g.accentCyan else g.textSecondary)
                }
                IconButton(onClick = { previewMarkdown = !previewMarkdown }) {
                    Icon(Icons.Rounded.Preview, contentDescription = "Xem Markdown", tint = if (previewMarkdown) g.accentViolet else g.textSecondary)
                }
                IconButton(onClick = { exportPdf() }) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Xuất PDF", tint = Color(0xFFEF4444))
                }
                IconButton(onClick = { saveText() }) {
                    Icon(Icons.Rounded.Save, contentDescription = "Lưu", tint = g.accentCyan)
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
                        .padding(12.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(g.glassSurfaceStrong)
                        .border(1.dp, g.glassBorderTop, RoundedCornerShape(18.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    text.lines().forEach { line ->
                        when {
                            line.startsWith("# ") -> Text(line.drop(2), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = g.accentCyan)
                            line.startsWith("## ") -> Text(line.drop(3), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = g.textPrimary)
                            line.startsWith("### ") -> Text(line.drop(4), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = g.textPrimary)
                            line.startsWith("- ") || line.startsWith("* ") -> Text("•  ${line.drop(2)}", fontSize = 14.5.sp, color = g.textSecondary)
                            line.startsWith("```") -> Spacer(Modifier.height(2.dp))
                            else -> Text(line, fontSize = 14.5.sp, color = g.textPrimary, lineHeight = 22.sp)
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(12.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(g.glassSurfaceStrong)
                        .border(1.dp, g.glassBorderTop, RoundedCornerShape(18.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp)
                ) {
                    BasicTextField(
                        value = text,
                        onValueChange = {
                            text = it
                            hasUnsaved = true
                        },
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
                    text = text.replace(findQuery, replaceQuery, ignoreCase = true)
                    hasUnsaved = true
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
                text = if (text.isBlank()) aiText else "$text\n\n$aiText"
                hasUnsaved = true
                onMessage("Đã chèn phản hồi từ AI")
            }
        )
    }
}
