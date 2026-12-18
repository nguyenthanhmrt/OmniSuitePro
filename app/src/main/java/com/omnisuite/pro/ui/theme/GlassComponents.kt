package com.omnisuite.pro.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnisuite.pro.media.AudioPlayerState
import com.omnisuite.pro.model.ActiveViewer
import com.omnisuite.pro.model.FileCategory
import com.omnisuite.pro.model.MainTab
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.model.formatDuration
import com.omnisuite.pro.model.formatFileSize
import com.omnisuite.pro.model.tabKeyOrNull
import com.omnisuite.pro.model.tabLabelOrNull

@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val g = LocalLiquidGlass.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(g.bgBase)
            .background(
                Brush.radialGradient(
                    colors = listOf(g.bgAuroraTop, Color.Transparent),
                    radius = 950f
                )
            )
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, g.bgAuroraMid, g.bgAuroraBottom)
                )
            ),
        content = content
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    strong: Boolean = false,
    accentGlow: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val g = LocalLiquidGlass.current
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val baseFill = if (strong) g.glassSurfaceStrong else g.glassSurface
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            accentGlow?.copy(alpha = 0.55f) ?: g.glassBorderTop,
            g.glassBorderBottom
        )
    )
    val bgModifier = if (accentGlow != null) {
        Modifier.background(
            Brush.linearGradient(
                listOf(accentGlow.copy(alpha = if (g.isDark) 0.16f else 0.12f), baseFill)
            ),
            shape
        )
    } else {
        Modifier.background(baseFill, shape)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .then(bgModifier)
            .border(1.dp, borderBrush, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        content = content
    )
}

fun categoryIcon(cat: FileCategory): ImageVector = when (cat) {
    FileCategory.ALL -> Icons.Rounded.GridView
    FileCategory.WORD -> Icons.Rounded.Description
    FileCategory.EXCEL -> Icons.Rounded.TableChart
    FileCategory.PPT -> Icons.Rounded.Slideshow
    FileCategory.PDF -> Icons.Rounded.PictureAsPdf
    FileCategory.TEXT -> Icons.Rounded.TextSnippet
    FileCategory.EBOOK -> Icons.Rounded.MenuBook
    FileCategory.IMAGE -> Icons.Rounded.Image
    FileCategory.VIDEO -> Icons.Rounded.VideoFile
    FileCategory.AUDIO -> Icons.Rounded.AudioFile
    FileCategory.ZIP -> Icons.Rounded.Archive
    FileCategory.OTHER -> Icons.Rounded.Folder
}

@Composable
fun CategoryIconBadge(
    category: FileCategory,
    size: Dp = 44.dp
) {
    val accent = Color(category.accentHex)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.10f))
                )
            )
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = categoryIcon(category),
            contentDescription = category.labelVi,
            tint = accent,
            modifier = Modifier.size(size * 0.52f)
        )
    }
}

@Composable
fun FileListRow(
    item: OmniFileItem,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val g = LocalLiquidGlass.current
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryIconBadge(item.category, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = g.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                val meta = buildString {
                    append(item.extension.uppercase())
                    append(" • ")
                    append(formatFileSize(item.sizeBytes))
                    if (item.durationMs > 0L) {
                        append(" • ")
                        append(formatDuration(item.durationMs))
                    } else if (item.width > 0 && item.height > 0) {
                        append(" • ${item.width}×${item.height}")
                    }
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodyMedium,
                    color = g.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = if (item.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = "Yêu thích",
                    tint = if (item.isFavorite) g.accentAmber else g.textMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onMoreClick, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Tùy chọn",
                    tint = g.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun GlassBottomNavBar(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val g = LocalLiquidGlass.current
    val items = listOf(
        MainTab.HOME to Icons.Rounded.Home,
        MainTab.FILES to Icons.Rounded.Folder,
        MainTab.MEDIA to Icons.Rounded.PermMedia,
        MainTab.TOOLS to Icons.Rounded.Build,
        MainTab.VAULT to Icons.Rounded.Lock
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(g.navBarBg)
                .border(
                    1.dp,
                    Brush.linearGradient(listOf(g.glassBorderTop, g.glassBorderBottom)),
                    RoundedCornerShape(26.dp)
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (tab, icon) ->
                val active = tab == selectedTab
                val tint by animateColorAsState(
                    targetValue = if (active) g.accentCyan else g.textMuted,
                    label = "navTint"
                )
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .then(
                            if (active) Modifier.background(g.accentCyan.copy(alpha = 0.16f))
                            else Modifier
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.labelVi,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.labelVi,
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = tint,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun MiniAudioPlayerBar(
    audioState: AudioPlayerState,
    onOpenFullPlayer: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = audioState.currentTrack ?: return
    val g = LocalLiquidGlass.current
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        cornerRadius = 18.dp,
        strong = true,
        accentGlow = g.accentViolet,
        onClick = onOpenFullPlayer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(g.accentCyan, g.accentViolet))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.name.substringBeforeLast('.'),
                    style = MaterialTheme.typography.titleMedium,
                    color = g.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist.ifBlank { "Đang phát nền • OmniSuite Music" },
                    style = MaterialTheme.typography.labelMedium,
                    color = g.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onTogglePlay, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = if (audioState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Phát/Tạm dừng",
                    tint = g.accentCyan
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Bài tiếp", tint = g.textPrimary)
            }
            IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = g.textMuted, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/**
 * Thanh đa Tab tài liệu đang mở song song (Word / Excel / PPTX / PDF / Text / EPUB).
 */
@Composable
fun OpenDocumentTabsBar(
    tabs: List<ActiveViewer>,
    activeKey: String?,
    onSelectTab: (ActiveViewer) -> Unit,
    onCloseTab: (ActiveViewer) -> Unit,
    onAddTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (tabs.isEmpty()) return
    val g = LocalLiquidGlass.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(g.bgBase.copy(alpha = 0.94f))
            .statusBarsPadding()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { tab ->
            val key = tab.tabKeyOrNull() ?: return@forEach
            val label = tab.tabLabelOrNull() ?: "Tài liệu"
            val isActive = key == activeKey
            val accent = when (tab) {
                is ActiveViewer.Docx -> Color(FileCategory.WORD.accentHex)
                is ActiveViewer.Xlsx -> Color(FileCategory.EXCEL.accentHex)
                is ActiveViewer.Pptx -> Color(FileCategory.PPT.accentHex)
                is ActiveViewer.Pdf -> Color(FileCategory.PDF.accentHex)
                is ActiveViewer.Epub -> Color(FileCategory.EBOOK.accentHex)
                else -> g.accentCyan
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isActive) accent.copy(alpha = 0.22f) else g.glassSurface)
                    .border(
                        1.dp,
                        if (isActive) accent.copy(alpha = 0.72f) else g.glassBorderBottom,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelectTab(tab) }
                    .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    fontSize = 11.5.sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    color = if (isActive) g.textPrimary else g.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 135.dp)
                )
                Spacer(Modifier.width(2.dp))
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .clickable { onCloseTab(tab) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Đóng tab",
                        tint = g.textMuted,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(g.glassSurface)
                .border(1.dp, g.glassBorderTop, CircleShape)
                .clickable { onAddTab() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Mở thêm tài liệu",
                tint = g.accentCyan,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
