package com.omnisuite.pro.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnisuite.pro.data.FileRepository
import com.omnisuite.pro.media.CollageLayout
import com.omnisuite.pro.media.PhotoEditorEngine
import com.omnisuite.pro.model.FileCategory
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LiquidGlassBackdrop
import com.omnisuite.pro.ui.theme.LocalLiquidGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun PhotoCollageScreen(
    allPhotos: List<OmniFileItem>,
    initialPhotos: List<OmniFileItem>,
    repo: FileRepository,
    onCollageCreated: (File) -> Unit,
    onClose: () -> Unit,
    onMessage: (String) -> Unit
) {
    val g = LocalLiquidGlass.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    val selectedPhotos = remember {
        mutableStateListOf<OmniFileItem>().apply {
            addAll(initialPhotos.take(6))
            if (size < 2) {
                allPhotos.forEach { if (size < 2 && it !in this) add(it) }
            }
        }
    }
    var layout by remember { mutableStateOf(CollageLayout.GRID) }
    var spacingDp by remember { mutableFloatStateOf(8f) }
    var cornerDp by remember { mutableFloatStateOf(14f) }
    var bgColor by remember { mutableStateOf(Color.White) }
    var isExporting by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }

    val thumbCache = remember { mutableStateMapOf<String, Bitmap>() }

    LaunchedEffect(selectedPhotos.toList()) {
        selectedPhotos.forEach { item ->
            if (thumbCache[item.id] == null) {
                val bmp = withContext(Dispatchers.IO) {
                    runCatching {
                        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                        val f = File(item.path)
                        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath, opts)
                        else item.uriString?.let { u ->
                            ctx.contentResolver.openInputStream(Uri.parse(u))?.use {
                                BitmapFactory.decodeStream(it, null, opts)
                            }
                        }
                    }.getOrNull()
                }
                if (bmp != null) thumbCache[item.id] = bmp
            }
        }
    }

    LiquidGlassBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Đóng", tint = g.textPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Ghép Ảnh Collage Studio", style = MaterialTheme.typography.titleLarge, color = g.textPrimary)
                    Text("${selectedPhotos.size}/6 ảnh • ${layout.labelVi}", style = MaterialTheme.typography.labelMedium, color = g.accentCyan)
                }
                IconButton(onClick = { showPicker = true }) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Chọn ảnh", tint = g.accentViolet)
                }
                IconButton(
                    enabled = selectedPhotos.size >= 2 && !isExporting,
                    onClick = {
                        scope.launch {
                            isExporting = true
                            val files = selectedPhotos.mapNotNull { repo.ensureLocalFile(it) }
                            val dir = File(repo.getWorkspaceDir(), "Collage").apply { mkdirs() }
                            val out = File(dir, "Collage_${System.currentTimeMillis()}.jpg")
                            PhotoEditorEngine.createPhotoCollage(
                                context = ctx,
                                sourceFiles = files,
                                layout = layout,
                                spacingPx = (spacingDp * 3.5f).toInt(),
                                cornerRadiusPx = cornerDp * 3.5f,
                                bgColorArgb = bgColor.toArgb(),
                                outputFile = out
                            ).onSuccess { saved ->
                                onMessage("Đã lưu ảnh ghép: ${saved.name}")
                                onCollageCreated(saved)
                            }.onFailure { err ->
                                onMessage("Lỗi ghép ảnh: ${err.message}")
                            }
                            isExporting = false
                        }
                    }
                ) {
                    if (isExporting) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = g.accentCyan)
                    else Icon(Icons.Rounded.Save, contentDescription = "Lưu ảnh ghép", tint = g.accentCyan)
                }
            }

            // Live Collage Preview Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                if (selectedPhotos.size < 2) {
                    GlassCard(cornerRadius = 18.dp, onClick = { showPicker = true }) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = g.accentCyan, modifier = Modifier.size(40.dp))
                            Text("Chạm để chọn từ 2 đến 6 ảnh để ghép", color = g.textPrimary)
                        }
                    }
                } else {
                    val aspect = when (layout) {
                        CollageLayout.HORIZONTAL -> 1.6f
                        CollageLayout.VERTICAL -> 0.68f
                        else -> 1f
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .aspectRatio(aspect)
                            .clip(RoundedCornerShape(14.dp))
                            .background(bgColor)
                            .padding(spacingDp.dp)
                    ) {
                        val gap = spacingDp.dp
                        val radius = RoundedCornerShape(cornerDp.dp)
                        when (layout) {
                            CollageLayout.HORIZONTAL -> {
                                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                                    selectedPhotos.forEach { item ->
                                        CollageCell(thumbCache[item.id], radius, Modifier.weight(1f).fillMaxHeight()) {
                                            if (selectedPhotos.size > 2) selectedPhotos.remove(item)
                                        }
                                    }
                                }
                            }
                            CollageLayout.VERTICAL -> {
                                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
                                    selectedPhotos.forEach { item ->
                                        CollageCell(thumbCache[item.id], radius, Modifier.weight(1f).fillMaxWidth()) {
                                            if (selectedPhotos.size > 2) selectedPhotos.remove(item)
                                        }
                                    }
                                }
                            }
                            CollageLayout.HERO_LEFT -> {
                                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                                    CollageCell(thumbCache[selectedPhotos.first().id], radius, Modifier.weight(1.25f).fillMaxHeight()) {}
                                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                                        selectedPhotos.drop(1).forEach { item ->
                                            CollageCell(thumbCache[item.id], radius, Modifier.weight(1f).fillMaxWidth()) {
                                                if (selectedPhotos.size > 2) selectedPhotos.remove(item)
                                            }
                                        }
                                    }
                                }
                            }
                            CollageLayout.GRID -> {
                                val cols = if (selectedPhotos.size <= 4) 2 else 3
                                val rows = selectedPhotos.chunked(cols)
                                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
                                    rows.forEach { rowItems ->
                                        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                                            rowItems.forEach { item ->
                                                CollageCell(thumbCache[item.id], radius, Modifier.weight(1f).fillMaxHeight()) {
                                                    if (selectedPhotos.size > 2) selectedPhotos.remove(item)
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

            // Bottom Controls
            GlassCard(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                cornerRadius = 20.dp,
                strong = true
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CollageLayout.entries.forEach { l ->
                            val act = layout == l
                            Text(
                                l.labelVi,
                                fontSize = 12.sp,
                                fontWeight = if (act) FontWeight.Bold else FontWeight.Medium,
                                color = if (act) g.accentCyan else g.textSecondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (act) g.accentCyan.copy(alpha = 0.22f) else g.glassSurface)
                                    .clickable { layout = l }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Nền:", fontSize = 12.sp, color = g.textSecondary)
                        listOf(Color.White, Color(0xFF0F172A), Color(0xFFF6EFE0), Color(0xFF0EA5E9), Color(0xFFF43F5E)).forEach { c ->
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(if (bgColor == c) 2.dp else 1.dp, if (bgColor == c) g.accentCyan else Color.Gray, CircleShape)
                                    .clickable { bgColor = c }
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { showPicker = true }) { Text("Chọn ảnh (${selectedPhotos.size}/6)") }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Viền: ${spacingDp.toInt()}", fontSize = 11.5.sp, color = g.textSecondary, modifier = Modifier.width(62.dp))
                        Slider(value = spacingDp, onValueChange = { spacingDp = it }, valueRange = 0f..20f, modifier = Modifier.weight(1f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Bo góc: ${cornerDp.toInt()}", fontSize = 11.5.sp, color = g.textSecondary, modifier = Modifier.width(62.dp))
                        Slider(value = cornerDp, onValueChange = { cornerDp = it }, valueRange = 0f..28f, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    if (showPicker) {
        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text("Chọn 2–6 ảnh để ghép (${selectedPhotos.size}/6)") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(allPhotos.take(80), key = { it.id }) { img ->
                        val checked = img in selectedPhotos
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedPhotos.remove(img)
                                    else if (selectedPhotos.size < 6) selectedPhotos.add(img)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (it && selectedPhotos.size < 6) selectedPhotos.add(img)
                                    else if (!it) selectedPhotos.remove(img)
                                }
                            )
                            Text(img.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                        }
                    }
                }
            },
            confirmButton = { Button(onClick = { showPicker = false }) { Text("Xong") } }
        )
    }
}

@Composable
private fun CollageCell(
    bitmap: Bitmap?,
    shape: RoundedCornerShape,
    modifier: Modifier,
    onRemove: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0x22000000)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(Color(0x99000000))
                .clickable { onRemove() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "Bỏ ảnh", tint = Color.White, modifier = Modifier.size(12.dp))
        }
    }
}
