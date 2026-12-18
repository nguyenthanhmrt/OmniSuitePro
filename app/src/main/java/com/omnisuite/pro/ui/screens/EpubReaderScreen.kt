package com.omnisuite.pro.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnisuite.pro.ai.OmniTtsController
import com.omnisuite.pro.ebook.EpubBookModel
import com.omnisuite.pro.ebook.EpubEngine
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LocalLiquidGlass
import kotlinx.coroutines.launch
import java.io.File

private enum class EpubPaperTheme(val label: String, val bg: Color, val fg: Color, val sub: Color) {
    DARK("AMOLED", Color(0xFF0A0F1A), Color(0xFFE6EDF7), Color(0xFF94A3B8)),
    SEPIA("Giấy vàng", Color(0xFFF6EFE0), Color(0xFF2D2418), Color(0xFF6B5B45)),
    LIGHT("Sáng", Color(0xFFFFFFFF), Color(0xFF111827), Color(0xFF64748B))
}

@Composable
fun EpubReaderScreen(
    fileItem: OmniFileItem,
    resolveFile: suspend (OmniFileItem) -> File?,
    onBack: () -> Unit
) {
    val g = LocalLiquidGlass.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("omnisuite_epub_progress", Context.MODE_PRIVATE) }
    val ttsState by OmniTtsController.state.collectAsState()

    var book by remember { mutableStateOf<EpubBookModel?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var chapterIndex by remember { mutableIntStateOf(prefs.getInt("ch_${fileItem.id}", 0)) }
    var fontSizeSp by remember { mutableIntStateOf(prefs.getInt("font_sp", 17)) }
    var paperTheme by remember { mutableStateOf(EpubPaperTheme.SEPIA) }
    var showToc by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    DisposableEffect(Unit) {
        onDispose { OmniTtsController.stop() }
    }

    LaunchedEffect(fileItem.id) {
        isLoading = true
        errorMsg = null
        val local = resolveFile(fileItem)
        if (local == null || !local.exists()) {
            errorMsg = "Không thể mở tệp EPUB này."
            isLoading = false
            return@LaunchedEffect
        }
        EpubEngine.load(local)
            .onSuccess { loaded ->
                book = loaded
                chapterIndex = chapterIndex.coerceIn(0, (loaded.chapters.size - 1).coerceAtLeast(0))
            }
            .onFailure { err ->
                errorMsg = "Lỗi đọc EPUB: ${err.message}"
            }
        isLoading = false
    }

    LaunchedEffect(chapterIndex) {
        prefs.edit().putInt("ch_${fileItem.id}", chapterIndex).apply()
        listState.scrollToItem(0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(paperTheme.bg)
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(g.bgBase.copy(alpha = 0.92f))
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Quay lại", tint = g.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book?.title ?: fileItem.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = g.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = book?.let { "${it.author} • Chương ${chapterIndex + 1}/${it.chapters.size}" } ?: "Đang tải sách EPUB...",
                    style = MaterialTheme.typography.labelSmall,
                    color = g.accentCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { showToc = true }) {
                Icon(Icons.Rounded.FormatListBulleted, contentDescription = "Mục lục", tint = g.textPrimary)
            }
            IconButton(onClick = {
                if (ttsState.isSpeaking) {
                    OmniTtsController.stop()
                } else {
                    val ch = book?.chapters?.getOrNull(chapterIndex)
                    val txt = ch?.paragraphs?.joinToString("\n") ?: ""
                    if (txt.isNotBlank()) OmniTtsController.speak(context, txt)
                }
            }) {
                Icon(
                    imageVector = if (ttsState.isSpeaking) Icons.Rounded.StopCircle else Icons.Rounded.RecordVoiceOver,
                    contentDescription = "Đọc sách TTS",
                    tint = if (ttsState.isSpeaking) g.accentRose else g.accentCyan
                )
            }
        }

        // Paper Theme + Font Size Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(g.bgBase.copy(alpha = 0.78f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EpubPaperTheme.entries.forEach { t ->
                    val selected = t == paperTheme
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(t.bg)
                            .border(
                                if (selected) 2.dp else 1.dp,
                                if (selected) g.accentCyan else g.glassBorderBottom,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { paperTheme = t }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(t.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = t.fg)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        fontSizeSp = (fontSizeSp - 1).coerceAtLeast(13)
                        prefs.edit().putInt("font_sp", fontSizeSp).apply()
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Rounded.TextDecrease, contentDescription = "Cỡ chữ nhỏ", tint = g.textPrimary, modifier = Modifier.size(18.dp))
                }
                Text("${fontSizeSp}sp", fontSize = 12.sp, color = g.textSecondary, fontWeight = FontWeight.Bold)
                IconButton(
                    onClick = {
                        fontSizeSp = (fontSizeSp + 1).coerceAtMost(24)
                        prefs.edit().putInt("font_sp", fontSizeSp).apply()
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Rounded.TextIncrease, contentDescription = "Cỡ chữ lớn", tint = g.textPrimary, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Body Content
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = g.accentCyan)
                errorMsg != null -> Text(
                    text = errorMsg!!,
                    color = g.accentRose,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
                book != null -> {
                    val chapter = book!!.chapters.getOrNull(chapterIndex)
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (chapter != null) {
                            item {
                                Text(
                                    text = chapter.title,
                                    fontSize = (fontSizeSp + 4).sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Serif,
                                    color = paperTheme.fg,
                                    lineHeight = (fontSizeSp + 10).sp
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                            items(chapter.paragraphs) { para ->
                                Text(
                                    text = para,
                                    fontSize = fontSizeSp.sp,
                                    fontFamily = FontFamily.Serif,
                                    color = paperTheme.fg,
                                    lineHeight = (fontSizeSp * 1.62f).sp
                                )
                            }
                            item { Spacer(Modifier.height(24.dp)) }
                        }
                    }
                }
            }
        }

        // Chapter Navigation Footer
        val total = book?.chapters?.size ?: 0
        if (total > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(g.bgBase.copy(alpha = 0.94f))
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    enabled = chapterIndex > 0,
                    onClick = { scope.launch { chapterIndex-- } }
                ) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = null)
                    Text("Chương trước")
                }
                Text(
                    text = "${chapterIndex + 1} / $total",
                    style = MaterialTheme.typography.labelLarge,
                    color = g.accentCyan,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    enabled = chapterIndex < total - 1,
                    onClick = { scope.launch { chapterIndex++ } }
                ) {
                    Text("Chương sau")
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                }
            }
        }
    }

    if (showToc && book != null) {
        AlertDialog(
            onDismissRequest = { showToc = false },
            title = { Text("Mục lục (${book!!.chapters.size} chương)") },
            text = {
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(book!!.chapters) { idx, ch ->
                        val active = idx == chapterIndex
                        GlassCard(
                            cornerRadius = 12.dp,
                            accentGlow = if (active) g.accentCyan else null,
                            onClick = {
                                chapterIndex = idx
                                showToc = false
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}. ${ch.title}",
                                    color = if (active) g.accentCyan else g.textPrimary,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showToc = false }) { Text("Đóng") }
            }
        )
    }
}
