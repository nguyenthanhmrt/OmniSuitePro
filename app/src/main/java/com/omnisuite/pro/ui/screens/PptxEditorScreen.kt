package com.omnisuite.pro.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SaveAs
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnisuite.pro.data.FileRepository
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.office.PptxEngine
import com.omnisuite.pro.office.PresentationModel
import com.omnisuite.pro.office.SlideItem
import com.omnisuite.pro.office.SlideLayoutType
import com.omnisuite.pro.office.SlideTheme
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LiquidGlassBackdrop
import com.omnisuite.pro.ui.theme.LocalLiquidGlass
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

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
    var isEditMode by remember { mutableStateOf(false) }
    var isPresenting by remember { mutableStateOf(false) }
    var hasUnsaved by remember { mutableStateOf(false) }
    var editTab by remember { mutableIntStateOf(0) } // 0=Nội dung, 1=Bố cục & Chủ đề, 2=Ghi chú & Trang

    val undoStack = remember { mutableStateListOf<List<SlideItem>>() }
    val redoStack = remember { mutableStateListOf<List<SlideItem>>() }

    var showMoreMenu by remember { mutableStateOf(false) }
    var showSaveAsDialog by remember { mutableStateOf(false) }
    var saveAsName by remember { mutableStateOf(fileItem.name.substringBeforeLast('.') + "_copy") }

    fun commitSlides(next: List<SlideItem>, recordUndo: Boolean = true) {
        if (recordUndo && slides != next) {
            undoStack.add(slides)
            if (undoStack.size > 25) undoStack.removeAt(0)
            redoStack.clear()
        }
        slides = next
        hasUnsaved = true
    }

    fun performUndo() {
        if (undoStack.isEmpty()) return
        redoStack.add(slides)
        slides = undoStack.removeAt(undoStack.lastIndex)
        currentIdx = currentIdx.coerceIn(0, (slides.size - 1).coerceAtLeast(0))
        hasUnsaved = true
    }

    fun performRedo() {
        if (redoStack.isEmpty()) return
        undoStack.add(slides)
        slides = redoStack.removeAt(redoStack.lastIndex)
        currentIdx = currentIdx.coerceIn(0, (slides.size - 1).coerceAtLeast(0))
        hasUnsaved = true
    }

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

    fun updateCurrent(recordUndo: Boolean = false, transform: (SlideItem) -> SlideItem) {
        if (currentIdx !in slides.indices) return
        commitSlides(slides.mapIndexed { idx, s -> if (idx == currentIdx) transform(s) else s }, recordUndo = recordUndo)
    }

    fun saveToFile(target: File, syncOriginal: Boolean = false) {
        scope.launch {
            PptxEngine.save(target, PresentationModel(target.nameWithoutExtension, slides))
                .onSuccess { saved ->
                    workingFile = saved
                    hasUnsaved = false
                    val msg = if (syncOriginal) repo.syncSavedFileBack(fileItem, saved) else "Đã lưu ${saved.name}"
                    onMessage(msg)
                }
                .onFailure { onMessage("Lỗi lưu PPTX: ${it.message}") }
        }
    }

    fun savePptx() {
        val base = workingFile ?: File(repo.getWorkspaceDir(), "${fileItem.name.substringBeforeLast('.')}.pptx")
        val target = if (base.extension.equals("pptx", true)) base else File(repo.getWorkspaceDir(), "${base.nameWithoutExtension}.pptx")
        saveToFile(target, syncOriginal = true)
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

    // Fullscreen Presentation Mode with Swipe Navigation & Presenter HUD
    if (isPresenting && currentSlide != null) {
        var hudVisible by remember { mutableStateOf(true) }
        var showPresenterNotes by remember { mutableStateOf(false) }
        var dragAccum by remember { mutableFloatStateOf(0f) }

        val topC = Color(android.graphics.Color.parseColor(currentSlide.theme.bgTopHex))
        val botC = Color(android.graphics.Color.parseColor(currentSlide.theme.bgBottomHex))
        val titleC = Color(android.graphics.Color.parseColor(currentSlide.theme.titleHex))
        val bodyC = Color(android.graphics.Color.parseColor(currentSlide.theme.bodyHex))

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(topC, botC)))
                .statusBarsPadding()
                .navigationBarsPadding()
                .pointerInput(currentIdx, slides.size) {
                    detectTapGestures { hudVisible = !hudVisible }
                }
                .pointerInput(currentIdx, slides.size) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccum = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                        onDragEnd = {
                            if (dragAccum < -70f && currentIdx < slides.lastIndex) currentIdx++
                            else if (dragAccum > 70f && currentIdx > 0) currentIdx--
                        }
                    )
                }
        ) {
            AnimatedContent(
                targetState = currentIdx,
                label = "presentSlide",
                modifier = Modifier.fillMaxSize().padding(28.dp)
            ) { idx ->
                val s = slides.getOrElse(idx) { currentSlide }
                SlideVisualStageContent(slide = s, isFullscreen = true, slideNumber = idx + 1, totalSlides = slides.size)
            }

            if (hudVisible) {
                Row(
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (currentSlide.notes.isNotBlank()) {
                        IconButton(onClick = { showPresenterNotes = !showPresenterNotes }) {
                            Icon(Icons.Rounded.Notes, contentDescription = "Ghi chú", tint = titleC)
                        }
                    }
                    IconButton(onClick = { isPresenting = false }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Thoát", tint = titleC)
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showPresenterNotes && currentSlide.notes.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xBB000000))
                                .padding(12.dp)
                        ) {
                            Text("Ghi chú: ${currentSlide.notes}", color = Color.White, fontSize = 13.sp)
                        }
                    }
                    LinearProgressIndicator(
                        progress = { (currentIdx + 1).toFloat() / slides.size.coerceAtLeast(1) },
                        modifier = Modifier.fillMaxWidth().clip(CircleShape)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(enabled = currentIdx > 0, onClick = { currentIdx-- }) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Trước", tint = titleC, modifier = Modifier.size(34.dp))
                        }
                        Text("Slide ${currentIdx + 1} / ${slides.size}  •  Vuốt ngang để chuyển", color = bodyC, fontSize = 12.sp)
                        IconButton(enabled = currentIdx < slides.lastIndex, onClick = { currentIdx++ }) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Tiếp", tint = titleC, modifier = Modifier.size(34.dp))
                        }
                    }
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
                    Text(
                        "Slide ${if (slides.isEmpty()) 0 else currentIdx + 1}/${slides.size} • " + if (isEditMode) "Đang sửa" else "Chế độ Xem",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isEditMode) Color(0xFFF97316) else g.textMuted
                    )
                }

                if (isEditMode) {
                    IconButton(enabled = undoStack.isNotEmpty(), onClick = { performUndo() }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Undo, contentDescription = "Hoàn tác", tint = if (undoStack.isNotEmpty()) g.textPrimary else g.textMuted.copy(alpha = 0.35f), modifier = Modifier.size(19.dp))
                    }
                    IconButton(enabled = redoStack.isNotEmpty(), onClick = { performRedo() }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Redo, contentDescription = "Làm lại", tint = if (redoStack.isNotEmpty()) g.textPrimary else g.textMuted.copy(alpha = 0.35f), modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = { savePptx() }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Save, contentDescription = "Lưu", tint = g.accentCyan, modifier = Modifier.size(20.dp))
                    }
                } else {
                    // Prominent Play / Present Pill in View Mode
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(g.accentEmerald.copy(alpha = 0.22f))
                            .border(1.dp, g.accentEmerald, RoundedCornerShape(14.dp))
                            .clickable { if (slides.isNotEmpty()) isPresenting = true }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = g.accentEmerald, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("Chiếu", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = g.accentEmerald)
                    }
                    Spacer(Modifier.width(6.dp))
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isEditMode) g.accentEmerald.copy(alpha = 0.22f) else g.accentCyan.copy(alpha = 0.22f))
                        .border(1.dp, if (isEditMode) g.accentEmerald else g.accentCyan, RoundedCornerShape(14.dp))
                        .clickable { isEditMode = !isEditMode }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(if (isEditMode) Icons.Rounded.Check else Icons.Rounded.Edit, null, tint = if (isEditMode) g.accentEmerald else g.accentCyan, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isEditMode) "Xong" else "Sửa", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (isEditMode) g.accentEmerald else g.accentCyan)
                }

                Box {
                    IconButton(onClick = { showMoreMenu = true }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Thêm", tint = g.textPrimary)
                    }
                    DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.PlayArrow, null, tint = g.accentEmerald) },
                            text = { Text("Trình chiếu toàn màn hình") },
                            onClick = { showMoreMenu = false; isPresenting = true }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.SaveAs, null, tint = g.accentIndigo) },
                            text = { Text("Lưu bản sao (.pptx)") },
                            onClick = { showMoreMenu = false; showSaveAsDialog = true }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null, tint = Color(0xFFEF4444)) },
                            text = { Text("Xuất bài thuyết trình ra PDF 16:9") },
                            onClick = { showMoreMenu = false; exportPdf() }
                        )
                    }
                }
            }

            if (isLoading || currentSlide == null) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFFF97316))
                }
            } else {
                // Main Stage + Contextual Editor
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalArrangement = if (isEditMode) Arrangement.spacedBy(10.dp) else Arrangement.Center
                ) {
                    // Swipeable 16:9 Slide Stage Card
                    var stageDrag by remember { mutableFloatStateOf(0f) }
                    val topC = Color(android.graphics.Color.parseColor(currentSlide.theme.bgTopHex))
                    val botC = Color(android.graphics.Color.parseColor(currentSlide.theme.bgBottomHex))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .shadow(elevation = 10.dp, shape = RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                            .background(Brush.linearGradient(listOf(topC, botC)))
                            .border(1.dp, g.glassBorderTop, RoundedCornerShape(18.dp))
                            .pointerInput(currentIdx, slides.size) {
                                detectHorizontalDragGestures(
                                    onDragStart = { stageDrag = 0f },
                                    onHorizontalDrag = { _, d -> stageDrag += d },
                                    onDragEnd = {
                                        if (stageDrag < -65f && currentIdx < slides.lastIndex) currentIdx++
                                        else if (stageDrag > 65f && currentIdx > 0) currentIdx--
                                    }
                                )
                            }
                            .padding(18.dp)
                    ) {
                        SlideVisualStageContent(
                            slide = currentSlide,
                            isFullscreen = false,
                            slideNumber = currentIdx + 1,
                            totalSlides = slides.size
                        )
                    }

                    if (!isEditMode) {
                        // Clean View Mode: Prev/Next Bar + Speaker Notes Card
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(enabled = currentIdx > 0, onClick = { currentIdx-- }) {
                                Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "Slide trước", tint = if (currentIdx > 0) g.textPrimary else g.textMuted.copy(alpha = 0.35f), modifier = Modifier.size(18.dp))
                            }
                            Text(
                                "Slide ${currentIdx + 1} / ${slides.size}  •  ${currentSlide.layout.labelVi}",
                                style = MaterialTheme.typography.labelMedium,
                                color = g.textSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                            IconButton(enabled = currentIdx < slides.lastIndex, onClick = { currentIdx++ }) {
                                Icon(Icons.Rounded.ArrowForwardIos, contentDescription = "Slide tiếp", tint = if (currentIdx < slides.lastIndex) g.textPrimary else g.textMuted.copy(alpha = 0.35f), modifier = Modifier.size(18.dp))
                            }
                        }

                        if (currentSlide.notes.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("Ghi chú diễn giả", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = g.accentCyan)
                                    Spacer(Modifier.height(4.dp))
                                    Text(currentSlide.notes, style = MaterialTheme.typography.bodyMedium, color = g.textSecondary)
                                }
                            }
                        }
                    } else {
                        // Edit Mode: Clean 3-Tab Slide Studio Panel
                        GlassCard(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            cornerRadius = 18.dp,
                            strong = true
                        ) {
                            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("Nội dung", "Bố cục & Chủ đề", "Ghi chú & Trang").forEachIndexed { idx, lbl ->
                                        val act = editTab == idx
                                        Text(
                                            text = lbl,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (act) FontWeight.Bold else FontWeight.Medium,
                                            color = if (act) Color(0xFFF97316) else g.textSecondary,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (act) Color(0xFFF97316).copy(alpha = 0.2f) else Color.Transparent)
                                                .clickable { editTab = idx }
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))

                                Column(
                                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    when (editTab) {
                                        0 -> {
                                            OutlinedTextField(
                                                value = currentSlide.title,
                                                onValueChange = { txt -> updateCurrent { it.copy(title = txt) } },
                                                label = { Text("Tiêu đề Slide") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            OutlinedTextField(
                                                value = currentSlide.bodyLines.joinToString("\n"),
                                                onValueChange = { txt ->
                                                    updateCurrent { it.copy(bodyLines = txt.lines().filter { l -> l.isNotEmpty() }) }
                                                },
                                                label = { Text("Các ý chính (mỗi dòng 1 ý)") },
                                                minLines = 4,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }

                                        1 -> {
                                            Text("Bố cục trang chiếu (Slide Layout)", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                SlideLayoutType.entries.forEach { layout ->
                                                    val act = currentSlide.layout == layout
                                                    GlassCard(
                                                        cornerRadius = 12.dp,
                                                        accentGlow = if (act) g.accentCyan else null,
                                                        onClick = { updateCurrent(recordUndo = true) { it.copy(layout = layout) } }
                                                    ) {
                                                        Text(
                                                            layout.labelVi,
                                                            fontSize = 12.sp,
                                                            color = if (act) g.accentCyan else g.textSecondary,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text("Bảng màu chủ đề (Theme)", style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
                                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                                SlideTheme.entries.forEach { theme ->
                                                    val act = currentSlide.theme == theme
                                                    val c1 = Color(android.graphics.Color.parseColor(theme.bgTopHex))
                                                    val c2 = Color(android.graphics.Color.parseColor(theme.bgBottomHex))
                                                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
                                                        updateCurrent(recordUndo = true) { it.copy(theme = theme) }
                                                    }) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(40.dp)
                                                                .clip(CircleShape)
                                                                .background(Brush.linearGradient(listOf(c1, c2)))
                                                                .border(if (act) 2.5.dp else 1.dp, if (act) g.accentCyan else g.glassBorderTop, CircleShape)
                                                        )
                                                        Spacer(Modifier.height(3.dp))
                                                        Text(theme.labelVi, fontSize = 10.sp, color = if (act) g.accentCyan else g.textMuted)
                                                    }
                                                }
                                            }
                                            TextButton(onClick = {
                                                val t = currentSlide.theme
                                                commitSlides(slides.map { it.copy(theme = t) })
                                                onMessage("Đã áp dụng chủ đề \"${t.labelVi}\" cho toàn bộ ${slides.size} slide")
                                            }) {
                                                Text("Áp dụng chủ đề này cho tất cả Slide", color = g.accentCyan)
                                            }
                                        }

                                        else -> {
                                            OutlinedTextField(
                                                value = currentSlide.notes,
                                                onValueChange = { txt -> updateCurrent { it.copy(notes = txt) } },
                                                label = { Text("Ghi chú diễn giả (Speaker Notes)") },
                                                minLines = 3,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                SlideActionBtn(Icons.Rounded.ChevronLeft, "Lùi trái", currentIdx > 0) {
                                                    val next = slides.toMutableList()
                                                    val item = next.removeAt(currentIdx)
                                                    next.add(currentIdx - 1, item)
                                                    commitSlides(next)
                                                    currentIdx--
                                                }
                                                SlideActionBtn(Icons.Rounded.ChevronRight, "Đẩy phải", currentIdx < slides.lastIndex) {
                                                    val next = slides.toMutableList()
                                                    val item = next.removeAt(currentIdx)
                                                    next.add(currentIdx + 1, item)
                                                    commitSlides(next)
                                                    currentIdx++
                                                }
                                                SlideActionBtn(Icons.Rounded.ContentCopy, "Nhân bản", true) {
                                                    val dup = currentSlide.copy(id = UUID.randomUUID().toString())
                                                    val next = slides.toMutableList().apply { add(currentIdx + 1, dup) }
                                                    commitSlides(next)
                                                    currentIdx++
                                                }
                                                SlideActionBtn(Icons.Rounded.DeleteOutline, "Xóa", slides.size > 1, g.accentRose) {
                                                    val next = slides.toMutableList().apply { removeAt(currentIdx) }
                                                    commitSlides(next)
                                                    currentIdx = (currentIdx - 1).coerceAtLeast(0)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Visual Mini Slide Filmstrip (Actual Rendered Miniature Slide Thumbnails!)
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
                        val tc = Color(android.graphics.Color.parseColor(s.theme.bgTopHex))
                        val bc = Color(android.graphics.Color.parseColor(s.theme.bgBottomHex))
                        val txtC = Color(android.graphics.Color.parseColor(s.theme.titleHex))
                        Box(
                            modifier = Modifier
                                .width(84.dp)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Brush.linearGradient(listOf(tc, bc)))
                                .border(if (active) 2.dp else 1.dp, if (active) Color(0xFFF97316) else g.glassBorderBottom, RoundedCornerShape(10.dp))
                                .clickable { currentIdx = idx }
                                .padding(6.dp)
                        ) {
                            Text(
                                text = s.title,
                                fontSize = 7.5.sp,
                                lineHeight = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = txtC,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${idx + 1}",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (active) Color(0xFFF97316) else Color(0x88000000))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    // Add Slide Thumbnail Card
                    Box(
                        modifier = Modifier
                            .width(64.dp)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(g.glassSurface)
                            .border(1.dp, g.accentCyan.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            .clickable {
                                val next = slides + SlideItem(
                                    title = "Slide ${slides.size + 1}",
                                    bodyLines = listOf("Nội dung mới"),
                                    theme = currentSlide.theme
                                )
                                commitSlides(next)
                                currentIdx = next.lastIndex
                                isEditMode = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Thêm slide", tint = g.accentCyan)
                    }
                }
            }
        }
    }

    if (showSaveAsDialog) {
        AlertDialog(
            onDismissRequest = { showSaveAsDialog = false },
            title = { Text("Lưu bản sao (.pptx)") },
            text = { OutlinedTextField(value = saveAsName, onValueChange = { saveAsName = it }, label = { Text("Tên tệp mới") }, singleLine = true) },
            confirmButton = {
                Button(enabled = saveAsName.isNotBlank(), onClick = {
                    val safe = saveAsName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
                    saveToFile(File(repo.getWorkspaceDir(), "$safe.pptx"))
                    showSaveAsDialog = false
                }) { Text("Lưu mới") }
            },
            dismissButton = { TextButton(onClick = { showSaveAsDialog = false }) { Text("Hủy") } }
        )
    }
}

@Composable
private fun SlideVisualStageContent(
    slide: SlideItem,
    isFullscreen: Boolean,
    slideNumber: Int,
    totalSlides: Int
) {
    val titleC = Color(android.graphics.Color.parseColor(slide.theme.titleHex))
    val bodyC = Color(android.graphics.Color.parseColor(slide.theme.bodyHex))
    val accentC = Color(android.graphics.Color.parseColor(slide.theme.accentHex))

    val titleSize = if (isFullscreen) {
        if (slide.layout == SlideLayoutType.TITLE_COVER) 34.sp else 28.sp
    } else {
        if (slide.layout == SlideLayoutType.TITLE_COVER) 20.sp else 17.sp
    }
    val bodySize = if (isFullscreen) 17.sp else 11.5.sp

    Box(modifier = Modifier.fillMaxSize()) {
        when (slide.layout) {
            SlideLayoutType.TITLE_COVER -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(modifier = Modifier.width(if (isFullscreen) 72.dp else 44.dp).height(4.dp).clip(CircleShape).background(accentC))
                    Spacer(Modifier.height(12.dp))
                    Text(slide.title, fontSize = titleSize, fontWeight = FontWeight.Bold, color = titleC, textAlign = TextAlign.Center)
                    if (slide.bodyLines.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(slide.bodyLines.joinToString("\n"), fontSize = bodySize, color = bodyC, textAlign = TextAlign.Center)
                    }
                }
            }

            SlideLayoutType.BIG_QUOTE -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("“", fontSize = if (isFullscreen) 54.sp else 30.sp, color = accentC, fontWeight = FontWeight.Black)
                    Text(
                        slide.bodyLines.firstOrNull().orEmpty().ifBlank { slide.title },
                        fontSize = titleSize,
                        fontStyle = FontStyle.Italic,
                        color = titleC,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("— ${slide.title}", fontSize = bodySize, color = accentC, fontWeight = FontWeight.SemiBold)
                }
            }

            SlideLayoutType.TWO_COLUMN -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.width(44.dp).height(4.dp).clip(CircleShape).background(accentC))
                    Spacer(Modifier.height(8.dp))
                    Text(slide.title, fontSize = titleSize, fontWeight = FontWeight.Bold, color = titleC, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(10.dp))
                    val mid = (slide.bodyLines.size + 1) / 2
                    Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            slide.bodyLines.take(mid).forEach { line ->
                                Text("• $line", fontSize = bodySize, color = bodyC, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            slide.bodyLines.drop(mid).forEach { line ->
                                Text("• $line", fontSize = bodySize, color = bodyC, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            SlideLayoutType.TITLE_BODY -> {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = if (isFullscreen) Arrangement.Center else Arrangement.Top) {
                    Box(modifier = Modifier.width(if (isFullscreen) 64.dp else 40.dp).height(4.dp).clip(CircleShape).background(accentC))
                    Spacer(Modifier.height(if (isFullscreen) 14.dp else 8.dp))
                    Text(slide.title, fontSize = titleSize, fontWeight = FontWeight.Bold, color = titleC, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(if (isFullscreen) 16.dp else 8.dp))
                    slide.bodyLines.take(if (isFullscreen) 8 else 5).forEach { line ->
                        Text("•  $line", fontSize = bodySize, color = bodyC, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
            }
        }

        if (!isFullscreen) {
            Text(
                "$slideNumber/$totalSlides",
                fontSize = 10.sp,
                color = bodyC.copy(alpha = 0.7f),
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        }
    }
}

@Composable
private fun SlideActionBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val g = LocalLiquidGlass.current
    val c = (tint ?: g.accentCyan).let { if (enabled) it else g.textMuted.copy(alpha = 0.4f) }
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(g.glassSurface)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = c, modifier = Modifier.size(18.dp))
        Text(label, fontSize = 10.sp, color = c)
    }
}
