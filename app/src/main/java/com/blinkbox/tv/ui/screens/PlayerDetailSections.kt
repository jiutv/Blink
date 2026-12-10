package com.blinkbox.tv.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Comment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.exoplayer.ExoPlayer
import com.blinkbox.tv.model.Episode
import com.blinkbox.tv.model.HistoryEntry
import com.blinkbox.tv.model.MediaDetail
import com.blinkbox.tv.model.MediaItem
import com.blinkbox.tv.ui.components.PosterArt
import com.blinkbox.tv.ui.components.rememberImageModel
import com.blinkbox.tv.ui.theme.AccentPalette
import coil.compose.AsyncImage

/** 播放页详情列各子区块的作用域：本界面的入参与回调。 */
internal data class PlayerDetailScope(
    val playerSkin: PlayerSkin,
    val item: MediaItem,
    val detail: MediaDetail?,
    val isFavorite: Boolean,
    val accent: AccentPalette,
    val isLive: Boolean,
    val episodes: List<Episode>,
    val groups: List<String>,
    val groupIndex: Int,
    val index: Int,
    val episodesDescending: Boolean,
    val danmakuEnabled: Boolean,
    val sourceCandidates: List<MediaItem>,
    val sourceSearching: Boolean,
    val sessionPositions: Map<String, Pair<Long, Long>>,
    val resumeSnapshot: HistoryEntry?,
    val startPositionMs: Long,
    val playPosition: Int,
    val playDuration: Int,
    val resumeDismissed: Boolean,
    val currentEpisode: Episode?,
    val player: ExoPlayer,
    val onToggleFavorite: () -> Unit,
    val onFindSources: () -> Unit,
    val onSwitchSource: (MediaItem, String?, Int, Long) -> Unit,
    val jumpToGroup: (Int) -> Unit,
    val playEpisode: (Episode, Long) -> Unit,
    val onShowSynopsis: () -> Unit,
    val onDismissResume: () -> Unit,
    val onResumeEpisode: (Int, Long) -> Unit,
    val onToggleDanmaku: () -> Unit,
    val onOpenCast: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onToggleOrder: () -> Unit,
    val onSelectEpisode: (Int) -> Unit,
)

@Composable
internal fun PlayerDetailScope.InfoCardSection() {
    // 信息卡
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(playerSkin.surface)
            .border(1.dp, playerSkin.line, RoundedCornerShape(18.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        ItemPosterBox()

        Column(Modifier.weight(1f)) {
            InfoTextBlock()
            // 收藏 / 详情：两个入口样式保持一致
            Spacer(Modifier.height(6.dp))
            InfoActionChips(Modifier.align(Alignment.End))
        }
    }
}

@Composable
private fun PlayerDetailScope.ItemPosterBox() {
    Box(
        Modifier
            .width(88.dp)
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(12.dp))
            .background(playerSkin.surfaceAlt),
    ) {
        var failed by remember(item.poster) { mutableStateOf(false) }
        // 先垫一张同种子的渐变海报，图片加载完成前不会只剩一块纯色
        PosterArt(item.artSeed, Modifier.fillMaxSize(), item.name)
        if (!item.poster.isNullOrBlank() && !failed) {
            AsyncImage(
                model = rememberImageModel(item.poster),
                contentDescription = item.name,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onError = { failed = true },
            )
        }
    }
}

