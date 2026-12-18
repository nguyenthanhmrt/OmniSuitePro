package com.omnisuite.pro.ui.screens

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnisuite.pro.data.FileRepository
import com.omnisuite.pro.media.ImageBatchFormat
import com.omnisuite.pro.media.PhotoAdjustments
import com.omnisuite.pro.media.PhotoCropRect
import com.omnisuite.pro.media.PhotoEditorEngine
import com.omnisuite.pro.media.PhotoFilterPreset
import com.omnisuite.pro.media.PhotoMarkupKind
import com.omnisuite.pro.media.PhotoMarkupStroke
import com.omnisuite.pro.media.PhotoTextOverlay
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.model.formatFileSize
import com.omnisuite.pro.model.formatShortDate
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LocalLiquidGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private data class PhotoEditSnapshot(
    val rotation90: Float = 0f,
    val straightenDeg: Float = 0f,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val crop: PhotoCropRect = PhotoCropRect(),
    val filter: PhotoFilterPreset = PhotoFilterPreset.ORIGINAL,
    val adjustments: PhotoAdjustments = PhotoAdjustments(),
    val strokes: List<PhotoMarkupStroke> = emptyList(),
    val texts: List<PhotoTextOverlay> = emptyList()
)

private enum class CropDragHandle { NONE, TL, TR, BL, BR, MOVE }

