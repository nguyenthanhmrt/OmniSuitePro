package com.omnisuite.pro.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SaveAs
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.South
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.ZoomIn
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnisuite.pro.data.BackupAndHistoryManager
import com.omnisuite.pro.data.DocVersionSnapshot
import com.omnisuite.pro.data.FileRepository
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.model.formatFileSize
import com.omnisuite.pro.model.formatShortDate
import com.omnisuite.pro.office.CellAlign
import com.omnisuite.pro.office.CellNumberFormat
import com.omnisuite.pro.office.CellStyle
import com.omnisuite.pro.office.SheetModel
import com.omnisuite.pro.office.WorkbookModel
import com.omnisuite.pro.office.XlsxEngine
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LiquidGlassBackdrop
import com.omnisuite.pro.ui.theme.LocalLiquidGlass
import kotlinx.coroutines.launch
import java.io.File
import java.text.NumberFormat
import java.util.Locale

@Composable
fun XlsxEditorScreen(
    fileItem: OmniFileItem,
    repo: FileRepository,
    backupManager: BackupAndHistoryManager? = null,
    onClose: () -> Unit,
    onMessage: (String) -> Unit
) {
    val g = LocalLiquidGlass.current
    val scope = rememberCoroutineScope()

    var workingFile by remember { mutableStateOf<File?>(null) }
    var workbook by remember { mutableStateOf<WorkbookModel?>(null) }
    var activeSheetIdx by remember { mutableIntStateOf(0) }
    var selectedCell by remember { mutableStateOf(0 to 0) }
    var isLoading by remember { mutableStateOf(true) }
    var isEditMode by remember { mutableStateOf(false) }
    var hasUnsaved by remember { mutableStateOf(false) }
    var gridScale by remember { mutableFloatStateOf(1.0f) }

    // Collapsible 3-Tab Edit Dock (0=Định dạng, 1=Hàng/Cột, 2=Ô & Công thức)
    var activeEditTab by remember { mutableIntStateOf(0) }
    var dockExpanded by remember { mutableStateOf(true) }

    // Undo / Redo stacks
    val undoStack = remember { mutableStateListOf<WorkbookModel>() }
    val redoStack = remember { mutableStateListOf<WorkbookModel>() }

    // Pro toggles & clipboard
    var formatVnd by remember { mutableStateOf(false) }
    var freezeHeaderRow by remember { mutableStateOf(true) }
    var sortAscending by remember { mutableStateOf(true) }
    var clipboardVal by remember { mutableStateOf<String?>(null) }
    var clipboardStyle by remember { mutableStateOf<CellStyle?>(null) }

    // Dialogs & Menus
    var showMoreMenu by remember { mutableStateOf(false) }
    var showChartDialog by remember { mutableStateOf(false) }
    var showFormulaCatalog by remember { mutableStateOf(false) }
    var showSearchDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showSheetMenu by remember { mutableStateOf(false) }
    var renameSheetInput by remember { mutableStateOf("") }
    var showSaveAsDialog by remember { mutableStateOf(false) }
    var saveAsName by remember { mutableStateOf(fileItem.name.substringBeforeLast('.') + "_copy") }
    var showVersionHistory by remember { mutableStateOf(false) }
    var versionSnapshots by remember { mutableStateOf<List<DocVersionSnapshot>>(emptyList()) }

    fun commitWorkbook(next: WorkbookModel, recordUndo: Boolean = true) {
        val cur = workbook
        if (recordUndo && cur != null && cur != next) {
            undoStack.add(cur)
            if (undoStack.size > 30) undoStack.removeAt(0)
            redoStack.clear()
        }
        workbook = next
        hasUnsaved = true
    }

    fun performUndo() {
        val cur = workbook ?: return
        if (undoStack.isEmpty()) return
        redoStack.add(cur)
        workbook = undoStack.removeAt(undoStack.lastIndex)
        activeSheetIdx = activeSheetIdx.coerceIn(0, (workbook?.sheets?.lastIndex ?: 0).coerceAtLeast(0))
        hasUnsaved = true
    }

    fun performRedo() {
        val cur = workbook ?: return
        if (redoStack.isEmpty()) return
        undoStack.add(cur)
        workbook = redoStack.removeAt(redoStack.lastIndex)
        activeSheetIdx = activeSheetIdx.coerceIn(0, (workbook?.sheets?.lastIndex ?: 0).coerceAtLeast(0))
        hasUnsaved = true
    }

    LaunchedEffect(fileItem.id) {
        isLoading = true
        val local = repo.ensureLocalFile(fileItem)
        workingFile = local
        if (local != null) {
            XlsxEngine.load(local).onSuccess { wb ->
                workbook = wb
            }.onFailure {
                onMessage("Không thể đọc bảng tính: ${it.message}")
                workbook = XlsxEngine.createDefaultTemplate(fileItem.name.substringBeforeLast('.'))
            }
        }
        isLoading = false
    }

    val currentSheet = workbook?.sheets?.getOrNull(activeSheetIdx)

    fun updateActiveSheet(recordUndo: Boolean = true, transform: (SheetModel) -> SheetModel) {
        val wb = workbook ?: return
        val updatedSheets = wb.sheets.mapIndexed { idx, s -> if (idx == activeSheetIdx) transform(s) else s }
        commitWorkbook(wb.copy(sheets = updatedSheets), recordUndo = recordUndo)
    }

    fun updateCell(row: Int, col: Int, value: String, recordUndo: Boolean = false) {
        updateActiveSheet(recordUndo = recordUndo) { s ->
            val map = s.cells.toMutableMap()
            if (value.isEmpty()) map.remove(row to col) else map[row to col] = value
            s.copy(cells = map)
        }
    }

    fun updateSelectedStyle(transform: (CellStyle) -> CellStyle) {
        updateActiveSheet(recordUndo = true) { s ->
            val cur = s.styles[selectedCell] ?: CellStyle()
            val map = s.styles.toMutableMap()
            map[selectedCell] = transform(cur)
            s.copy(styles = map)
        }
    }

    fun fillDownFiveRows() {
        val s = currentSheet ?: return
        val srcVal = s.cells[selectedCell]
        if (srcVal.isNullOrEmpty()) {
            onMessage("Ô đang chọn trống")
            return
        }
        val srcStyle = s.styles[selectedCell]
        updateActiveSheet(recordUndo = true) { sh ->
            val cells = sh.cells.toMutableMap()
            val styles = sh.styles.toMutableMap()
            val maxR = (selectedCell.first + 5).coerceAtMost(sh.rowCount - 1)
            for (r in (selectedCell.first + 1)..maxR) {
                val delta = r - selectedCell.first
                cells[r to selectedCell.second] = if (srcVal.startsWith("=")) {
                    XlsxEngine.shiftFormulaRow(srcVal, delta)
                } else srcVal
                if (srcStyle != null) styles[r to selectedCell.second] = srcStyle
            }
            sh.copy(cells = cells, styles = styles)
        }
        onMessage("Đã điền nhanh xuống 5 hàng (tự dịch công thức)")
    }

    fun sortSelectedColumn() {
        val sheet = currentSheet ?: return
        val col = selectedCell.second
        val maxRow = sheet.cells.keys.maxOfOrNull { it.first } ?: return
        if (maxRow < 2) return
        val dataRows = (1..maxRow).map { r ->
            val rowCells = sheet.cells.filterKeys { it.first == r }.mapKeys { it.key.second }
            val rowStyles = sheet.styles.filterKeys { it.first == r }.mapKeys { it.key.second }
            val sortKey = XlsxEngine.evaluateCell(sheet, r, col)
            Triple(sortKey, rowCells, rowStyles)
        }.filter { it.second.isNotEmpty() }

        val sorted = if (sortAscending) {
            dataRows.sortedWith(compareBy<Triple<String, Map<Int, String>, Map<Int, CellStyle>>> { it.first.toDoubleOrNull() ?: Double.MAX_VALUE }.thenBy { it.first.lowercase() })
        } else {
            dataRows.sortedWith(compareByDescending<Triple<String, Map<Int, String>, Map<Int, CellStyle>>> { it.first.toDoubleOrNull() ?: Double.MIN_VALUE }.thenByDescending { it.first.lowercase() })
        }
        sortAscending = !sortAscending

        updateActiveSheet(recordUndo = true) { sh ->
            val newCells = sh.cells.filterKeys { it.first == 0 }.toMutableMap()
            val newStyles = sh.styles.filterKeys { it.first == 0 }.toMutableMap()
            sorted.forEachIndexed { idx, (_, rCells, rStyles) ->
                rCells.forEach { (cIdx, v) -> newCells[(idx + 1) to cIdx] = v }
                rStyles.forEach { (cIdx, st) -> newStyles[(idx + 1) to cIdx] = st }
            }
            sh.copy(cells = newCells, styles = newStyles)
        }
        onMessage("Đã sắp xếp cột ${XlsxEngine.colIndexToLetters(col)} (${if (!sortAscending) "tăng dần" else "giảm dần"})")
    }

    fun addSheet() {
        val wb = workbook ?: return
        val nextNum = wb.sheets.size + 1
        val updated = wb.copy(sheets = wb.sheets + SheetModel("Sheet $nextNum", 25, 10, emptyMap()))
        commitWorkbook(updated)
        activeSheetIdx = updated.sheets.lastIndex
        selectedCell = 0 to 0
    }

    // Track last edited cell so typing records a clean Undo snapshot once per cell edit session
    var lastUndoCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    fun saveToFile(target: File, syncOriginal: Boolean = false) {
        val wb = workbook ?: return
        scope.launch {
            if (target.exists()) {
                backupManager?.recordSnapshot(fileItem.id, target)
            }
            XlsxEngine.save(target, wb).onSuccess { saved ->
                workingFile = saved
                hasUnsaved = false
                val msg = if (syncOriginal) repo.syncSavedFileBack(fileItem, saved) else "Đã lưu ${saved.name}"
                onMessage(msg)
            }.onFailure { onMessage("Lỗi lưu bảng tính: ${it.message}") }
        }
    }

    fun saveWorkbook() {
        val wb = workbook ?: return
        val base = workingFile ?: File(repo.getWorkspaceDir(), "${wb.title}.xlsx")
        val target = if (base.extension.lowercase() in setOf("xlsx", "csv")) base else File(repo.getWorkspaceDir(), "${wb.title}.xlsx")
        saveToFile(target, syncOriginal = true)
    }

    fun exportPdf() {
        val wb = workbook ?: return
        scope.launch {
            val outPdf = File(repo.getWorkspaceDir(), "${wb.title}_sheet.pdf")
            XlsxEngine.exportToPdf(wb, outPdf, globalVnd = formatVnd)
                .onSuccess { onMessage("Đã xuất PDF: ${it.name}") }
                .onFailure { onMessage("Lỗi xuất PDF: ${it.message}") }
        }
    }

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
                            Key.S -> { saveWorkbook(); true }
                            Key.Z -> { performUndo(); true }
                            Key.Y -> { performRedo(); true }
                            Key.F -> { showSearchDialog = true; true }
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
                        text = fileItem.name + if (hasUnsaved) " *" else "",
                        style = MaterialTheme.typography.titleMedium,
                        color = g.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = (currentSheet?.name ?: "Excel") + " • " + if (isEditMode) "Đang sửa" else "Chế độ Xem",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isEditMode) g.accentEmerald else g.textMuted
                    )
                }

                if (isEditMode) {
                    IconButton(enabled = undoStack.isNotEmpty(), onClick = { performUndo() }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Undo, contentDescription = "Hoàn tác", tint = if (undoStack.isNotEmpty()) g.textPrimary else g.textMuted.copy(alpha = 0.35f), modifier = Modifier.size(19.dp))
                    }
                    IconButton(enabled = redoStack.isNotEmpty(), onClick = { performRedo() }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Redo, contentDescription = "Làm lại", tint = if (redoStack.isNotEmpty()) g.textPrimary else g.textMuted.copy(alpha = 0.35f), modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = { saveWorkbook() }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Save, contentDescription = "Lưu", tint = g.accentCyan, modifier = Modifier.size(20.dp))
                    }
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
                            leadingIcon = { Icon(Icons.Rounded.BarChart, null, tint = g.accentViolet) },
                            text = { Text("Vẽ Biểu đồ Cột / Tròn") },
                            onClick = { showMoreMenu = false; showChartDialog = true }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Functions, null, tint = g.accentCyan) },
                            text = { Text("Kho 18 Hàm Công Thức (fx)") },
                            onClick = { showMoreMenu = false; isEditMode = true; showFormulaCatalog = true }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.SortByAlpha, null, tint = g.accentEmerald) },
                            text = { Text("Sắp xếp cột hiện tại") },
                            onClick = { showMoreMenu = false; sortSelectedColumn() }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = g.accentAmber) },
                            text = { Text("Tìm kiếm ô trong Sheet") },
                            onClick = { showMoreMenu = false; showSearchDialog = true }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.PushPin, null, tint = if (freezeHeaderRow) g.accentCyan else g.textSecondary) },
                            text = { Text(if (freezeHeaderRow) "Bỏ ghim dòng tiêu đề 1" else "Ghim cố định dòng 1") },
                            onClick = { showMoreMenu = false; freezeHeaderRow = !freezeHeaderRow }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.AttachMoney, null, tint = g.accentAmber) },
                            text = { Text(if (formatVnd) "Tắt định dạng tiền VNĐ" else "Bật định dạng tiền VNĐ (₫)") },
                            onClick = { showMoreMenu = false; formatVnd = !formatVnd }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.ZoomIn, null, tint = g.accentCyan) },
                            text = { Text("Thu phóng lưới (${(gridScale * 100).toInt()}%)") },
                            onClick = {
                                showMoreMenu = false
                                gridScale = when {
                                    gridScale < 0.95f -> 1.0f
                                    gridScale < 1.15f -> 1.2f
                                    else -> 0.85f
                                }
                            }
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
                            text = { Text("Lưu bản sao (.XLSX / .CSV)") },
                            onClick = { showMoreMenu = false; showSaveAsDialog = true }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null, tint = Color(0xFFEF4444)) },
                            text = { Text("Xuất bảng tính ra PDF") },
                            onClick = { showMoreMenu = false; exportPdf() }
                        )
                    }
                }
            }

            if (isLoading || currentSheet == null) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = g.accentEmerald)
                }
            } else {
                val cellRefLabel = "${XlsxEngine.colIndexToLetters(selectedCell.second)}${selectedCell.first + 1}"
                val rawValue = currentSheet.cells[selectedCell].orEmpty()
                val curStyle = currentSheet.styles[selectedCell] ?: CellStyle()

                // Sleek Single-Line Formula Bar (In Edit Mode, OR compact value preview when cell selected)
                AnimatedVisibility(visible = isEditMode || rawValue.isNotEmpty()) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 3.dp),
                        cornerRadius = 12.dp,
                        strong = isEditMode
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(g.accentEmerald.copy(alpha = 0.22f))
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Text(cellRefLabel, color = g.accentEmerald, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                            }
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Rounded.Functions,
                                contentDescription = "Chọn công thức",
                                tint = g.accentCyan,
                                modifier = Modifier.size(18.dp).clickable {
                                    isEditMode = true
                                    showFormulaCatalog = true
                                }
                            )
                            Spacer(Modifier.width(6.dp))
                            if (isEditMode) {
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                    if (rawValue.isEmpty()) {
                                        Text(
                                            text = "Nhập giá trị hoặc công thức (=SUM...)...",
                                            color = g.textMuted.copy(alpha = 0.65f),
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = rawValue,
                                        onValueChange = { newVal ->
                                            val record = lastUndoCell != selectedCell
                                            if (record) lastUndoCell = selectedCell
                                            updateCell(selectedCell.first, selectedCell.second, newVal, recordUndo = record)
                                        },
                                        textStyle = TextStyle(color = g.textPrimary, fontSize = 14.sp),
                                        cursorBrush = SolidColor(g.accentCyan),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (rawValue.isNotEmpty()) {
                                    IconButton(
                                        onClick = { updateCell(selectedCell.first, selectedCell.second, "", recordUndo = true) },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(Icons.Rounded.Backspace, contentDescription = "Xóa ô", tint = g.textMuted, modifier = Modifier.size(15.dp))
                                    }
                                }
                            } else {
                                Text(
                                    text = rawValue.ifBlank { "(Trống — chạm Sửa để nhập)" },
                                    color = g.textPrimary,
                                    fontSize = 13.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).clickable { isEditMode = true }
                                )
                            }
                        }
                    }
                }

                // Full-Bleed Edge-to-Edge 2D Spreadsheet Canvas (~78% height!)
                val hScroll = rememberScrollState()
                val vScroll = rememberScrollState()
                val rowNumWidth = (38f * gridScale).dp
                val rowHeight = (36f * gridScale).dp

                fun colWidth(c: Int) = ((currentSheet.colWidthsDp[c] ?: 102) * gridScale).dp

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (g.isDark) Color(0xFF0A101D) else Color.White)
                        .border(1.dp, g.glassBorderTop, RoundedCornerShape(14.dp))
                ) {
                    // Column Letters Header (A, B, C...)
                    Row(modifier = Modifier.horizontalScroll(hScroll)) {
                        Box(
                            modifier = Modifier
                                .width(rowNumWidth)
                                .height(28.dp)
                                .background(g.accentEmerald.copy(alpha = 0.2f))
                                .border(0.5.dp, g.glassBorderBottom),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("#", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = g.accentEmerald)
                        }
                        for (c in 0 until currentSheet.colCount) {
                            val isSelectedCol = selectedCell.second == c
                            Box(
                                modifier = Modifier
                                    .width(colWidth(c))
                                    .height(28.dp)
                                    .background(if (isSelectedCol) g.accentCyan.copy(alpha = 0.25f) else g.glassSurface)
                                    .border(0.5.dp, g.glassBorderBottom),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    XlsxEngine.colIndexToLetters(c),
                                    fontSize = (11.5f * gridScale).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelectedCol) g.accentCyan else g.textSecondary
                                )
                            }
                        }
                    }

                    // Frozen Top Data Row 1
                    if (freezeHeaderRow && currentSheet.rowCount > 0) {
                        Row(modifier = Modifier.horizontalScroll(hScroll)) {
                            SpreadsheetRowContent(
                                sheet = currentSheet,
                                row = 0,
                                selectedCell = selectedCell,
                                formatVnd = formatVnd,
                                gridScale = gridScale,
                                rowNumWidth = rowNumWidth,
                                rowHeight = rowHeight,
                                colWidth = ::colWidth,
                                onSelect = {
                                    if (selectedCell != it) lastUndoCell = null
                                    selectedCell = it
                                },
                                onDoubleTapCell = {
                                    selectedCell = it
                                    isEditMode = true
                                }
                            )
                        }
                        HorizontalDivider(thickness = 1.5.dp, color = g.accentEmerald.copy(alpha = 0.45f))
                    }

                    // Scrollable Body Rows with subtle zebra striping
                    val startRow = if (freezeHeaderRow) 1 else 0
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(vScroll)
                            .horizontalScroll(hScroll)
                    ) {
                        for (r in startRow until currentSheet.rowCount) {
                            Row {
                                SpreadsheetRowContent(
                                    sheet = currentSheet,
                                    row = r,
                                    selectedCell = selectedCell,
                                    formatVnd = formatVnd,
                                    gridScale = gridScale,
                                    rowNumWidth = rowNumWidth,
                                    rowHeight = rowHeight,
                                    colWidth = ::colWidth,
                                    onSelect = {
                                        if (selectedCell != it) lastUndoCell = null
                                        selectedCell = it
                                    },
                                    onDoubleTapCell = {
                                        selectedCell = it
                                        isEditMode = true
                                    }
                                )
                            }
                        }
                    }
                }

                // Collapsible 3-Tab Contextual Edit Dock (Only in Edit Mode!)
                AnimatedVisibility(visible = isEditMode) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 3.dp),
                        cornerRadius = 16.dp,
                        strong = true
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("Định dạng", "Hàng / Cột", "Ô & Hàm fx").forEachIndexed { idx, label ->
                                    val act = activeEditTab == idx && dockExpanded
                                    Text(
                                        text = label,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (act) FontWeight.Bold else FontWeight.Medium,
                                        color = if (act) g.accentEmerald else g.textSecondary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (act) g.accentEmerald.copy(alpha = 0.2f) else Color.Transparent)
                                            .clickable {
                                                activeEditTab = idx
                                                dockExpanded = true
                                            }
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                IconButton(onClick = { dockExpanded = !dockExpanded }, modifier = Modifier.size(26.dp)) {
                                    Icon(
                                        if (dockExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                                        contentDescription = "Thu gọn",
                                        tint = g.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            AnimatedVisibility(visible = dockExpanded) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(top = 4.dp, bottom = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    when (activeEditTab) {
                                        0 -> { // Định dạng ô
                                            ExcelFormatIcon(Icons.Rounded.FormatBold, curStyle.bold) { updateSelectedStyle { it.copy(bold = !it.bold) } }
                                            ExcelFormatIcon(Icons.Rounded.FormatItalic, curStyle.italic) { updateSelectedStyle { it.copy(italic = !it.italic) } }
                                            ExcelFormatIcon(Icons.Rounded.FormatAlignLeft, curStyle.alignment == CellAlign.LEFT) { updateSelectedStyle { it.copy(alignment = CellAlign.LEFT) } }
                                            ExcelFormatIcon(Icons.Rounded.FormatAlignCenter, curStyle.alignment == CellAlign.CENTER) { updateSelectedStyle { it.copy(alignment = CellAlign.CENTER) } }
                                            ExcelFormatIcon(Icons.Rounded.FormatAlignRight, curStyle.alignment == CellAlign.RIGHT) { updateSelectedStyle { it.copy(alignment = CellAlign.RIGHT) } }
                                            ExcelPillText(curStyle.numberFormat.badge, g.accentAmber) {
                                                val entries = CellNumberFormat.entries
                                                val next = entries[(entries.indexOf(curStyle.numberFormat) + 1) % entries.size]
                                                updateSelectedStyle { it.copy(numberFormat = next) }
                                                onMessage("Định dạng $cellRefLabel: ${next.labelVi}")
                                            }
                                            listOf("", "DBEAFE", "D1FAE5", "FEF3C7", "FCE7F3", "EDE9FE").forEach { bgHex ->
                                                val c = if (bgHex.isEmpty()) Color.Transparent else Color(android.graphics.Color.parseColor("#$bgHex"))
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(c)
                                                        .border(if (curStyle.bgColorHex == bgHex) 2.dp else 1.dp, if (curStyle.bgColorHex == bgHex) g.accentCyan else g.textMuted, CircleShape)
                                                        .clickable { updateSelectedStyle { it.copy(bgColorHex = bgHex) } },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (bgHex.isEmpty()) Text("×", fontSize = 10.sp, color = g.textMuted)
                                                }
                                            }
                                        }

                                        1 -> { // Hàng / Cột
                                            ExcelPillText("+ Hàng") { updateActiveSheet(true) { XlsxEngine.insertRow(it, selectedCell.first + 1) } }
                                            ExcelPillText("- Hàng", g.accentRose) { updateActiveSheet(true) { XlsxEngine.deleteRow(it, selectedCell.first) } }
                                            ExcelPillText("+ Cột") { updateActiveSheet(true) { XlsxEngine.insertColumn(it, selectedCell.second + 1) } }
                                            ExcelPillText("- Cột", g.accentRose) { updateActiveSheet(true) { XlsxEngine.deleteColumn(it, selectedCell.second) } }
                                            ExcelPillText("Rộng -") {
                                                updateActiveSheet(false) { sh ->
                                                    val w = sh.colWidthsDp[selectedCell.second] ?: 102
                                                    sh.copy(colWidthsDp = sh.colWidthsDp + (selectedCell.second to (w - 18).coerceAtLeast(64)))
                                                }
                                            }
                                            ExcelPillText("Rộng +") {
                                                updateActiveSheet(false) { sh ->
                                                    val w = sh.colWidthsDp[selectedCell.second] ?: 102
                                                    sh.copy(colWidthsDp = sh.colWidthsDp + (selectedCell.second to (w + 18).coerceAtMost(210)))
                                                }
                                            }
                                        }

                                        else -> { // Ô & Hàm fx
                                            ExcelPillText("Kho 18 Hàm fx", g.accentCyan) { showFormulaCatalog = true }
                                            ExcelFormatIcon(Icons.Rounded.ContentCopy, false) {
                                                clipboardVal = currentSheet.cells[selectedCell].orEmpty()
                                                clipboardStyle = currentSheet.styles[selectedCell]
                                                onMessage("Đã sao chép ô $cellRefLabel")
                                            }
                                            ExcelFormatIcon(Icons.Rounded.ContentPaste, clipboardVal != null) {
                                                clipboardVal?.let { v ->
                                                    updateActiveSheet(true) { sh ->
                                                        val cMap = sh.cells.toMutableMap().apply { put(selectedCell, v) }
                                                        val sMap = sh.styles.toMutableMap().apply { clipboardStyle?.let { put(selectedCell, it) } }
                                                        sh.copy(cells = cMap, styles = sMap)
                                                    }
                                                }
                                            }
                                            ExcelFormatIcon(Icons.Rounded.South, false) { fillDownFiveRows() }
                                            ExcelPillText("Biểu đồ", g.accentViolet) { showChartDialog = true }
                                            ExcelPillText("Sắp xếp", g.accentEmerald) { sortSelectedColumn() }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Unified Compact Footer: Sheet Tabs + Live Column Sum Badge
                val colStats = remember(currentSheet, selectedCell.second) {
                    val nums = (1 until currentSheet.rowCount).mapNotNull { r ->
                        XlsxEngine.evaluateCell(currentSheet, r, selectedCell.second).toDoubleOrNull()
                    }
                    if (nums.isEmpty()) null else Triple(nums.sum(), nums.average(), nums.size)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        workbook?.sheets?.forEachIndexed { idx, sheet ->
                            val active = idx == activeSheetIdx
                            GlassCard(
                                cornerRadius = 10.dp,
                                accentGlow = if (active) g.accentEmerald else null,
                                onClick = {
                                    activeSheetIdx = idx
                                    selectedCell = 0 to 0
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = sheet.name,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) g.accentEmerald else g.textSecondary
                                    )
                                    if (active) {
                                        Spacer(Modifier.width(3.dp))
                                        Icon(
                                            Icons.Rounded.MoreVert,
                                            contentDescription = "Quản lý Sheet",
                                            tint = g.accentEmerald,
                                            modifier = Modifier.size(15.dp).clickable {
                                                renameSheetInput = sheet.name
                                                showSheetMenu = true
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        GlassCard(cornerRadius = 10.dp, onClick = { addSheet() }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Thêm Sheet", tint = g.accentCyan, modifier = Modifier.padding(6.dp).size(16.dp))
                        }
                    }

                    if (colStats != null) {
                        val nf = NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"))
                        Text(
                            text = "Σ ${nf.format(colStats.first.toLong())}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = g.accentEmerald,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(g.accentEmerald.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }

    // Dialogs (18 Formulas, Search, Sheet Manager, Save As, Charts)
    if (showFormulaCatalog) {
        AlertDialog(
            onDismissRequest = { showFormulaCatalog = false },
            title = { Text("Kho 18 Hàm Công Thức Excel") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(XlsxEngine.formulaCatalog) { f ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 12.dp,
                            onClick = {
                                updateCell(selectedCell.first, selectedCell.second, f.template, recordUndo = true)
                                showFormulaCatalog = false
                                onMessage("Đã chèn hàm ${f.name} vào ô ${XlsxEngine.colIndexToLetters(selectedCell.second)}${selectedCell.first + 1}")
                            }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(f.name, fontWeight = FontWeight.Bold, color = g.accentCyan, fontSize = 13.sp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(f.syntax, color = g.textMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(f.descriptionVi, color = g.textPrimary, fontSize = 12.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFormulaCatalog = false }) { Text("Đóng") } }
        )
    }

    if (showSearchDialog && currentSheet != null) {
        val matches = remember(searchQuery, currentSheet) {
            if (searchQuery.isBlank()) emptyList()
            else currentSheet.cells.entries.filter { (pos, raw) ->
                raw.contains(searchQuery, ignoreCase = true) ||
                    XlsxEngine.evaluateCell(currentSheet, pos.first, pos.second).contains(searchQuery, ignoreCase = true)
            }.take(25)
        }
        AlertDialog(
            onDismissRequest = { showSearchDialog = false },
            title = { Text("Tìm kiếm trong Sheet") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, label = { Text("Nhập chữ hoặc số cần tìm") }, singleLine = true)
                    LazyColumn(modifier = Modifier.heightIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(matches) { (pos, raw) ->
                            val ref = "${XlsxEngine.colIndexToLetters(pos.second)}${pos.first + 1}"
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 10.dp, onClick = { selectedCell = pos; showSearchDialog = false }) {
                                Text("$ref: $raw", modifier = Modifier.padding(10.dp), color = g.textPrimary, fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSearchDialog = false }) { Text("Đóng") } }
        )
    }

    if (showSheetMenu && workbook != null && currentSheet != null) {
        val wb = workbook!!
        AlertDialog(
            onDismissRequest = { showSheetMenu = false },
            title = { Text("Quản lý trang \"${currentSheet.name}\"") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = renameSheetInput, onValueChange = { renameSheetInput = it }, label = { Text("Đổi tên Sheet") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val dup = currentSheet.copy(name = "${currentSheet.name} (2)")
                            val next = wb.copy(sheets = wb.sheets + dup)
                            commitWorkbook(next)
                            activeSheetIdx = next.sheets.lastIndex
                            showSheetMenu = false
                        }) { Text("Nhân bản") }
                        if (wb.sheets.size > 1) {
                            TextButton(onClick = {
                                val nextSheets = wb.sheets.toMutableList().apply { removeAt(activeSheetIdx) }
                                commitWorkbook(wb.copy(sheets = nextSheets))
                                activeSheetIdx = (activeSheetIdx - 1).coerceAtLeast(0)
                                showSheetMenu = false
                            }) { Text("Xóa Sheet", color = g.accentRose) }
                        }
                    }
                }
            },
            confirmButton = {
                Button(enabled = renameSheetInput.isNotBlank(), onClick = {
                    updateActiveSheet(true) { it.copy(name = renameSheetInput.trim()) }
                    showSheetMenu = false
                }) { Text("Lưu tên") }
            },
            dismissButton = { TextButton(onClick = { showSheetMenu = false }) { Text("Đóng") } }
        )
    }

    if (showSaveAsDialog) {
        AlertDialog(
            onDismissRequest = { showSaveAsDialog = false },
            title = { Text("Lưu bản sao bảng tính") },
            text = { OutlinedTextField(value = saveAsName, onValueChange = { saveAsName = it }, label = { Text("Tên tệp mới") }, singleLine = true) },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(enabled = saveAsName.isNotBlank(), onClick = {
                        val safe = saveAsName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
                        saveToFile(File(repo.getWorkspaceDir(), "$safe.csv"))
                        showSaveAsDialog = false
                    }) { Text("Lưu .CSV") }
                    Button(enabled = saveAsName.isNotBlank(), onClick = {
                        val safe = saveAsName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
                        saveToFile(File(repo.getWorkspaceDir(), "$safe.xlsx"))
                        showSaveAsDialog = false
                    }) { Text("Lưu .XLSX") }
                }
            },
            dismissButton = { TextButton(onClick = { showSaveAsDialog = false }) { Text("Hủy") } }
        )
    }

    if (showChartDialog && currentSheet != null) {
        val valueCol = selectedCell.second.coerceAtLeast(1)
        val pairs = (1 until currentSheet.rowCount).mapNotNull { r ->
            val label = XlsxEngine.evaluateCell(currentSheet, r, 0).ifBlank { "Hàng ${r + 1}" }
            val v = XlsxEngine.evaluateCell(currentSheet, r, valueCol).toDoubleOrNull()
            if (v != null && v > 0.0) label to v else null
        }.take(8)
        val palette = listOf(Color(0xFF38BDF8), Color(0xFF6366F1), Color(0xFFA855F7), Color(0xFF10B981), Color(0xFFF59E0B), Color(0xFFEF4444), Color(0xFFEC4899), Color(0xFF14B8A6))
        var pieMode by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showChartDialog = false },
            title = { Text("Biểu đồ cột ${XlsxEngine.colIndexToLetters(valueCol)} (${currentSheet.name})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Biểu đồ Cột",
                            color = if (!pieMode) g.accentCyan else g.textSecondary,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (!pieMode) g.accentCyan.copy(alpha = 0.2f) else Color.Transparent).clickable { pieMode = false }.padding(8.dp)
                        )
                        Text(
                            "Biểu đồ Tròn",
                            color = if (pieMode) g.accentViolet else g.textSecondary,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (pieMode) g.accentViolet.copy(alpha = 0.2f) else Color.Transparent).clickable { pieMode = true }.padding(8.dp)
                        )
                    }
                    if (pairs.isEmpty()) {
                        Text("Hãy chọn 1 cột chứa số liệu dương (từ hàng 2 trở đi) để vẽ biểu đồ.")
                    } else {
                        Canvas(modifier = Modifier.fillMaxWidth().height(190.dp)) {
                            if (pieMode) {
                                val sum = pairs.sumOf { it.second }.coerceAtLeast(0.01)
                                var startAngle = -90f
                                val diameter = minOf(size.width, size.height) * 0.85f
                                val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                                pairs.forEachIndexed { idx, (_, v) ->
                                    val sweep = ((v / sum) * 360.0).toFloat()
                                    drawArc(color = palette[idx % palette.size], startAngle = startAngle, sweepAngle = sweep, useCenter = true, topLeft = topLeft, size = Size(diameter, diameter))
                                    startAngle += sweep
                                }
                            } else {
                                val maxV = pairs.maxOf { it.second }.coerceAtLeast(1.0)
                                val barW = (size.width / (pairs.size * 1.6f)).coerceAtMost(48f)
                                val gap = (size.width - barW * pairs.size) / (pairs.size + 1)
                                pairs.forEachIndexed { idx, (_, v) ->
                                    val h = ((v / maxV) * (size.height - 20f)).toFloat()
                                    val left = gap + idx * (barW + gap)
                                    drawRoundRect(color = palette[idx % palette.size], topLeft = Offset(left, size.height - h), size = Size(barW, h), cornerRadius = CornerRadius(10f, 10f))
                                }
                            }
                        }
                        pairs.forEachIndexed { idx, (lbl, v) ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(modifier = Modifier.size(10.dp).background(palette[idx % palette.size], RoundedCornerShape(3.dp)))
                                Text("$lbl: ${NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(v.toLong())}", fontSize = 12.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showChartDialog = false }) { Text("Đóng") } }
        )
    }

    if (showVersionHistory) {
        AlertDialog(
            onDismissRequest = { showVersionHistory = false },
            title = { Text("Lịch sử phiên bản bảng tính (${versionSnapshots.size})") },
            text = {
                if (versionSnapshots.isEmpty()) {
                    Text("Chưa có bản sao lưu nào. Khi nhấn Lưu, ứng dụng sẽ tự động lưu trữ tối đa 10 phiên bản gần nhất.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(versionSnapshots) { snap ->
                            GlassCard(
                                cornerRadius = 12.dp,
                                onClick = {
                                    scope.launch {
                                        XlsxEngine.load(snap.file).onSuccess { restored ->
                                            commitWorkbook(restored)
                                            onMessage("Đã khôi phục bản lưu ${formatShortDate(snap.savedAtMs)}")
                                            showVersionHistory = false
                                        }.onFailure { err ->
                                            onMessage("Lỗi khôi phục: ${err.message}")
                                        }
                                    }
                                }
                            ) {
                                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(formatShortDate(snap.savedAtMs), fontWeight = FontWeight.Bold, color = g.textPrimary)
                                        Text(formatFileSize(snap.sizeBytes), fontSize = 12.sp, color = g.textMuted)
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpreadsheetRowContent(
    sheet: SheetModel,
    row: Int,
    selectedCell: Pair<Int, Int>,
    formatVnd: Boolean,
    gridScale: Float,
    rowNumWidth: androidx.compose.ui.unit.Dp,
    rowHeight: androidx.compose.ui.unit.Dp,
    colWidth: (Int) -> androidx.compose.ui.unit.Dp,
    onSelect: (Pair<Int, Int>) -> Unit,
    onDoubleTapCell: (Pair<Int, Int>) -> Unit
) {
    val g = LocalLiquidGlass.current
    val isSelectedRow = selectedCell.first == row
    Box(
        modifier = Modifier
            .width(rowNumWidth)
            .height(rowHeight)
            .background(if (isSelectedRow) g.accentCyan.copy(alpha = 0.25f) else g.glassSurface)
            .border(0.5.dp, g.glassBorderBottom),
        contentAlignment = Alignment.Center
    ) {
        Text("${row + 1}", fontSize = (11f * gridScale).sp, color = g.textMuted, fontWeight = FontWeight.SemiBold)
    }
    for (c in 0 until sheet.colCount) {
        val isSel = selectedCell == (row to c)
        val st = sheet.styles[row to c]
        val displayText = XlsxEngine.formatDisplayValue(sheet, row, c, globalVnd = formatVnd)
        val customBg = if (st != null && st.bgColorHex.length == 6) {
            runCatching { Color(android.graphics.Color.parseColor("#${st.bgColorHex}")).copy(alpha = if (g.isDark) 0.30f else 0.85f) }
                .getOrDefault(Color.Transparent)
        } else Color.Transparent

        val zebraBg = if (row > 0 && row % 2 == 0) {
            if (g.isDark) Color(0x0DFFFFFF) else Color(0xFFF8FAFC)
        } else Color.Transparent

        val cellAlign = when (st?.alignment) {
            CellAlign.CENTER -> Alignment.Center
            CellAlign.RIGHT -> Alignment.CenterEnd
            else -> Alignment.CenterStart
        }

        Box(
            modifier = Modifier
                .width(colWidth(c))
                .height(rowHeight)
                .background(
                    when {
                        isSel -> g.accentCyan.copy(alpha = 0.22f)
                        customBg != Color.Transparent -> customBg
                        row == 0 -> g.accentEmerald.copy(alpha = 0.14f)
                        else -> zebraBg
                    }
                )
                .border(
                    width = if (isSel) 1.8.dp else 0.5.dp,
                    color = if (isSel) g.accentCyan else g.textMuted.copy(alpha = 0.22f)
                )
                .combinedClickable(
                    onClick = { onSelect(row to c) },
                    onDoubleClick = { onDoubleTapCell(row to c) }
                )
                .padding(horizontal = 6.dp),
            contentAlignment = cellAlign
        ) {
            Text(
                text = displayText,
                fontSize = (12.5f * gridScale).sp,
                fontWeight = if (row == 0 || st?.bold == true) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (st?.italic == true) FontStyle.Italic else FontStyle.Normal,
                color = g.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isSel) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(g.accentCyan)
                )
            }
        }
    }
}

@Composable
private fun ExcelFormatIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit
) {
    val g = LocalLiquidGlass.current
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) g.accentCyan.copy(alpha = 0.25f) else g.glassSurface)
    ) {
        Icon(icon, contentDescription = null, tint = if (active) g.accentCyan else g.textPrimary, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun ExcelPillText(label: String, tint: Color? = null, onClick: () -> Unit) {
    val g = LocalLiquidGlass.current
    val c = tint ?: g.accentCyan
    Text(
        text = label,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = c,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(c.copy(alpha = 0.15f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    )
}