@Composable
private fun PlayerDetailScope.InfoTextBlock() {
    Text(
        text = item.name,
        color = playerSkin.text,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    Spacer(Modifier.height(4.dp))
    val meta = buildList {
        item.typeName?.takeIf { it.isNotBlank() }?.let { add(it) }
        item.year?.takeIf { it.isNotBlank() }?.let { add(it) }
        item.area?.takeIf { it.isNotBlank() }?.let { add(it) }
        item.score?.takeIf { it.isNotBlank() }?.let { add("★ $it") }
        item.remarks?.takeIf { it.isNotBlank() }?.let { add(it) }
    }.joinToString(" · ")
    if (meta.isNotBlank()) {
        Text(
            text = meta,
            color = playerSkin.muted,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    // 站点名、导演、演员各占一排
    item.siteName.takeIf { it.isNotBlank() }?.let { source ->
        Text(
            text = source,
            // 深色用亮金，浅色用深金，保证两种主题下都清晰
            color = if (playerSkin.dark) Color(0xFFFFD166) else Color(0xFFB7791F),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    detail?.director?.trim()?.takeIf { it.isNotBlank() }?.let { director ->
        Text(
            text = "导演：$director",
            color = playerSkin.muted,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    detail?.actors?.trim()?.takeIf { it.isNotBlank() }?.let { actors ->
        Text(
            text = "演员：$actors",
            color = playerSkin.muted,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            // 两排展示，尽量把所有演员都列出来
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlayerDetailScope.InfoActionChips(modifier: Modifier) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(
                    if (isFavorite) {
                        accent.primary.copy(alpha = 0.12f)
                    } else {
                        playerSkin.surfaceAlt
                    },
                )
                .border(
                    1.dp,
                    if (isFavorite) {
                        accent.primary.copy(alpha = 0.5f)
                    } else {
                        playerSkin.line
                    },
                    RoundedCornerShape(50),
                )
                .clickable { onToggleFavorite() }
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = if (isFavorite) "已收藏" else "收藏",
                color = if (isFavorite) accent.primary else playerSkin.text,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (!detail?.content.isNullOrBlank()) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(playerSkin.surfaceAlt)
                    .border(1.dp, playerSkin.line, RoundedCornerShape(50))
                    .clickable { onShowSynopsis() }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "详情 ›",
                    color = playerSkin.text,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
internal fun PlayerDetailScope.ResumeBannerSection() {
    // 续播提示（来自历史记录，仅从详情页进入且从头播放时显示）
    val resumeEpisodeIndex = resumeSnapshot
        ?.takeIf {
            startPositionMs == 0L &&
                it.episodeName.isNotBlank() &&
                it.positionMs > 5000L &&
                it.durationMs > 0L &&
                it.progress < 0.95f &&
                !resumeDismissed
        }
        ?.let { entry -> episodes.indexOfFirst { it.name == entry.episodeName } }
        ?: -1
    val resumeInfo = resumeSnapshot
    if (resumeInfo != null && resumeEpisodeIndex >= 0) {
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(accent.primary.copy(alpha = 0.12f))
                .border(1.dp, accent.primary.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                .clickable {
                    onDismissResume()
                    if (index == resumeEpisodeIndex) {
                        episodes.getOrNull(resumeEpisodeIndex)?.let {
                            playEpisode(it, resumeInfo.positionMs)
                        }
                    } else {
                        onResumeEpisode(resumeEpisodeIndex, resumeInfo.positionMs)
                    }
                }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = accent.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "上次看到 ${resumeInfo.episodeName}",
                    color = playerSkin.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
                Text(
                    text = "${formatTime(resumeInfo.positionMs.toInt())} · 点击继续",
                    color = playerSkin.muted,
                    fontSize = 11.sp,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = accent.primary.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
internal fun PlayerDetailScope.MainActionSection() {
    // 主操作：图标 + 文案，等距排布
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!isLive) {
            FocusAction(
                icon = Icons.Rounded.SwapHoriz,
                label = if (sourceCandidates.isNotEmpty()) {
                    "换源 ${sourceCandidates.size}"
                } else {
                    "换源"
                },
                onClick = onFindSources,
            )
        }
        FocusAction(
            icon = Icons.Rounded.Comment,
            label = if (danmakuEnabled) "弹幕开" else "弹幕关",
            active = danmakuEnabled,
            onClick = onToggleDanmaku,
        )
        FocusAction(
            icon = Icons.Rounded.Cast,
            label = "投屏",
            onClick = onOpenCast,
        )
        FocusAction(
            icon = Icons.Rounded.Settings,
            label = "设置",
            onClick = onOpenSettings,
        )
    }
}

/** 播放页主操作：圆形图标 + 文字，手机与遥控器都适用。 */
@Composable
private fun FocusAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val skin = LocalPlayerSkin.current
    val accent = skin.accent
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.1f else 1f,
        animationSpec = tween(140),
        label = "action",
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(46.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(
                    when {
                        active -> accent.copy(alpha = 0.18f)
                        focused -> skin.surfaceAlt
                        else -> skin.surface
                    },
                )
                .then(
                    if (focused) Modifier.border(1.4.dp, accent.copy(alpha = 0.9f), CircleShape) else Modifier,
                )
                .onFocusChanged { focused = it.isFocused }
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) accent else skin.text,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            color = if (active) accent else skin.muted,
            fontSize = 10.sp,
            maxLines = 1,
        )
    }
}
