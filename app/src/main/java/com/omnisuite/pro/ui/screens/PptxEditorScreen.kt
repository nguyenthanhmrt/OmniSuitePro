package com.omnisuite.pro.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnisuite.pro.data.FileRepository
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.office.PptxEngine
import com.omnisuite.pro.office.PresentationModel
import com.omnisuite.pro.office.SlideItem
import com.omnisuite.pro.office.SlideTheme
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LiquidGlassBackdrop
import com.omnisuite.pro.ui.theme.LocalLiquidGlass
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun PptxEditorScreen(
    fileItem: OmniFileItem,
    repo: FileRepository,
    onClose: () -> Unit,
    onMessage: (String) -> Unit
) {
    val g = LocalLiquidGlass.current
    val scope = rememberCoroutineScope()
    var workingFile by remember { mutableStateOf<File?>(null) }
    var slides by remember { mutableStateOf<List<SlideItem>>(emptyList()) }
    var currentIdx by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var isPresenting by remember { mutableStateOf(false) }
    var hasUnsaved by remember { mutableStateOf(false) }

    LaunchedEffect(fileItem.id) {
        isLoading = true
        val local = repo.ensureLocalFile(fileItem)
        workingFile = local
        if (local != null) {
            PptxEngine.load(local).onSuccess { pres ->
                slides = pres.slides
            }.onFailure {
                onMessage("Không thể đọc PPTX: ${it.message}")
                slides = PptxEngine.createDefaultTemplate(fileItem.name.substringBeforeLast('.')).slides
            }
        }
        isLoading = false
    }

    fun updateCurrent(transform: (SlideItem) -> SlideItem) {
        if (currentIdx !in slides.indices) return
        slides = slides.mapIndexed { idx, s -> if (idx == currentIdx) transform(s) else s }
        hasUnsaved = true
    }

    fun savePptx() {
        val base = workingFile ?: File(repo.getWorkspaceDir(), "${fileItem.name.substringBeforeLast('.')}.pptx")
        val target = if (base.extension.equals("pptx", true)) base else File(repo.getWorkspaceDir(), "${base.nameWithoutExtension}.pptx")
        scope.launch {
            PptxEngine.save(target, PresentationModel(fileItem.name.substringBeforeLast('.'), slides))
                .onSuccess {
                    workingFile = it
                    hasUnsaved = false
                    onMessage("Đã lưu ${it.name}")
                }
                .onFailure { onMessage("Lỗi lưu PPTX: ${it.message}") }
        }
    }

    fun exportPdf() {
        scope.launch {
            val outPdf = File(repo.getWorkspaceDir(), "${fileItem.name.substringBeforeLast('.')}_slides.pdf")
            PptxEngine.exportToPdf(PresentationModel(fileItem.name.substringBeforeLast('.'), slides), outPdf)
                .onSuccess { onMessage("Đã xuất PDF 16:9: ${it.name}") }
                .onFailure { onMessage("Lỗi xuất PDF: ${it.message}") }
        }
    }

    val currentSlide = slides.getOrNull(currentIdx)

    if (isPresenting && currentSlide != null) {
        // Fullscreen Presentation Mode
        val topC = Color(android.graphics.Color.parseColor(currentSlide.theme.bgTopHex))
        val botC = Color(android.graphics.Color.parseColor(currentSlide.theme.bgBottomHex))
        val titleC = Color(android.graphics.Color.parseColor(currentSlide.theme.titleHex))
        val bodyC = Color(android.graphics.Color.parseColor(currentSlide.theme.bodyHex))
        val accentC = Color(android.graphics.Color.parseColor(currentSlide.theme.accentHex))

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(topC, botC)))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                Box(modifier = Modifier.width(64.dp).height(5.dp).clip(RoundedCornerShape(4.dp)).background(accentC))
                Spacer(Modifier.height(16.dp))
                Text(currentSlide.title, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = titleC, lineHeight = 38.sp)
                Spacer(Modifier.height(20.dp))
                currentSlide.bodyLines.forEach { line ->
                    Text("•  $line", fontSize = 18.sp, color = bodyC, lineHeight = 28.sp, modifier = Modifier.padding(vertical = 4.dp))
                }
            }

            IconButton(
                onClick = { isPresenting = false },
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Thoát trình chiếu", tint = titleC)
            }

            Row(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(enabled = currentIdx > 0, onClick = { currentIdx-- }) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Trước", tint = titleC, modifier = Modifier.size(34.dp))
                }
                Text("Slide ${currentIdx + 1} / ${slides.size}", color = bodyC, fontWeight = FontWeight.SemiBold)
                IconButton(enabled = currentIdx < slides.lastIndex, onClick = { currentIdx++ }) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Tiếp", tint = titleC, modifier = Modifier.size(34.dp))
                }
            }
        }
        return
    }

    LiquidGlassBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Top bar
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
                    Text("Slide Studio • ${slides.size} trang chiếu", style = MaterialTheme.typography.labelMedium, color = g.textMuted)
                }
                IconButton(onClick = { isPresenting = true }) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Trình chiếu", tint = g.accentEmerald)
                }
                IconButton(onClick = { exportPdf() }) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Xuất PDF", tint = Color(0xFFEF4444))
                }
                IconButton(onClick = { savePptx() }) {
                    Icon(Icons.Rounded.Save, contentDescription = "Lưu", tint = g.accentCyan)
                }
            }

            if (isLoading || currentSlide == null) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFFF97316))
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Live 16:9 Slide Preview Card
                    val topC = Color(android.graphics.Color.parseColor(currentSlide.theme.bgTopHex))
                    val botC = Color(android.graphics.Color.parseColor(currentSlide.theme.bgBottomHex))
                    val titleC = Color(android.graphics.Color.parseColor(currentSlide.theme.titleHex))
                    val bodyC = Color(android.graphics.Color.parseColor(currentSlide.theme.bodyHex))
                    val accentC = Color(android.graphics.Color.parseColor(currentSlide.theme.accentHex))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Brush.linearGradient(listOf(topC, botC)))
                            .border(1.dp, g.glassBorderTop, RoundedCornerShape(18.dp))
                            .padding(18.dp)
                    ) {
                        Column {
                            Box(modifier = Modifier.width(42.dp).height(4.dp).clip(RoundedCornerShape(4.dp)).background(accentC))
                            Spacer(Modifier.height(10.dp))
                            Text(currentSlide.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = titleC, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(8.dp))
                            currentSlide.bodyLines.take(5).forEach { line ->
                                Text("• $line", fontSize = 12.sp, color = bodyC, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Text(
                            "${currentIdx + 1}/${slides.size}",
                            fontSize = 10.sp,
                            color = bodyC.copy(alpha = 0.7f),
                            modifier = Modifier.align(Alignment.BottomEnd)
                        )
                    }

                    // Theme picker
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SlideTheme.entries.forEach { theme ->
                            val selected = currentSlide.theme == theme
                            GlassCard(
                                cornerRadius = 12.dp,
                                accentGlow = if (selected) g.accentCyan else null,
                                onClick = { updateCurrent { it.copy(theme = theme) } }
                            ) {
                                Text(
                                    theme.labelVi,
                                    fontSize = 12.sp,
                                    color = if (selected) g.accentCyan else g.textSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    // Slide content editors
                    OutlinedTextField(
                        value = currentSlide.title,
                        onValueChange = { txt -> updateCurrent { it.copy(title = txt) } },
                        label = { Text("Tiêu đề Slide") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = currentSlide.bodyLines.joinToString("\n"),
                        onValueChange = { txt ->
                            updateCurrent { it.copy(bodyLines = txt.lines().filter { l -> l.isNotEmpty() }) }
                        },
                        label = { Text("Nội dung gạch đầu dòng (mỗi dòng 1 ý)") },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = currentSlide.notes,
                        onValueChange = { txt -> updateCurrent { it.copy(notes = txt) } },
                        label = { Text("Ghi chú diễn giả (Speaker Notes)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Bottom slide strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    slides.forEachIndexed { idx, s ->
                        val active = idx == currentIdx
                        GlassCard(
                            cornerRadius = 12.dp,
                            accentGlow = if (active) Color(0xFFF97316) else null,
                            onClick = { currentIdx = idx }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Slide ${idx + 1}",
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) Color(0xFFF97316) else g.textSecondary
                                )
                                if (active && slides.size > 1) {
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Xóa slide",
                                        tint = g.accentRose,
                                        modifier = Modifier.size(16.dp).clickable {
                                            slides = slides.toMutableList().apply { removeAt(idx) }
                                            currentIdx = (currentIdx - 1).coerceAtLeast(0)
                                            hasUnsaved = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                    GlassCard(
                        cornerRadius = 12.dp,
                        onClick = {
                            slides = slides + SlideItem(
                                title = "Slide ${slides.size + 1}",
                                bodyLines = listOf("Ý chính mới"),
                                theme = currentSlide.theme
                            )
                            currentIdx = slides.lastIndex
                            hasUnsaved = true
                        }
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Add, contentDescription = "Thêm Slide", tint = g.accentCyan, modifier = Modifier.size(16.dp))
                            Text("Thêm", fontSize = 12.sp, color = g.accentCyan)
                        }
                    }
                }
            }
        }
    }
}