@Composable
fun ImageViewerScreen(
    initialItem: OmniFileItem,
    gallery: List<OmniFileItem>,
    repo: FileRepository,
    onToggleFavorite: (OmniFileItem) -> Unit = {},
    onDeleteToTrash: (OmniFileItem) -> Unit = {},
    onDeletePermanentDone: (OmniFileItem) -> Unit = {},
    onRenamePhoto: (OmniFileItem, String) -> Unit = { _, _ -> },
    onLockInVault: (OmniFileItem) -> Unit = {},
    onExportToPdf: (OmniFileItem) -> Unit = {},
    onPhotosChanged: () -> Unit = {},
    onClose: () -> Unit,
    onMessage: (String) -> Unit
) {
    val ctx = LocalContext.current
    val g = LocalLiquidGlass.current
    val scope = rememberCoroutineScope()

    val galleryItems = remember(gallery, initialItem) {
        mutableStateListOf<OmniFileItem>().apply {
            val base = gallery.ifEmpty { listOf(initialItem) }
            addAll(base)
        }
    }
    val initialPageIdx = remember(initialItem.id) {
        galleryItems.indexOfFirst { it.id == initialItem.id }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = initialPageIdx) { galleryItems.size.coerceAtLeast(1) }
    val currentItem = galleryItems.getOrNull(pagerState.currentPage) ?: initialItem

    // Bitmap cache for smooth 120Hz paging
    val bitmapCache = remember { mutableStateMapOf<String, Bitmap>() }
    var reloadNonce by remember { mutableIntStateOf(0) }

    // View mode zoom state
    var viewScale by remember(currentItem.id) { mutableFloatStateOf(1f) }
    var viewOffset by remember(currentItem.id) { mutableStateOf(Offset.Zero) }

    // Mode & Studio Editor State
    var isEditMode by remember { mutableStateOf(false) }
    var editTab by remember { mutableIntStateOf(0) } // 0=Cắt/Xoay, 1=Màu sắc, 2=Bộ lọc, 3=Vẽ/Che mờ, 4=Chèn chữ
    var editState by remember(currentItem.id) { mutableStateOf(PhotoEditSnapshot()) }
    val undoStack = remember(currentItem.id) { mutableStateListOf<PhotoEditSnapshot>() }
    val redoStack = remember(currentItem.id) { mutableStateListOf<PhotoEditSnapshot>() }
    var isComparingOriginal by remember { mutableStateOf(false) }

    // Markup live drawing state
    var markupKind by remember { mutableStateOf(PhotoMarkupKind.FREEHAND) }
    var markupColor by remember { mutableStateOf(Color(0xFFEF4444)) }
    var markupWidthRatio by remember { mutableFloatStateOf(0.010f) }
    var liveStrokePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }

    // Dialogs & Menus
    var showMoreMenu by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }
    var showAddTextDialog by remember { mutableStateOf(false) }
    var newOverlayText by remember { mutableStateOf("") }
    var newOverlayColor by remember { mutableStateOf(Color.White) }
    var newOverlayHasBg by remember { mutableStateOf(true) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var pendingDeleteItem by remember { mutableStateOf<OmniFileItem?>(null) }

    fun pushEdit(next: PhotoEditSnapshot, recordUndo: Boolean = true) {
        if (recordUndo && next != editState) {
            undoStack.add(editState)
            if (undoStack.size > 30) undoStack.removeAt(0)
            redoStack.clear()
        }
        editState = next
    }

    fun performUndo() {
        if (undoStack.isEmpty()) return
        redoStack.add(editState)
        editState = undoStack.removeAt(undoStack.lastIndex)
    }

    fun performRedo() {
        if (redoStack.isEmpty()) return
        undoStack.add(editState)
        editState = redoStack.removeAt(redoStack.lastIndex)
    }

    fun removeFromGalleryAndAdvance(removed: OmniFileItem) {
        val idx = galleryItems.indexOfFirst { it.id == removed.id }
        if (idx >= 0) {
            galleryItems.removeAt(idx)
            bitmapCache.remove(removed.id)
        }
        if (galleryItems.isEmpty()) {
            onClose()
        } else {
            val target = idx.coerceIn(0, galleryItems.lastIndex)
            scope.launch { pagerState.scrollToPage(target) }
        }
    }

    // Android 11+ MediaStore.createDeleteRequest launcher
    val mediaDeleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        val item = pendingDeleteItem
        pendingDeleteItem = null
        if (res.resultCode == Activity.RESULT_OK && item != null) {
            onDeletePermanentDone(item)
            removeFromGalleryAndAdvance(item)
            onMessage("Đã xóa ảnh: ${item.name}")
        } else {
            onMessage("Đã hủy xóa ảnh")
        }
    }

    // Helper to decode photo bitmap safely
    suspend fun loadBitmapFor(item: OmniFileItem): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val localFile = if (item.path.isNotBlank() && File(item.path).exists()) File(item.path) else null
            if (localFile != null) {
                BitmapFactory.decodeFile(localFile.absolutePath, opts)
                val sample = (maxOf(opts.outWidth, opts.outHeight) / 2048).coerceAtLeast(1)
                BitmapFactory.decodeFile(localFile.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
            } else if (!item.uriString.isNullOrBlank()) {
                val uri = Uri.parse(item.uriString)
                ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                val sample = (maxOf(opts.outWidth, opts.outHeight) / 2048).coerceAtLeast(1)
                ctx.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
                }
            } else null
        }.getOrNull()
    }

    // Preload current + neighbor photos for buttery 120Hz swiping
    LaunchedEffect(currentItem.id, reloadNonce) {
        val idx = pagerState.currentPage
        val toLoad = listOfNotNull(
            galleryItems.getOrNull(idx),
            galleryItems.getOrNull(idx + 1),
            galleryItems.getOrNull(idx - 1)
        )
        toLoad.forEach { itItem ->
            if (bitmapCache[itItem.id] == null) {
                val bmp = loadBitmapFor(itItem)
                if (bmp != null) {
                    if (bitmapCache.size >= 7) {
                        val evict = bitmapCache.keys.firstOrNull { k -> toLoad.none { it.id == k } }
                        if (evict != null) bitmapCache.remove(evict)
                    }
                    bitmapCache[itItem.id] = bmp
                }
            }
        }
    }

    val currentBitmap = bitmapCache[currentItem.id]
    val liveColorFilter = remember(editState.filter, editState.adjustments, isComparingOriginal) {
        if (isComparingOriginal) null else PhotoEditorEngine.buildComposeColorFilter(editState.filter, editState.adjustments)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05070C))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (!isEditMode) {
            // ================= VIEW MODE (120Hz HORIZONTAL PAGER + ZOOM + DELETE) =================
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = viewScale <= 1.05f,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val pageItem = galleryItems.getOrNull(page) ?: return@HorizontalPager
                val pageBmp = bitmapCache[pageItem.id]
                LaunchedEffect(pageItem.id, reloadNonce) {
                    if (bitmapCache[pageItem.id] == null) {
                        loadBitmapFor(pageItem)?.let { bitmapCache[pageItem.id] = it }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(pageItem.id) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                if (zoom != 1f || viewScale > 1.05f) {
                                    viewScale = (viewScale * zoom).coerceIn(1f, 5f)
                                    viewOffset = if (viewScale > 1.05f) viewOffset + pan else Offset.Zero
                                }
                            }
                        }
                        .pointerInput(pageItem.id) {
                            detectTapGestures(onDoubleTap = {
                                if (viewScale > 1.2f) {
                                    viewScale = 1f
                                    viewOffset = Offset.Zero
                                } else {
                                    viewScale = 2.6f
                                }
                            })
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (pageBmp != null) {
                        Image(
                            bitmap = pageBmp.asImageBitmap(),
                            contentDescription = pageItem.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = viewScale,
                                    scaleY = viewScale,
                                    translationX = viewOffset.x,
                                    translationY = viewOffset.y
                                )
                        )
                    } else {
                        CircularProgressIndicator(color = g.accentCyan)
                    }
                }
            }

            // View Mode Top Translucent Bar
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Color(0x9904060B))
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Đóng", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(currentItem.name, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${pagerState.currentPage + 1}/${galleryItems.size} • ${formatFileSize(currentItem.sizeBytes)}", color = Color(0xFFCBD5E1), fontSize = 11.sp)
                }
                IconButton(onClick = { onToggleFavorite(currentItem) }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (currentItem.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = "Yêu thích",
                        tint = if (currentItem.isFavorite) g.accentAmber else Color.White
                    )
                }
                Box {
                    IconButton(onClick = { showMoreMenu = true }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Thêm", tint = Color.White)
                    }
                    DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, null, tint = g.accentCyan) },
                            text = { Text("Đổi tên ảnh") },
                            onClick = {
                                showMoreMenu = false
                                renameText = currentItem.name.substringBeforeLast('.')
                                showRenameDialog = true
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Wallpaper, null, tint = g.accentViolet) },
                            text = { Text("Đặt làm hình nền") },
                            onClick = {
                                showMoreMenu = false
                                scope.launch {
                                    repo.setWallpaperFromItem(currentItem)
                                        .onSuccess { onMessage("Đã đặt ảnh làm hình nền") }
                                        .onFailure { onMessage("Lỗi đặt hình nền: ${it.message}") }
                                }
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null, tint = Color(0xFFEF4444)) },
                            text = { Text("Xuất ảnh sang PDF A4") },
                            onClick = {
                                showMoreMenu = false
                                onExportToPdf(currentItem)
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Lock, null, tint = g.accentAmber) },
                            text = { Text("Khóa vào Kho Bảo Mật AES-256") },
                            onClick = {
                                showMoreMenu = false
                                onLockInVault(currentItem)
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Info, null, tint = g.accentEmerald) },
                            text = { Text("Chi tiết & Kích thước ảnh") },
                            onClick = { showMoreMenu = false; showInfoDialog = true }
                        )
                    }
                }
            }

            // View Mode Bottom Action Pill Bar (Edit, Share, Delete)
            GlassCard(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                cornerRadius = 22.dp,
                strong = true
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ViewerActionBtn(Icons.Rounded.Edit, "Sửa ảnh", g.accentCyan) {
                        editState = PhotoEditSnapshot()
                        undoStack.clear()
                        redoStack.clear()
                        editTab = 0
                        isEditMode = true
                    }
                    ViewerActionBtn(Icons.Rounded.Share, "Chia sẻ", Color.White) {
                        repo.shareFile(currentItem)
                    }
                    ViewerActionBtn(Icons.Rounded.PictureAsPdf, "Ra PDF", g.accentViolet) {
                        onExportToPdf(currentItem)
                    }
                    ViewerActionBtn(Icons.Rounded.Delete, "Xóa ảnh", g.accentRose) {
                        showDeleteDialog = true
                    }
                }
            }
        } else {
            // ================= PHOTO STUDIO EDIT MODE =================
            Column(modifier = Modifier.fillMaxSize()) {
                // Studio Top Bar (Back/Cancel, Undo/Redo, Before/After Compare, Save)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xCC070B14))
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { isEditMode = false }) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Thoát sửa", tint = Color.White)
                    }
                    Text("Studio Sửa Ảnh", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    IconButton(enabled = undoStack.isNotEmpty(), onClick = { performUndo() }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Undo, contentDescription = "Hoàn tác", tint = if (undoStack.isNotEmpty()) Color.White else Color.Gray, modifier = Modifier.size(19.dp))
                    }
                    IconButton(enabled = redoStack.isNotEmpty(), onClick = { performRedo() }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Redo, contentDescription = "Làm lại", tint = if (redoStack.isNotEmpty()) Color.White else Color.Gray, modifier = Modifier.size(19.dp))
                    }
                    // Press-and-hold Before/After compare button
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isComparingOriginal) g.accentAmber.copy(alpha = 0.35f) else Color(0x28FFFFFF))
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        isComparingOriginal = true
                                        tryAwaitRelease()
                                        isComparingOriginal = false
                                    }
                                )
                            }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Compare, contentDescription = "So sánh gốc", tint = g.accentAmber, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Gốc", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        enabled = !isSaving && currentBitmap != null,
                        onClick = { showSaveDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = g.accentCyan, contentColor = Color(0xFF04101B)),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Lưu", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Interactive Photo Canvas
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (currentBitmap == null) {
                        CircularProgressIndicator(color = g.accentCyan)
                    } else {
                        val is90Turned = (editState.rotation90.toInt() % 180) != 0
                        val aspect = if (is90Turned) {
                            (currentBitmap.height.toFloat() / currentBitmap.width.coerceAtLeast(1)).coerceIn(0.42f, 2.2f)
                        } else {
                            (currentBitmap.width.toFloat() / currentBitmap.height.coerceAtLeast(1)).coerceIn(0.42f, 2.2f)
                        }

                        var activeCropHandle by remember { mutableStateOf(CropDragHandle.NONE) }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.95f)
                                .aspectRatio(aspect)
                                .onSizeChanged { canvasSize = it }
                                .pointerInput(editTab, markupKind, markupColor, markupWidthRatio, isComparingOriginal) {
                                    if (isComparingOriginal) return@pointerInput
                                    when (editTab) {
                                        0 -> { // Interactive 4-corner Crop Box dragging
                                            detectDragGestures(
                                                onDragStart = { start ->
                                                    val w = canvasSize.width.coerceAtLeast(1).toFloat()
                                                    val h = canvasSize.height.coerceAtLeast(1).toFloat()
                                                    val nx = start.x / w
                                                    val ny = start.y / h
                                                    val c = editState.crop
                                                    val threshold = 0.11f
                                                    activeCropHandle = when {
                                                        hypot(nx - c.left, ny - c.top) < threshold -> CropDragHandle.TL
                                                        hypot(nx - c.right, ny - c.top) < threshold -> CropDragHandle.TR
                                                        hypot(nx - c.left, ny - c.bottom) < threshold -> CropDragHandle.BL
                                                        hypot(nx - c.right, ny - c.bottom) < threshold -> CropDragHandle.BR
                                                        nx in c.left..c.right && ny in c.top..c.bottom -> CropDragHandle.MOVE
                                                        else -> CropDragHandle.NONE
                                                    }
                                                },
                                                onDrag = { change, drag ->
                                                    change.consume()
                                                    if (activeCropHandle == CropDragHandle.NONE) return@detectDragGestures
                                                    val dx = drag.x / canvasSize.width.coerceAtLeast(1).toFloat()
                                                    val dy = drag.y / canvasSize.height.coerceAtLeast(1).toFloat()
                                                    val c = editState.crop
                                                    val nextCrop = when (activeCropHandle) {
                                                        CropDragHandle.TL -> c.copy(left = (c.left + dx).coerceIn(0f, c.right - 0.12f), top = (c.top + dy).coerceIn(0f, c.bottom - 0.12f))
                                                        CropDragHandle.TR -> c.copy(right = (c.right + dx).coerceIn(c.left + 0.12f, 1f), top = (c.top + dy).coerceIn(0f, c.bottom - 0.12f))
                                                        CropDragHandle.BL -> c.copy(left = (c.left + dx).coerceIn(0f, c.right - 0.12f), bottom = (c.bottom + dy).coerceIn(c.top + 0.12f, 1f))
                                                        CropDragHandle.BR -> c.copy(right = (c.right + dx).coerceIn(c.left + 0.12f, 1f), bottom = (c.bottom + dy).coerceIn(c.top + 0.12f, 1f))
                                                        CropDragHandle.MOVE -> {
                                                            val cw = c.right - c.left
                                                            val ch = c.bottom - c.top
                                                            val nl = (c.left + dx).coerceIn(0f, 1f - cw)
                                                            val nt = (c.top + dy).coerceIn(0f, 1f - ch)
                                                            PhotoCropRect(nl, nt, nl + cw, nt + ch)
                                                        }
                                                        CropDragHandle.NONE -> c
                                                    }
                                                    editState = editState.copy(crop = nextCrop)
                                                },
                                                onDragEnd = { activeCropHandle = CropDragHandle.NONE }
                                            )
                                        }
                                        3 -> { // Markup Drawing / Mosaic Blur Brush
                                            detectDragGestures(
                                                onDragStart = { start ->
                                                    val nx = (start.x / canvasSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                    val ny = (start.y / canvasSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                    liveStrokePoints = listOf(nx to ny)
                                                },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    val nx = (change.position.x / canvasSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                    val ny = (change.position.y / canvasSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                    liveStrokePoints = liveStrokePoints + (nx to ny)
                                                },
                                                onDragEnd = {
                                                    if (liveStrokePoints.size >= 2) {
                                                        val st = PhotoMarkupStroke(
                                                            kind = markupKind,
                                                            points = liveStrokePoints,
                                                            colorArgb = markupColor.toArgb(),
                                                            widthRatio = markupWidthRatio
                                                        )
                                                        pushEdit(editState.copy(strokes = editState.strokes + st))
                                                    }
                                                    liveStrokePoints = emptyList()
                                                }
                                            )
                                        }
                                    }
                                }
                        ) {
                            Image(
                                bitmap = currentBitmap.asImageBitmap(),
                                contentDescription = currentItem.name,
                                contentScale = ContentScale.FillBounds,
                                colorFilter = liveColorFilter,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        rotationZ = if (isComparingOriginal) 0f else (editState.rotation90 + editState.straightenDeg),
                                        scaleX = if (!isComparingOriginal && editState.flipH) -1f else 1f,
                                        scaleY = if (!isComparingOriginal && editState.flipV) -1f else 1f
                                    )
                            )

                            // Live Markup & Crop Box Overlay Canvas
                            if (!isComparingOriginal) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val h = size.height
                                    val minSide = min(w, h)

                                    val allStrokes = if (liveStrokePoints.size >= 2) {
                                        editState.strokes + PhotoMarkupStroke(
                                            kind = markupKind,
                                            points = liveStrokePoints,
                                            colorArgb = markupColor.toArgb(),
                                            widthRatio = markupWidthRatio
                                        )
                                    } else editState.strokes

                                    allStrokes.forEach { st ->
                                        if (st.points.size < 2) return@forEach
                                        val pxW = (st.widthRatio * minSide).coerceAtLeast(4f)
                                        val p0 = st.points.first()
                                        val pLast = st.points.last()
                                        when (st.kind) {
                                            PhotoMarkupKind.MOSAIC_BLUR -> {
                                                val tile = (minSide / 26f).coerceIn(10f, 26f)
                                                st.points.forEachIndexed { idx, (nx, ny) ->
                                                    val cx = nx * w
                                                    val cy = ny * h
                                                    val shade = if (idx % 2 == 0) Color(0xDD94A3B8) else Color(0xDD475569)
                                                    drawRoundRect(
                                                        color = shade,
                                                        topLeft = Offset(cx - tile * 0.7f, cy - tile * 0.7f),
                                                        size = Size(tile * 1.4f, tile * 1.4f),
                                                        cornerRadius = CornerRadius(3f, 3f)
                                                    )
                                                }
                                            }
                                            PhotoMarkupKind.FREEHAND -> {
                                                val path = Path().apply {
                                                    moveTo(p0.first * w, p0.second * h)
                                                    st.points.drop(1).forEach { lineTo(it.first * w, it.second * h) }
                                                }
                                                drawPath(path, Color(st.colorArgb), style = Stroke(pxW, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                            }
                                            PhotoMarkupKind.RECT -> {
                                                drawRoundRect(
                                                    color = Color(st.colorArgb),
                                                    topLeft = Offset(min(p0.first, pLast.first) * w, min(p0.second, pLast.second) * h),
                                                    size = Size(kotlin.math.abs(pLast.first - p0.first) * w, kotlin.math.abs(pLast.second - p0.second) * h),
                                                    cornerRadius = CornerRadius(pxW, pxW),
                                                    style = Stroke(pxW)
                                                )
                                            }
                                            PhotoMarkupKind.OVAL -> {
                                                drawOval(
                                                    color = Color(st.colorArgb),
                                                    topLeft = Offset(min(p0.first, pLast.first) * w, min(p0.second, pLast.second) * h),
                                                    size = Size(kotlin.math.abs(pLast.first - p0.first) * w, kotlin.math.abs(pLast.second - p0.second) * h),
                                                    style = Stroke(pxW)
                                                )
                                            }
                                            PhotoMarkupKind.ARROW -> {
                                                val sx = p0.first * w
                                                val sy = p0.second * h
                                                val ex = pLast.first * w
                                                val ey = pLast.second * h
                                                drawLine(Color(st.colorArgb), Offset(sx, sy), Offset(ex, ey), strokeWidth = pxW, cap = StrokeCap.Round)
                                                val ang = atan2((ey - sy).toDouble(), (ex - sx).toDouble())
                                                val head = (pxW * 4f).coerceAtLeast(22f)
                                                val a1 = ang - Math.PI / 6.0
                                                val a2 = ang + Math.PI / 6.0
                                                drawLine(Color(st.colorArgb), Offset(ex, ey), Offset((ex - head * cos(a1)).toFloat(), (ey - head * sin(a1)).toFloat()), strokeWidth = pxW, cap = StrokeCap.Round)
                                                drawLine(Color(st.colorArgb), Offset(ex, ey), Offset((ex - head * cos(a2)).toFloat(), (ey - head * sin(a2)).toFloat()), strokeWidth = pxW, cap = StrokeCap.Round)
                                            }
                                        }
                                    }

                                    // Interactive Crop Box Overlay (Visible on Tab 0 OR whenever cropped)
                                    val c = editState.crop
                                    if (editTab == 0 || !c.isFull()) {
                                        val cl = c.left * w
                                        val ct = c.top * h
                                        val cr = c.right * w
                                        val cb = c.bottom * h
                                        val cw = cr - cl
                                        val ch = cb - ct
                                        val maskColor = Color(0x99000000)
                                        // Dimmed outside regions
                                        drawRect(maskColor, Offset(0f, 0f), Size(w, ct))
                                        drawRect(maskColor, Offset(0f, cb), Size(w, h - cb))
                                        drawRect(maskColor, Offset(0f, ct), Size(cl, ch))
                                        drawRect(maskColor, Offset(cr, ct), Size(w - cr, ch))

                                        // Border & Rule of Thirds
                                        drawRect(Color(0xFF38BDF8), Offset(cl, ct), Size(cw, ch), style = Stroke(3f))
                                        if (editTab == 0) {
                                            val gridC = Color(0x77FFFFFF)
                                            drawLine(gridC, Offset(cl + cw / 3f, ct), Offset(cl + cw / 3f, cb), 1.5f)
                                            drawLine(gridC, Offset(cl + 2f * cw / 3f, ct), Offset(cl + 2f * cw / 3f, cb), 1.5f)
                                            drawLine(gridC, Offset(cl, ct + ch / 3f), Offset(cr, ct + ch / 3f), 1.5f)
                                            drawLine(gridC, Offset(cl, ct + 2f * ch / 3f), Offset(cr, ct + 2f * ch / 3f), 1.5f)
                                            // 4 Corner Handles
                                            listOf(Offset(cl, ct), Offset(cr, ct), Offset(cl, cb), Offset(cr, cb)).forEach { pt ->
                                                drawCircle(Color(0xFF38BDF8), radius = 14f, center = pt)
                                                drawCircle(Color.White, radius = 7f, center = pt)
                                            }
                                        }
                                    }
                                }

                                // Draggable Text Overlays
                                editState.texts.forEach { t ->
                                    Box(
                                        modifier = Modifier
                                            .offset {
                                                IntOffset(
                                                    x = ((t.xRatio * canvasSize.width) - 55).toInt(),
                                                    y = ((t.yRatio * canvasSize.height) - 20).toInt()
                                                )
                                            }
                                            .pointerInput(t.id) {
                                                detectDragGestures { change, drag ->
                                                    change.consume()
                                                    val nx = (t.xRatio + drag.x / canvasSize.width.coerceAtLeast(1)).coerceIn(0.05f, 0.95f)
                                                    val ny = (t.yRatio + drag.y / canvasSize.height.coerceAtLeast(1)).coerceIn(0.05f, 0.95f)
                                                    editState = editState.copy(
                                                        texts = editState.texts.map { if (it.id == t.id) it.copy(xRatio = nx, yRatio = ny) else it }
                                                    )
                                                }
                                            }
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(t.bgArgb?.let { Color(it) } ?: Color.Transparent)
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(t.text, color = Color(t.colorArgb), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                // Studio Bottom Controls Panel
                GlassCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    cornerRadius = 20.dp,
                    strong = true
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Active Tab Panel Content
                        when (editTab) {
                            0 -> { // Cắt & Xoay
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        "Tự do" to null,
                                        "1:1" to 1f,
                                        "3:4" to 0.75f,
                                        "4:3" to 1.333f,
                                        "9:16" to 0.5625f,
                                        "16:9" to 1.777f,
                                        "A4" to 0.707f
                                    ).forEach { (lbl, ratio) ->
                                        StudioChip(lbl, false) {
                                            val nextCrop = if (ratio == null) {
                                                PhotoCropRect()
                                            } else {
                                                val bmpW = currentBitmap?.width?.toFloat() ?: 1f
                                                val bmpH = currentBitmap?.height?.toFloat() ?: 1f
                                                val curR = bmpW / bmpH.coerceAtLeast(1f)
                                                if (curR > ratio) {
                                                    val fracW = (ratio / curR).coerceIn(0.2f, 1f)
                                                    val pad = (1f - fracW) / 2f
                                                    PhotoCropRect(pad, 0f, 1f - pad, 1f)
                                                } else {
                                                    val fracH = (curR / ratio).coerceIn(0.2f, 1f)
                                                    val pad = (1f - fracH) / 2f
                                                    PhotoCropRect(0f, pad, 1f, 1f - pad)
                                                }
                                            }
                                            pushEdit(editState.copy(crop = nextCrop))
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StudioChip("Xoay 90°", false) { pushEdit(editState.copy(rotation90 = (editState.rotation90 + 90f) % 360f)) }
                                    StudioChip("Lật ngang", editState.flipH) { pushEdit(editState.copy(flipH = !editState.flipH)) }
                                    StudioChip("Lật dọc", editState.flipV) { pushEdit(editState.copy(flipV = !editState.flipV)) }
                                    StudioChip("Đặt lại", false) { pushEdit(editState.copy(crop = PhotoCropRect(), rotation90 = 0f, straightenDeg = 0f, flipH = false, flipV = false)) }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Nghiêng ${editState.straightenDeg.roundToInt()}°", fontSize = 11.sp, color = Color(0xFFCBD5E1), modifier = Modifier.width(74.dp))
                                    Slider(
                                        value = editState.straightenDeg,
                                        onValueChange = { editState = editState.copy(straightenDeg = it) },
                                        valueRange = -45f..45f,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            1 -> { // Màu sắc & Ánh sáng
                                var adjParam by remember { mutableIntStateOf(0) }
                                val labels = listOf("Độ sáng", "Tương phản", "Bão hòa", "Độ ấm", "Phơi sáng")
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    labels.forEachIndexed { idx, lbl ->
                                        StudioChip(lbl, adjParam == idx) { adjParam = idx }
                                    }
                                    StudioChip("Đặt lại", false) { pushEdit(editState.copy(adjustments = PhotoAdjustments())) }
                                }
                                val adj = editState.adjustments
                                when (adjParam) {
                                    0 -> SliderRow("Độ sáng", adj.brightness, -0.5f..0.5f) { editState = editState.copy(adjustments = adj.copy(brightness = it)) }
                                    1 -> SliderRow("Tương phản", adj.contrast, 0.5f..1.8f) { editState = editState.copy(adjustments = adj.copy(contrast = it)) }
                                    2 -> SliderRow("Bão hòa", adj.saturation, 0f..2f) { editState = editState.copy(adjustments = adj.copy(saturation = it)) }
                                    3 -> SliderRow("Độ ấm", adj.warmth, -0.4f..0.4f) { editState = editState.copy(adjustments = adj.copy(warmth = it)) }
                                    4 -> SliderRow("Phơi sáng", adj.exposure, -0.5f..0.5f) { editState = editState.copy(adjustments = adj.copy(exposure = it)) }
                                }
                            }

                            2 -> { // 10 Bộ lọc màu
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PhotoFilterPreset.entries.forEach { preset ->
                                        StudioChip(preset.labelVi, editState.filter == preset) {
                                            pushEdit(editState.copy(filter = preset))
                                        }
                                    }
                                }
                            }

                            3 -> { // Vẽ tay & Che mờ CCCD
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PhotoMarkupKind.entries.forEach { k ->
                                        StudioChip(k.labelVi, markupKind == k) { markupKind = k }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(Color(0xFFEF4444), Color(0xFFFACC15), Color(0xFF38BDF8), Color(0xFF10B981), Color.White, Color.Black).forEach { c ->
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(c)
                                                .border(if (markupColor == c) 2.dp else 1.dp, if (markupColor == c) g.accentCyan else Color.Gray, CircleShape)
                                                .clickable { markupColor = c }
                                        )
                                    }
                                    Slider(value = markupWidthRatio, onValueChange = { markupWidthRatio = it }, valueRange = 0.004f..0.024f, modifier = Modifier.weight(1f))
                                    if (editState.strokes.isNotEmpty()) {
                                        StudioChip("Xóa nét", false) { pushEdit(editState.copy(strokes = editState.strokes.dropLast(1))) }
                                    }
                                }
                            }

                            4 -> { // Chèn Chữ / Watermark
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(onClick = { newOverlayText = ""; showAddTextDialog = true }) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Thêm chữ lên ảnh", fontSize = 12.sp)
                                    }
                                    if (editState.texts.isNotEmpty()) {
                                        TextButton(onClick = { pushEdit(editState.copy(texts = editState.texts.dropLast(1))) }) {
                                            Text("Xóa chữ cuối", color = g.accentRose, fontSize = 12.sp)
                                        }
                                    }
                                }
                                Text("Mẹo: Chạm & kéo chữ trực tiếp trên ảnh để đặt đúng vị trí.", fontSize = 11.sp, color = Color(0xFF94A3B8))
                            }
                        }

                        // 5 Studio Mode Switcher Bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            StudioTabBtn(Icons.Rounded.Crop, "Cắt/Xoay", editTab == 0) { editTab = 0 }
                            StudioTabBtn(Icons.Rounded.Tune, "Màu sắc", editTab == 1) { editTab = 1 }
                            StudioTabBtn(Icons.Rounded.AutoFixHigh, "Bộ lọc", editTab == 2) { editTab = 2 }
                            StudioTabBtn(Icons.Rounded.BlurOn, "Vẽ/Che", editTab == 3) { editTab = 3 }
                            StudioTabBtn(Icons.Rounded.TextFields, "Chèn chữ", editTab == 4) { editTab = 4 }
                        }
                    }
                }
            }
        }
    }

    // Delete Photo Confirmation Dialog (Trash 30 days OR Permanent Delete with Scoped Storage support!)
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Xóa ảnh \"${currentItem.name}\"?") },
            text = {
                Text("Chọn chuyển vào Thùng rác (có thể khôi phục trong 30 ngày) hoặc xóa vĩnh viễn khỏi thiết bị.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = g.accentRose),
                    onClick = {
                        showDeleteDialog = false
                        val target = currentItem
                        scope.launch {
                            val deletedDirect = withContext(Dispatchers.IO) { repo.deleteFile(target) }
                            if (deletedDirect) {
                                onDeletePermanentDone(target)
                                removeFromGalleryAndAdvance(target)
                                onMessage("Đã xóa vĩnh viễn: ${target.name}")
                            } else {
                                val req = repo.buildMediaStoreDeleteRequest(listOf(target))
                                if (req != null) {
                                    pendingDeleteItem = target
                                    mediaDeleteLauncher.launch(IntentSenderRequest.Builder(req.intentSender).build())
                                } else {
                                    onMessage("Không có quyền xóa trực tiếp tệp này (hãy cấp quyền Quản lý tệp)")
                                }
                            }
                        }
                    }
                ) { Text("Xóa vĩnh viễn") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { showDeleteDialog = false }) { Text("Hủy") }
                    TextButton(onClick = {
                        showDeleteDialog = false
                        val target = currentItem
                        onDeleteToTrash(target)
                        removeFromGalleryAndAdvance(target)
                    }) { Text("Vào Thùng rác") }
                }
            }
        )
    }

    // Rename Photo Dialog
    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Đổi tên ảnh") },
            text = { OutlinedTextField(value = renameText, onValueChange = { renameText = it }, label = { Text("Tên mới") }, singleLine = true) },
            confirmButton = {
                Button(enabled = renameText.isNotBlank(), onClick = {
                    onRenamePhoto(currentItem, renameText)
                    showRenameDialog = false
                }) { Text("Đổi tên") }
            },
            dismissButton = { TextButton(onClick = { showRenameDialog = false }) { Text("Hủy") } }
        )
    }

    // Add Text Overlay Dialog
    if (showAddTextDialog) {
        AlertDialog(
            onDismissRequest = { showAddTextDialog = false },
            title = { Text("Chèn chữ / Watermark lên ảnh") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newOverlayText,
                        onValueChange = { newOverlayText = it },
                        label = { Text("Nội dung chữ") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(Color.White, Color(0xFFFACC15), Color(0xFF38BDF8), Color(0xFFEF4444), Color.Black).forEach { c ->
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(if (newOverlayColor == c) 2.dp else 1.dp, if (newOverlayColor == c) g.accentCyan else Color.Gray, CircleShape)
                                    .clickable { newOverlayColor = c }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Thêm nền tối mờ sau chữ", modifier = Modifier.weight(1f), fontSize = 13.sp)
                        Switch(checked = newOverlayHasBg, onCheckedChange = { newOverlayHasBg = it })
                    }
                }
            },
            confirmButton = {
                Button(enabled = newOverlayText.isNotBlank(), onClick = {
                    val overlay = PhotoTextOverlay(
                        text = newOverlayText.trim(),
                        colorArgb = newOverlayColor.toArgb(),
                        bgArgb = if (newOverlayHasBg) android.graphics.Color.parseColor("#B30F172A") else null
                    )
                    pushEdit(editState.copy(texts = editState.texts + overlay))
                    showAddTextDialog = false
                }) { Text("Chèn") }
            },
            dismissButton = { TextButton(onClick = { showAddTextDialog = false }) { Text("Hủy") } }
        )
    }

    // Pro Save Options Dialog (Copy vs Overwrite Original, Format, Quality, Resize, Strip EXIF)
    if (showSaveDialog) {
        var overwriteOriginal by remember { mutableStateOf(false) }
        var outFormat by remember { mutableStateOf(ImageBatchFormat.JPEG) }
        var quality by remember { mutableFloatStateOf(92f) }
        var maxDim by remember { mutableIntStateOf(0) }
        var stripExif by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Lưu ảnh đã chỉnh sửa") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { overwriteOriginal = false }) {
                        RadioButton(selected = !overwriteOriginal, onClick = { overwriteOriginal = false })
                        Text("Lưu bản sao mới (Documents/OmniSuitePro)")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { overwriteOriginal = true }) {
                        RadioButton(selected = overwriteOriginal, onClick = { overwriteOriginal = true })
                        Text("Ghi đè trực tiếp lên ảnh gốc")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ImageBatchFormat.entries.forEach { f ->
                            StudioChip(f.ext.uppercase(), outFormat == f) { outFormat = f }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "Gốc", 1920 to "1920px", 1280 to "1280px", 800 to "800px").forEach { (d, lbl) ->
                            StudioChip(lbl, maxDim == d) { maxDim = d }
                        }
                    }
                    Text("Chất lượng nén: ${quality.toInt()}%", fontSize = 12.sp)
                    Slider(value = quality, onValueChange = { quality = it }, valueRange = 50f..100f)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Xóa dữ liệu vị trí GPS / EXIF bảo mật", fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Switch(checked = stripExif, onCheckedChange = { stripExif = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val src = currentBitmap ?: return@Button
                    showSaveDialog = false
                    scope.launch {
                        isSaving = true
                        val rendered = withContext(Dispatchers.Default) {
                            PhotoEditorEngine.renderEditedBitmap(
                                src = src,
                                rotation90 = editState.rotation90,
                                straightenDeg = editState.straightenDeg,
                                flipH = editState.flipH,
                                flipV = editState.flipV,
                                crop = editState.crop,
                                filter = editState.filter,
                                adjustments = editState.adjustments,
                                strokes = editState.strokes,
                                texts = editState.texts,
                                maxDimPx = maxDim
                            )
                        }
                        val targetFile = if (overwriteOriginal && currentItem.path.isNotBlank() && File(currentItem.path).canWrite()) {
                            File(currentItem.path)
                        } else {
                            File(repo.getWorkspaceDir(), "${currentItem.name.substringBeforeLast('.')}_edit_${System.currentTimeMillis() % 10000}.${outFormat.ext}")
                        }
                        val res = PhotoEditorEngine.saveBitmapToFile(ctx, rendered, targetFile, outFormat, quality.toInt())
                        rendered.recycle()
                        res.onSuccess { saved ->
                            if (overwriteOriginal) {
                                bitmapCache.remove(currentItem.id)
                                reloadNonce++
                            }
                            onPhotosChanged()
                            isEditMode = false
                            onMessage(if (overwriteOriginal) "Đã lưu ghi đè: ${saved.name}" else "Đã lưu bản sao: ${saved.name}")
                        }.onFailure { err ->
                            onMessage("Lỗi lưu ảnh: ${err.message}")
                        }
                        isSaving = false
                    }
                }) { Text("Xuất & Lưu") }
            },
            dismissButton = { TextButton(onClick = { showSaveDialog = false }) { Text("Hủy") } }
        )
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = { Text("Chi tiết hình ảnh") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Tên tệp: ${currentItem.name}")
                    Text("Kích thước: ${currentBitmap?.width ?: currentItem.width} × ${currentBitmap?.height ?: currentItem.height} px")
                    Text("Dung lượng: ${formatFileSize(currentItem.sizeBytes)}")
                    Text("Định dạng: ${currentItem.extension.uppercase()}")
                    Text("Ngày sửa: ${formatShortDate(currentItem.lastModified)}")
                    if (currentItem.path.isNotBlank()) Text("Đường dẫn: ${currentItem.path}", fontSize = 12.sp)
                }
            },
            confirmButton = { TextButton(onClick = { showInfoDialog = false }) { Text("Đóng") } }
        )
    }
}

@Composable
private fun ViewerActionBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 11.sp, color = tint, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun StudioTabBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val g = LocalLiquidGlass.current
    val tint = if (selected) g.accentCyan else Color(0xFF94A3B8)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) g.accentCyan.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(19.dp))
        Text(label, fontSize = 10.sp, color = tint, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun StudioChip(label: String, active: Boolean, onClick: () -> Unit) {
    val g = LocalLiquidGlass.current
    Text(
        text = label,
        fontSize = 11.5.sp,
        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
        color = if (active) g.accentCyan else Color.White,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) g.accentCyan.copy(alpha = 0.25f) else Color(0x28FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

@Composable
private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 11.5.sp, color = Color(0xFFCBD5E1), modifier = Modifier.width(74.dp))
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
    }
}
