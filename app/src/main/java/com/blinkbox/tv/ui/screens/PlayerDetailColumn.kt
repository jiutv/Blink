package com.blinkbox.tv.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.OpenableColumns
import android.util.Rational
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Comment
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.text.Cue
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL
import androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
import androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT
import androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
import androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM
import androidx.media3.ui.PlayerView
import com.blinkbox.tv.data.DanmakuItem
import com.blinkbox.tv.data.DanmakuLoader
import com.blinkbox.tv.data.EpisodeMatcher
import com.blinkbox.tv.data.PlaybackHttp
import com.blinkbox.tv.model.Episode
import com.blinkbox.tv.model.HistoryEntry
import com.blinkbox.tv.model.MediaDetail
import com.blinkbox.tv.model.MediaItem
import com.blinkbox.tv.cast.DlnaCast
import com.blinkbox.tv.cast.DlnaDevice
import com.blinkbox.tv.model.PlaybackSkip
import com.blinkbox.tv.model.PlaybackSource
import com.blinkbox.tv.model.PlaybackTimeshift
import com.blinkbox.tv.ui.theme.AccentPalette
import com.blinkbox.tv.ui.theme.BlinkTheme
import com.blinkbox.tv.ui.components.DanmakuOverlay
import com.blinkbox.tv.ui.components.PosterArt
import com.blinkbox.tv.ui.components.rememberImageModel
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt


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

