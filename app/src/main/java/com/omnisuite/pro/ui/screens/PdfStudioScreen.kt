package com.omnisuite.pro.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
import com.omnisuite.pro.pdf.PdfPageOp
import com.omnisuite.pro.pdf.PdfProTools
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnisuite.pro.data.FileRepository
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.pdf.AnnotationTool
import com.omnisuite.pro.pdf.NormalizedPoint
import com.omnisuite.pro.pdf.PageAnnotations
import com.omnisuite.pro.pdf.PdfEngine
import com.omnisuite.pro.pdf.PdfSignaturePlacement
import com.omnisuite.pro.pdf.PdfStrokeAnnotation
import com.omnisuite.pro.pdf.PdfTextNoteAnnotation
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LiquidGlassBackdrop
import com.omnisuite.pro.ui.theme.LocalLiquidGlass
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun PdfStudioScreen(
    fileItem: OmniFileItem,
    repo: FileRepository,
    onClose: () -> Unit,
    onMessage: (String) -> Unit
) {
    val g = LocalLiquidGlass.current
    val scope = rememberCoroutineScope()

    var localPdf by remember { mutableStateOf<File?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var currentPage by remember { mutableIntStateOf(0) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    var activeTool by remember { mutableStateOf(AnnotationTool.NONE) }
    var penColor by remember { mutableStateOf(Color(0xFFEF4444)) }
    var invertNightMode by remember { mutableStateOf(false) }

    // Zoom/pan for View mode
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    // Annotations per page
    var annotationsMap by remember { mutableStateOf<Map<Int, PageAnnotations>>(emptyMap()) }
    var liveStroke by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }

    // Note dialog
    var pendingNotePos by remember { mutableStateOf<NormalizedPoint?>(null) }
    var noteInput by remember { mutableStateOf("") }

    // Signature dialog
    var showSignaturePad by remember { mutableStateOf(false) }
    var savedSignatureStrokes by remember { mutableStateOf<List<List<NormalizedPoint>>>(emptyList()) }

    // Bookmarks, Page Organizer, Continuous Scroll 120Hz & Thumbnail Strip
    var bookmarkedPages by remember(fileItem.id) { mutableStateOf<Set<Int>>(emptySet()) }
    var showOrganizer by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var isContinuousScroll by remember { mutableStateOf(true) }
    var showThumbnails by remember { mutableStateOf(false) }
    val continuousListState = rememberLazyListState()
    val continuousPageCache = remember(fileItem.id) { mutableStateMapOf<Int, Bitmap>() }
    val thumbnailCache = remember(fileItem.id) { mutableStateMapOf<Int, Bitmap>() }

    // Sync visible page index while scrolling continuously
    LaunchedEffect(continuousListState, isContinuousScroll, activeTool) {
        if (isContinuousScroll && activeTool == AnnotationTool.NONE) {
            snapshotFlow { continuousListState.firstVisibleItemIndex }.collect { idx ->
                if (idx in 0 until pageCount && idx != currentPage) {
                    currentPage = idx
                }
            }
        }
    }

    LaunchedEffect(fileItem.id) {
        isLoading = true
        val f = repo.ensureLocalFile(fileItem)
        localPdf = f
        if (f != null) {
            pageCount = PdfEngine.getPageCount(f)
            if (pageCount > 0) {
                pageBitmap = PdfEngine.renderPage(f, 0)
            }
        }
        isLoading = false
    }

    LaunchedEffect(localPdf, currentPage) {
        val f = localPdf ?: return@LaunchedEffect
        if (pageCount > 0 && currentPage in 0 until pageCount) {
            scale = 1f
            offset = Offset.Zero
            pageBitmap = PdfEngine.renderPage(f, currentPage)
        }
    }

    fun updatePageAnn(transform: (PageAnnotations) -> PageAnnotations) {
        val cur = annotationsMap[currentPage] ?: PageAnnotations()
        annotationsMap = annotationsMap + (currentPage to transform(cur))
    }

    fun undoLast() {
        val cur = annotationsMap[currentPage] ?: return
        val updated = when {
            cur.strokes.isNotEmpty() -> cur.copy(strokes = cur.strokes.dropLast(1))
            cur.signatures.isNotEmpty() -> cur.copy(signatures = cur.signatures.dropLast(1))
            cur.notes.isNotEmpty() -> cur.copy(notes = cur.notes.dropLast(1))
            else -> cur
        }
        annotationsMap = annotationsMap + (currentPage to updated)
    }

    fun saveAnnotatedPdf() {
        val src = localPdf ?: return
        scope.launch {
            isSaving = true
            val outFile = File(repo.getWorkspaceDir(), "${fileItem.name.substringBeforeLast('.')}_signed.pdf")
            PdfEngine.saveAnnotatedPdf(src, annotationsMap, outFile)
                .onSuccess { onMessage("Đã lưu PDF có ghi chú/chữ ký: ${it.name}") }
                .onFailure { onMessage("Lỗi lưu PDF: ${it.message}") }
            isSaving = false
        }
    }

    fun exportCurrentPagePng() {
        val src = localPdf ?: return
        scope.launch {
            val outPng = File(repo.getWorkspaceDir(), "${fileItem.name.substringBeforeLast('.')}_trang${currentPage + 1}.png")
            PdfEngine.exportPageToPng(src, currentPage, outPng)
                .onSuccess { onMessage("Đã xuất ảnh trang ${currentPage + 1}: ${it.name}") }
                .onFailure { onMessage("Lỗi xuất PNG: ${it.message}") }
        }
    }

    val invertFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    LiquidGlassBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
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
                    Text(fileItem.name, style = MaterialTheme.typography.titleMedium, color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "PDF Studio • Trang ${if (pageCount > 0) currentPage + 1 else 0}/$pageCount • ${activeTool.labelVi}",
                        style = MaterialTheme.typography.labelMedium,
                        color = g.textMuted
                    )
                }
                IconButton(onClick = { undoLast() }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Undo, contentDescription = "Hoàn tác", tint = g.textPrimary, modifier = Modifier.size(20.dp))
                }
                IconButton(enabled = !isSaving, onClick = { saveAnnotatedPdf() }, modifier = Modifier.size(36.dp)) {
                    if (isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = g.accentCyan)
                    } else {
                        Icon(Icons.Rounded.Save, contentDescription = "Lưu PDF", tint = g.accentCyan, modifier = Modifier.size(20.dp))
                    }
                }
                Box {
                    IconButton(onClick = { showMoreMenu = true }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Thêm", tint = g.textPrimary)
                    }
                    DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    if (currentPage in bookmarkedPages) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    null,
                                    tint = g.accentAmber
                                )
                            },
                            text = { Text(if (currentPage in bookmarkedPages) "Bỏ đánh dấu trang ${currentPage + 1}" else "Đánh dấu trang ${currentPage + 1}") },
                            onClick = {
                                showMoreMenu = false
                                bookmarkedPages = if (currentPage in bookmarkedPages) bookmarkedPages - currentPage else bookmarkedPages + currentPage
                                onMessage(if (currentPage in bookmarkedPages) "Đã đánh dấu trang ${currentPage + 1}" else "Đã bỏ đánh dấu trang ${currentPage + 1}")
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.ViewAgenda, null, tint = g.accentCyan) },
                            text = { Text(if (isContinuousScroll) "Chuyển chế độ Từng trang" else "Bật Cuộn dọc liên tục 120Hz") },
                            onClick = {
                                showMoreMenu = false
                                isContinuousScroll = !isContinuousScroll
                                if (isContinuousScroll) {
                                    activeTool = AnnotationTool.NONE
                                    scope.launch { continuousListState.scrollToItem(currentPage) }
                                }
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.ViewCarousel, null, tint = g.accentViolet) },
                            text = { Text(if (showThumbnails) "Ẩn dải trang thu nhỏ" else "Hiện dải trang thu nhỏ") },
                            onClick = { showMoreMenu = false; showThumbnails = !showThumbnails }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.GridView, null, tint = g.accentCyan) },
                            text = { Text("Quản lý trang (Xoay / Đổi thứ tự / Xóa)") },
                            onClick = { showMoreMenu = false; if (pageCount > 0) showOrganizer = true }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.DarkMode, null, tint = g.accentIndigo) },
                            text = { Text(if (invertNightMode) "Tắt chế độ đọc ban đêm" else "Bật chế độ đọc ban đêm") },
                            onClick = { showMoreMenu = false; invertNightMode = !invertNightMode }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Image, null, tint = g.accentViolet) },
                            text = { Text("Xuất trang ${currentPage + 1} thành ảnh PNG") },
                            onClick = { showMoreMenu = false; exportCurrentPagePng() }
                        )
                    }
                }
            }

            // Main PDF Page Canvas (Continuous Vertical 120Hz OR Single-Page Annotatable Canvas)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(color = Color(0xFFEF4444))
                } else if (pageCount <= 0 || localPdf == null) {
                    Text("Không thể hiển thị trang PDF này", color = g.textSecondary)
                } else if (isContinuousScroll && activeTool == AnnotationTool.NONE) {
                    LazyColumn(
                        state = continuousListState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        items(pageCount, key = { it }) { pageIdx ->
                            val cached = continuousPageCache[pageIdx]
                            LaunchedEffect(localPdf, pageIdx) {
                                if (continuousPageCache[pageIdx] == null) {
                                    val rendered = PdfEngine.renderPage(localPdf!!, pageIdx, targetWidthPx = 1080)
                                    if (rendered != null) {
                                        // Evict far-away pages to keep RAM lean
                                        if (continuousPageCache.size >= 8) {
                                            val farthest = continuousPageCache.keys.maxByOrNull { kotlin.math.abs(it - pageIdx) }
                                            if (farthest != null && farthest != pageIdx) continuousPageCache.remove(farthest)
                                        }
                                        continuousPageCache[pageIdx] = rendered
                                    }
                                }
                            }
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (cached != null) {
                                                Modifier.aspectRatio((cached.width.toFloat() / cached.height.coerceAtLeast(1)).coerceIn(0.45f, 2.2f))
                                            } else {
                                                Modifier.height(420.dp)
                                            }
                                        )
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (cached != null) {
                                        Image(
                                            bitmap = cached.asImageBitmap(),
                                            contentDescription = "Trang ${pageIdx + 1}",
                                            contentScale = ContentScale.FillBounds,
                                            colorFilter = if (invertNightMode) invertFilter else null,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        CircularProgressIndicator(modifier = Modifier.size(28.dp), color = g.accentCyan)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xAA0F172A))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text("${pageIdx + 1} / $pageCount", color = Color.White, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                } else if (pageBitmap == null) {
                    Text("Không thể hiển thị trang PDF này", color = g.textSecondary)
                } else {
                    val bmp = pageBitmap!!
                    val aspect = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1)).coerceIn(0.45f, 2.2f)
                    val pageAnn = annotationsMap[currentPage] ?: PageAnnotations()

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspect)
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offset.x,
                                translationY = offset.y
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .onSizeChanged { canvasSize = it }
                            .pointerInput(activeTool) {
                                if (activeTool == AnnotationTool.NONE) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        scale = (scale * zoom).coerceIn(1f, 4f)
                                        if (scale > 1f) {
                                            offset += pan
                                        } else {
                                            offset = Offset.Zero
                                        }
                                    }
                                } else if (activeTool == AnnotationTool.PEN || activeTool == AnnotationTool.HIGHLIGHT) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            val nx = (start.x / canvasSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            val ny = (start.y / canvasSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            liveStroke = listOf(NormalizedPoint(nx, ny))
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val nx = (change.position.x / canvasSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            val ny = (change.position.y / canvasSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            liveStroke = liveStroke + NormalizedPoint(nx, ny)
                                        },
                                        onDragEnd = {
                                            if (liveStroke.size >= 2) {
                                                val isHi = activeTool == AnnotationTool.HIGHLIGHT
                                                val strokeColor = if (isHi) Color(0xFFFACC15) else penColor
                                                val stroke = PdfStrokeAnnotation(
                                                    points = liveStroke,
                                                    colorArgb = strokeColor.toArgb(),
                                                    widthRatio = if (isHi) 0.028f else 0.0055f,
                                                    isHighlighter = isHi
                                                )
                                                updatePageAnn { it.copy(strokes = it.strokes + stroke) }
                                            }
                                            liveStroke = emptyList()
                                        }
                                    )
                                } else if (activeTool == AnnotationTool.NOTE || activeTool == AnnotationTool.SIGNATURE) {
                                    detectTapGestures { tap ->
                                        val nx = (tap.x / canvasSize.width.coerceAtLeast(1)).coerceIn(0.05f, 0.85f)
                                        val ny = (tap.y / canvasSize.height.coerceAtLeast(1)).coerceIn(0.05f, 0.90f)
                                        if (activeTool == AnnotationTool.NOTE) {
                                            pendingNotePos = NormalizedPoint(nx, ny)
                                        } else {
                                            if (savedSignatureStrokes.isEmpty()) {
                                                showSignaturePad = true
                                            } else {
                                                val placed = PdfSignaturePlacement(
                                                    strokes = savedSignatureStrokes,
                                                    xRatio = (nx - 0.12f).coerceIn(0.02f, 0.70f),
                                                    yRatio = (ny - 0.05f).coerceIn(0.02f, 0.86f),
                                                    colorArgb = penColor.toArgb()
                                                )
                                                updatePageAnn { it.copy(signatures = it.signatures + placed) }
                                                onMessage("Đã đóng dấu chữ ký lên trang ${currentPage + 1}")
                                            }
                                        }
                                    }
                                }
                            }
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Trang PDF ${currentPage + 1}",
                            contentScale = ContentScale.FillBounds,
                            colorFilter = if (invertNightMode) invertFilter else null,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Annotations overlay
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            pageAnn.strokes.forEach { st ->
                                if (st.points.size >= 2) {
                                    val path = Path().apply {
                                        moveTo(st.points.first().x * w, st.points.first().y * h)
                                        st.points.drop(1).forEach { lineTo(it.x * w, it.y * h) }
                                    }
                                    drawPath(
                                        path = path,
                                        color = Color(st.colorArgb).copy(alpha = if (st.isHighlighter) 0.38f else 1f),
                                        style = Stroke(width = (st.widthRatio * w).coerceAtLeast(3f), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )
                                }
                            }
                            if (liveStroke.size >= 2) {
                                val isHi = activeTool == AnnotationTool.HIGHLIGHT
                                val path = Path().apply {
                                    moveTo(liveStroke.first().x * w, liveStroke.first().y * h)
                                    liveStroke.drop(1).forEach { lineTo(it.x * w, it.y * h) }
                                }
                                drawPath(
                                    path = path,
                                    color = (if (isHi) Color(0xFFFACC15) else penColor).copy(alpha = if (isHi) 0.38f else 1f),
                                    style = Stroke(width = if (isHi) w * 0.028f else w * 0.0055f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                            pageAnn.signatures.forEach { sig ->
                                val left = sig.xRatio * w
                                val top = sig.yRatio * h
                                val bw = sig.widthRatio * w
                                val bh = sig.heightRatio * h
                                sig.strokes.forEach { st ->
                                    if (st.size >= 2) {
                                        val path = Path().apply {
                                            moveTo(left + st.first().x * bw, top + st.first().y * bh)
                                            st.drop(1).forEach { lineTo(left + it.x * bw, top + it.y * bh) }
                                        }
                                        drawPath(
                                            path = path,
                                            color = Color(sig.colorArgb),
                                            style = Stroke(width = (w * 0.0045f).coerceAtLeast(2.5f), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                        )
                                    }
                                }
                            }
                        }

                        // Text notes badges (pixel-accurate placement matching saved PDF)
                        pageAnn.notes.forEach { note ->
                            Box(
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            x = (note.xRatio * canvasSize.width).toInt(),
                                            y = (note.yRatio * canvasSize.height).toInt()
                                        )
                                    }
                            ) {
                                Text(
                                    text = note.text,
                                    fontSize = 11.sp,
                                    color = Color(0xFF0F172A),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFFFEF08A))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Optional Page Thumbnail Strip (Quick Visual Jumping)
            if (showThumbnails && pageCount > 1 && localPdf != null) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(pageCount, key = { "thumb_$it" }) { idx ->
                        val thumb = thumbnailCache[idx]
                        LaunchedEffect(localPdf, idx) {
                            if (thumbnailCache[idx] == null) {
                                val t = PdfEngine.renderPage(localPdf!!, idx, targetWidthPx = 180)
                                if (t != null) {
                                    if (thumbnailCache.size >= 24) {
                                        val far = thumbnailCache.keys.maxByOrNull { kotlin.math.abs(it - idx) }
                                        if (far != null && far != idx) thumbnailCache.remove(far)
                                    }
                                    thumbnailCache[idx] = t
                                }
                            }
                        }
                        val active = idx == currentPage
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (active) 2.dp else 1.dp,
                                    color = if (active) g.accentCyan else g.glassBorderBottom,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .background(Color.White)
                                .clickable {
                                    currentPage = idx
                                    if (isContinuousScroll) {
                                        scope.launch { continuousListState.animateScrollToItem(idx) }
                                    }
                                }
                                .padding(2.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(width = 48.dp, height = 64.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = "Thumb ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
                                    )
                                } else {
                                    Text("${idx + 1}", fontSize = 11.sp, color = Color.DarkGray)
                                }
                            }
                            Text(
                                "${idx + 1}",
                                fontSize = 10.sp,
                                color = if (active) g.accentCyan else Color(0xFF0F172A)
                            )
                        }
                    }
                }
            }

            // Page Scrubber + Annotation Toolbar
            GlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                cornerRadius = 20.dp,
                strong = true
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    if (pageCount > 1) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                enabled = currentPage > 0,
                                onClick = {
                                    currentPage--
                                    if (isContinuousScroll) scope.launch { continuousListState.animateScrollToItem(currentPage) }
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Trang trước", tint = g.textPrimary)
                            }
                            Slider(
                                value = currentPage.toFloat(),
                                onValueChange = {
                                    val target = it.toInt().coerceIn(0, pageCount - 1)
                                    currentPage = target
                                    if (isContinuousScroll) scope.launch { continuousListState.scrollToItem(target) }
                                },
                                valueRange = 0f..(pageCount - 1).toFloat(),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                enabled = currentPage < pageCount - 1,
                                onClick = {
                                    currentPage++
                                    if (isContinuousScroll) scope.launch { continuousListState.animateScrollToItem(currentPage) }
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "Trang sau", tint = g.textPrimary)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PdfToolChip(Icons.Rounded.ViewAgenda, if (isContinuousScroll) "Cuộn dọc" else "Từng trang", isContinuousScroll && activeTool == AnnotationTool.NONE) {
                            isContinuousScroll = !isContinuousScroll
                            if (isContinuousScroll) {
                                activeTool = AnnotationTool.NONE
                                scope.launch { continuousListState.scrollToItem(currentPage) }
                            }
                        }
                        PdfToolChip(Icons.Rounded.ViewCarousel, "Trang nhỏ", showThumbnails) {
                            showThumbnails = !showThumbnails
                        }
                        PdfToolChip(Icons.Rounded.PanTool, "Zoom", !isContinuousScroll && activeTool == AnnotationTool.NONE) {
                            isContinuousScroll = false
                            activeTool = AnnotationTool.NONE
                        }
                        PdfToolChip(Icons.Rounded.Draw, "Bút vẽ", activeTool == AnnotationTool.PEN) {
                            isContinuousScroll = false
                            activeTool = AnnotationTool.PEN
                        }
                        PdfToolChip(Icons.Rounded.BorderColor, "Highlight", activeTool == AnnotationTool.HIGHLIGHT) {
                            isContinuousScroll = false
                            activeTool = AnnotationTool.HIGHLIGHT
                        }
                        PdfToolChip(Icons.Rounded.StickyNote2, "Ghi chú", activeTool == AnnotationTool.NOTE) {
                            isContinuousScroll = false
                            activeTool = AnnotationTool.NOTE
                            onMessage("Chạm vào vị trí bất kỳ trên trang để gắn ghi chú")
                        }
                        PdfToolChip(Icons.Rounded.EditNote, "Ký tên", activeTool == AnnotationTool.SIGNATURE) {
                            isContinuousScroll = false
                            activeTool = AnnotationTool.SIGNATURE
                            showSignaturePad = true
                        }
                        Spacer(Modifier.width(4.dp))
                        listOf(Color(0xFFEF4444), Color(0xFF2563EB), Color(0xFF0F172A), Color(0xFF10B981)).forEach { c ->
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(if (penColor == c) 2.dp else 1.dp, if (penColor == c) g.accentCyan else Color.White, CircleShape)
                                    .clickable { penColor = c }
                            )
                        }
                    }
                }
            }
        }
    }

    // Sticky note input dialog
    pendingNotePos?.let { pos ->
        AlertDialog(
            onDismissRequest = { pendingNotePos = null },
            title = { Text("Thêm ghi chú lên trang ${currentPage + 1}") },
            text = {
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Nội dung ghi chú") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (noteInput.isNotBlank()) {
                        updatePageAnn {
                            it.copy(
                                notes = it.notes + PdfTextNoteAnnotation(
                                    xRatio = pos.x,
                                    yRatio = pos.y,
                                    text = noteInput.trim(),
                                    colorArgb = android.graphics.Color.parseColor("#0F172A")
                                )
                            )
                        }
                        noteInput = ""
                    }
                    pendingNotePos = null
                }) { Text("Gắn") }
            },
            dismissButton = { TextButton(onClick = { pendingNotePos = null }) { Text("Hủy") } }
        )
    }

    // Handwritten Signature Pad Dialog
    if (showSignaturePad) {
        val sigStrokes = remember { mutableStateListOf<List<NormalizedPoint>>() }
        var curSig by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }
        var padSize by remember { mutableStateOf(IntSize(1, 1)) }

        AlertDialog(
            onDismissRequest = { showSignaturePad = false },
            title = { Text("Vẽ chữ ký tay của bạn") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ký vào khung trắng bên dưới, sau đó chạm lên trang PDF để đặt chữ ký.", fontSize = 12.sp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .border(1.dp, g.accentCyan, RoundedCornerShape(14.dp))
                            .onSizeChanged { padSize = it }
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { p ->
                                        curSig = listOf(NormalizedPoint(p.x / padSize.width.coerceAtLeast(1), p.y / padSize.height.coerceAtLeast(1)))
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        curSig = curSig + NormalizedPoint(
                                            (change.position.x / padSize.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                            (change.position.y / padSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        )
                                    },
                                    onDragEnd = {
                                        if (curSig.size >= 2) sigStrokes.add(curSig)
                                        curSig = emptyList()
                                    }
                                )
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val all = sigStrokes + listOf(curSig)
                            all.forEach { st ->
                                if (st.size >= 2) {
                                    val path = Path().apply {
                                        moveTo(st.first().x * size.width, st.first().y * size.height)
                                        st.drop(1).forEach { lineTo(it.x * size.width, it.y * size.height) }
                                    }
                                    drawPath(path, color = penColor, style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = sigStrokes.isNotEmpty(),
                    onClick = {
                        savedSignatureStrokes = sigStrokes.toList()
                        showSignaturePad = false
                        onMessage("Đã tạo chữ ký! Chạm vào vị trí bất kỳ trên trang PDF để đóng dấu.")
                    }
                ) { Text("Dùng chữ ký này") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { sigStrokes.clear() }) { Text("Ký lại") }
                    TextButton(onClick = { showSignaturePad = false }) { Text("Đóng") }
                }
            }
        )
    }

    // Page Organizer (Reorder / Rotate / Delete pages & Bookmarks)
    if (showOrganizer && pageCount > 0) {
        val ops = remember(pageCount) {
            mutableStateListOf<PdfPageOp>().apply {
                for (i in 0 until pageCount) add(PdfPageOp(sourceIndex = i, rotationDeg = 0))
            }
        }
        AlertDialog(
            onDismissRequest = { showOrganizer = false },
            title = { Text("Quản lý trang PDF (${ops.size} trang)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (bookmarkedPages.isNotEmpty()) {
                        Text(
                            "Trang đã đánh dấu: ${bookmarkedPages.sorted().joinToString(", ") { "${it + 1}" }}",
                            fontSize = 12.sp,
                            color = g.accentAmber
                        )
                    }
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(ops, key = { idx, op -> "${idx}_${op.sourceIndex}" }) { idx, op ->
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Trang ${op.sourceIndex + 1}" + if (op.rotationDeg != 0) " (${op.rotationDeg}°)" else "",
                                        modifier = Modifier.weight(1f).clickable {
                                            currentPage = op.sourceIndex
                                            showOrganizer = false
                                        },
                                        color = g.textPrimary
                                    )
                                    IconButton(onClick = {
                                        ops[idx] = op.copy(rotationDeg = (op.rotationDeg + 90) % 360)
                                    }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Rounded.RotateRight, contentDescription = "Xoay", tint = g.accentCyan, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(enabled = idx > 0, onClick = {
                                        val tmp = ops.removeAt(idx)
                                        ops.add(idx - 1, tmp)
                                    }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Lên", tint = g.textPrimary, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(enabled = idx < ops.lastIndex, onClick = {
                                        val tmp = ops.removeAt(idx)
                                        ops.add(idx + 1, tmp)
                                    }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Xuống", tint = g.textPrimary, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(enabled = ops.size > 1, onClick = {
                                        ops.removeAt(idx)
                                    }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Xóa trang", tint = g.accentRose, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val src = localPdf
                    if (src != null) {
                        scope.launch {
                            val out = File(repo.getWorkspaceDir(), "${fileItem.name.substringBeforeLast('.')}_rebuilt.pdf")
                            PdfProTools.rebuildPages(src, ops.toList(), out)
                                .onSuccess { onMessage("Đã lưu PDF mới (${ops.size} trang): ${it.name}") }
                                .onFailure { onMessage("Lỗi lưu trang: ${it.message}") }
                        }
                    }
                    showOrganizer = false
                }) { Text("Lưu PDF mới") }
            },
            dismissButton = { TextButton(onClick = { showOrganizer = false }) { Text("Đóng") } }
        )
    }
}

@Composable
private fun PdfToolChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val g = LocalLiquidGlass.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) g.accentCyan.copy(alpha = 0.25f) else Color.Transparent)
            .border(1.dp, if (active) g.accentCyan else g.glassBorderBottom, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = if (active) g.accentCyan else g.textPrimary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 11.5.sp, color = if (active) g.accentCyan else g.textPrimary)
    }
}