@Composable
internal fun PlayerDetailColumn(
    modifier: Modifier,
    playerSkin: PlayerSkin,
    item: MediaItem,
    detail: MediaDetail?,
    isFavorite: Boolean,
    accent: AccentPalette,
    isLive: Boolean,
    episodes: List<Episode>,
    groups: List<String>,
    groupIndex: Int,
    index: Int,
    episodesDescending: Boolean,
    danmakuEnabled: Boolean,
    sourceCandidates: List<MediaItem>,
    sourceSearching: Boolean,
    sessionPositions: Map<String, Pair<Long, Long>>,
    resumeSnapshot: HistoryEntry?,
    startPositionMs: Long,
    playPosition: Int,
    playDuration: Int,
    resumeDismissed: Boolean,
    currentEpisode: Episode?,
    player: ExoPlayer,
    onToggleFavorite: () -> Unit,
    onFindSources: () -> Unit,
    onSwitchSource: (MediaItem, String?, Int, Long) -> Unit,
    jumpToGroup: (Int) -> Unit,
    playEpisode: (Episode, Long) -> Unit,
    onShowSynopsis: () -> Unit,
    onDismissResume: () -> Unit,
    onResumeEpisode: (Int, Long) -> Unit,
    onToggleDanmaku: () -> Unit,
    onOpenCast: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleOrder: () -> Unit,
    onSelectEpisode: (Int) -> Unit,
) {
    Column(modifier) {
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

                        Column(Modifier.weight(1f)) {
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
                            // 收藏 / 详情：两个入口样式保持一致
                            Spacer(Modifier.height(6.dp))
                            Row(
                                Modifier.align(Alignment.End),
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
                    }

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

                    Spacer(Modifier.height(16.dp))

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

                    // 换源候选
                    if (sourceSearching || sourceCandidates.isNotEmpty()) {
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = if (sourceSearching) "搜索源中…" else "可换源",
                            color = playerSkin.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(sourceCandidates, key = { _, c -> "${c.siteKey}-${c.id}" }) { _, cand ->
                                var focused by remember { mutableStateOf(false) }
                                val shape = RoundedCornerShape(14.dp)
                                Box(
                                    Modifier
                                        .scale(if (focused) 1.05f else 1f)
                                        .clip(shape)
                                        .background(
                                            if (focused) playerSkin.surfaceAlt else playerSkin.surface,
                                        )
                                        .then(
                                            if (focused) {
                                                Modifier.border(1.4.dp, accent.primary.copy(alpha = 0.9f), shape)
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .onFocusChanged { focused = it.isFocused }
                                        .clickable {
                                            onSwitchSource(
                                                cand,
                                                currentEpisode?.name,
                                                index,
                                                player.currentPosition.coerceAtLeast(0L),
                                            )
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(accent.primary.copy(alpha = 0.18f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = cand.siteName.take(1).ifBlank { "源" },
                                                color = accent.primary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(text = cand.name, color = playerSkin.text, fontSize = 12.sp, maxLines = 1)
                                            Text(text = cand.siteName, color = playerSkin.muted, fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 线路切换（放在播放列表上方，即使只有一条线路也显示）
                    if (groups.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "线路",
                                color = playerSkin.text,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            if (groups.size > 1) {
                                Row(
                                    Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { jumpToGroup((groupIndex + 1) % groups.size) }
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "快捷换线",
                                        color = accent.primary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.SwapHoriz,
                                        contentDescription = null,
                                        tint = accent.primary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(groups) { gIdx, name ->
                                val selected = gIdx == groupIndex
                                var focused by remember { mutableStateOf(false) }
                                val shape = RoundedCornerShape(14.dp)
                                Box(
                                    Modifier
                                        .scale(if (focused) 1.05f else 1f)
                                        .clip(shape)
                                        .background(
                                            when {
                                                selected -> accent.primary.copy(alpha = 0.18f)
                                                focused -> playerSkin.surfaceAlt
                                                else -> playerSkin.surface
                                            },
                                        )
                                        .then(
                                            if (focused || selected) {
                                                Modifier.border(1.2.dp, accent.primary.copy(alpha = 0.9f), shape)
                                            } else {
                                                Modifier.border(1.dp, playerSkin.line, shape)
                                            },
                                        )
                                        .onFocusChanged { focused = it.isFocused }
                                        .clickable { jumpToGroup(gIdx) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = name.ifBlank { "线路${gIdx + 1}" },
                                        color = if (selected) accent.primary else playerSkin.muted,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    // ── 播放列表 ──────────────────────────────────
                    Spacer(Modifier.height(22.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = buildString {
                                append("播放列表  ·  共 ${episodes.size} 集")
                                if (groups.size > 1) append("  ·  ${groups.size} 线路")
                                if (episodes.isNotEmpty()) append("  ·  第 ${index + 1} 集")
                            },
                            color = playerSkin.text,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(playerSkin.surfaceAlt)
                                .clickable { onToggleOrder() }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = if (episodesDescending) "倒序" else "正序",
                                color = accent.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    // 剧集（4 列网格，支持正序/倒序）
                    val displayOrder = if (episodesDescending) {
                        episodes.indices.reversed().toList()
                    } else {
                        episodes.indices.toList()
                    }
                    val rows = (displayOrder.size + 3) / 4
                    repeat(rows) { rowIdx ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            repeat(4) { colIdx ->
                                val pos = rowIdx * 4 + colIdx
                                if (pos < displayOrder.size) {
                                    val idx = displayOrder[pos]
                                    val ep = episodes[idx]
                                    val selected = idx == index
                                    val shape = RoundedCornerShape(12.dp)
                                    val sessionProgress = sessionPositions[ep.name]
                                    val resumeFraction = when {
                                        // 当前集跟着播放进度实时走
                                        idx == index && playDuration > 0 ->
                                            (playPosition.toFloat() / playDuration).coerceIn(0f, 1f)
                                        sessionProgress != null && sessionProgress.second > 0L ->
                                            (sessionProgress.first.toFloat() / sessionProgress.second).coerceIn(0f, 1f)
                                        else -> resumeSnapshot?.episodePositions?.get(ep.name)?.progress
                                            ?: resumeSnapshot
                                                ?.takeIf { it.episodeName == ep.name && it.durationMs > 0L }
                                                ?.progress
                                            ?: 0f
                                    }
                                    var focused by remember { mutableStateOf(false) }
                                    val epBg = when {
                                        selected -> accent.primary.copy(alpha = 0.18f)
                                        focused -> playerSkin.surfaceAlt
                                        else -> playerSkin.surface
                                    }
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .scale(if (focused) 1.04f else 1f)
                                            .clip(shape)
                                            .background(epBg)
                                            .then(
                                                when {
                                                    selected -> Modifier.border(
                                                        1.2.dp,
                                                        accent.primary.copy(alpha = 0.7f),
                                                        shape,
                                                    )
                                                    focused -> Modifier.border(
                                                        1.4.dp,
                                                        accent.primary.copy(alpha = 0.9f),
                                                        shape,
                                                    )
                                                    else -> Modifier.border(1.dp, playerSkin.line, shape)
                                                },
                                            )
                                            .onFocusChanged { focused = it.isFocused }
                                            .clickable { onSelectEpisode(idx) }
                                            .padding(vertical = 11.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = ep.name,
                                            color = if (selected) accent.primary else playerSkin.text,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1,
                                        )
                                        if (resumeFraction > 0.01f) {
                                            Box(
                                                Modifier
                                                    .align(Alignment.BottomStart)
                                                    .fillMaxWidth(resumeFraction)
                                                    .height(2.dp)
                                                    .background(accent.primary.copy(alpha = 0.85f)),
                                            )
                                        }
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
    }
}
