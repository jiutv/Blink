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


/**
 * 播放设置面板（参考 AVBox PlayerSheets 布局，7 个新功能全在这）。
 * 分 4 组：🎬 画面 / 📝 字幕 / ⚡ 播放 / 🔧 其他。
 */
@Composable
internal fun PlaybackSettingsSheet(
    visible: Boolean,
    // 竖屏详情播放页使用底部弹层；横屏/全屏保持右侧抽屉
    bottomSheet: Boolean = false,
    accent: Color,
    speed: Float,
    autoNext: Boolean,
    autoPreload: Boolean,
    subtitles: Boolean,
    audioCount: Int,
    subtitleTrackLabel: String,
    externalSubtitleLabel: String,
    resizeMode: Int,
    kernelPref: String,
    strategyPref: String,
    subtitleOffsetMs: Int,
    subtitleSizeDp: Float,
    screenLocked: Boolean,
    sleepTimerMin: Int,
    isLive: Boolean,
    showOsd: Boolean,
    danmakuEnabled: Boolean,
    danmakuSize: Float,
    danmakuAlpha: Float,
    danmakuSpeed: Float,
    onSpeed: (Float) -> Unit,
    onAutoNext: () -> Unit,
    onAutoPreload: () -> Unit,
    onSubtitles: () -> Unit,
    onSubtitleTrack: () -> Unit,
    onPickSubtitle: () -> Unit,
    onAudio: () -> Unit,
    onResize: (Int) -> Unit,
    onKernel: (String) -> Unit,
    onStrategy: (String) -> Unit,
    onSubtitleOffset: (Int) -> Unit,
    onSubtitleSize: (Float) -> Unit,
    onScreenLock: (Boolean) -> Unit,
    onSleepTimer: (Int) -> Unit,
    onPip: () -> Unit,
    onRetry: () -> Unit,
    onFullscreen: () -> Unit,
    onToggleOsd: () -> Unit,
    onToggleDanmaku: () -> Unit,
    onDanmakuSize: (Float) -> Unit,
    onDanmakuAlpha: (Float) -> Unit,
    onDanmakuSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val skin = LocalPlayerSkin.current
    val scrimInteraction = remember { MutableInteractionSource() }
    val contentInteraction = remember { MutableInteractionSource() }
    // 0 = 播放参数，1 = 画面
    var tab by remember { mutableIntStateOf(0) }

    // 画面比例（Media3 1.11.1 常量从 PlayerView 移到 AspectRatioFrameLayout）
    val resizeEntries = ResizeOptions
    val resizeLabels = resizeEntries.map { it.second }
    val resizeSelected = resizeEntries.indexOfFirst { it.first == resizeMode }.coerceAtLeast(0)

    val speedOptions = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f, 4f)
    val speedLabels = speedOptions.map { formatSpeed(it) }
    val speedSelected = speedOptions.indexOfFirst { kotlin.math.abs(it - speed) < 0.01f }.coerceAtLeast(2)

    // 播放内核（决定播放器实现）与解码策略（只控制硬解/软解）
    val kernelOptions = listOf(
        "EXO_FFMPEG" to "Media3+FFmpeg",
        "EXO_DEFAULT" to "Media3",
        "MEDIA_PLAYER" to "系统",
    )
    val kernelLabels = kernelOptions.map { it.second }
    val kernelSelected = kernelOptions.indexOfFirst { it.first == kernelPref }.coerceAtLeast(0)

    val strategyOptions = listOf(
        "AUTO" to "自动",
        "HARDWARE" to "硬解",
        "SOFTWARE" to "软解",
    )
    val strategyLabels = strategyOptions.map { it.second }
    val strategySelected = strategyOptions.indexOfFirst { it.first == strategyPref }.coerceAtLeast(0)

    // 定时关闭
    val sleepOptions = listOf(0 to "关", 15 to "15 分", 30 to "30 分", 60 to "60 分", 120 to "120 分")
    val sleepLabels = sleepOptions.map { it.second }
    val sleepSelected = sleepOptions.indexOfFirst { it.first == sleepTimerMin }.coerceAtLeast(0)

    // 弹幕样式选项
    val danmakuSizeOptions = listOf(14f, 18f, 24f)
    val danmakuSizeLabels = listOf("小", "中", "大")
    val danmakuSizeSelected = danmakuSizeOptions.indexOfFirst {
        kotlin.math.abs(it - danmakuSize) < 0.5f
    }.coerceAtLeast(1)
    val danmakuAlphaOptions = listOf(0.4f, 0.7f, 0.95f)
    val danmakuAlphaLabels = listOf("40%", "70%", "95%")
    val danmakuAlphaSelected = danmakuAlphaOptions.indexOfFirst {
        kotlin.math.abs(it - danmakuAlpha) < 0.05f
    }.coerceAtLeast(2)
    val danmakuSpeedOptions = listOf(0.7f, 1f, 1.6f)
    val danmakuSpeedLabels = listOf("慢", "正常", "快")
    val danmakuSpeedSelected = danmakuSpeedOptions.indexOfFirst {
        kotlin.math.abs(it - danmakuSpeed) < 0.05f
    }.coerceAtLeast(1)

    // 共享内容：双 Tab + 各组设置项（右侧抽屉与底部弹层复用同一份）
    val settingsContent: @Composable ColumnScope.() -> Unit = {
        // 双 Tab：播放参数 / 画面
        Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(skin.surfaceAlt)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf("播放参数", "画面").forEachIndexed { idx, label ->
                        val selected = tab == idx
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (selected) accent.copy(alpha = 0.22f) else Color.Transparent)
                                .clickable { tab = idx }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (selected) accent else skin.muted,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))

                // 内容区独立滚动，标题和 Tab 固定
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (tab == 1) {
                // ── 🎬 画面 ──────────────────────────────────
                GroupHeader("🎬 画面")
                Spacer(Modifier.height(8.dp))
                FieldLabel("画面比例")
                Spacer(Modifier.height(6.dp))
                SheetChipRow(labels = resizeLabels, selected = resizeSelected, accent = accent) { idx ->
                    onResize(resizeEntries[idx].first)
                }
                Spacer(Modifier.height(14.dp))
                FieldLabel("播放内核")
                Spacer(Modifier.height(6.dp))
                SheetChipRow(labels = kernelLabels, selected = kernelSelected, accent = accent) { idx ->
                    onKernel(kernelOptions[idx].first)
                }
                if (kernelPref != "MEDIA_PLAYER") {
                    Spacer(Modifier.height(14.dp))
                    FieldLabel("解码策略")
                    Spacer(Modifier.height(6.dp))
                    SheetChipRow(labels = strategyLabels, selected = strategySelected, accent = accent) { idx ->
                        onStrategy(strategyOptions[idx].first)
                    }
                } else {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "系统 MediaPlayer 不支持硬解 / 软解策略",
                        color = skin.muted,
                        fontSize = 11.sp,
                    )
                }
                Spacer(Modifier.height(10.dp))
                SettingRow(
                    label = "播放信息",
                    value = if (showOsd) "显示中" else "关",
                    accent = accent,
                    onClick = onToggleOsd,
                )
                Spacer(Modifier.height(8.dp))
            } else {
                // ── 💬 弹幕 ──────────────────────────────────
                GroupHeader("💬 弹幕")
                Spacer(Modifier.height(8.dp))
                SettingRow("弹幕", if (danmakuEnabled) "开" else "关", accent, onToggleDanmaku)
                if (danmakuEnabled) {
                    Spacer(Modifier.height(8.dp))
                    FieldLabel("字号")
                    Spacer(Modifier.height(6.dp))
                    SheetChipRow(
                        labels = danmakuSizeLabels,
                        selected = danmakuSizeSelected,
                        accent = accent,
                    ) { idx -> onDanmakuSize(danmakuSizeOptions[idx]) }
                    Spacer(Modifier.height(10.dp))
                    FieldLabel("不透明度")
                    Spacer(Modifier.height(6.dp))
                    SheetChipRow(
                        labels = danmakuAlphaLabels,
                        selected = danmakuAlphaSelected,
                        accent = accent,
                    ) { idx -> onDanmakuAlpha(danmakuAlphaOptions[idx]) }
                    Spacer(Modifier.height(10.dp))
                    FieldLabel("速度")
                    Spacer(Modifier.height(6.dp))
                    SheetChipRow(
                        labels = danmakuSpeedLabels,
                        selected = danmakuSpeedSelected,
                        accent = accent,
                    ) { idx -> onDanmakuSpeed(danmakuSpeedOptions[idx]) }
                }
                Spacer(Modifier.height(22.dp))

                // ── ⚡ 播放 ──────────────────────────────────
                GroupHeader("⚡ 播放")
                Spacer(Modifier.height(8.dp))
                FieldLabel("倍速")
                Spacer(Modifier.height(6.dp))
                SheetChipRow(labels = speedLabels, selected = speedSelected, accent = accent) { idx ->
                    onSpeed(speedOptions[idx])
                }
                Spacer(Modifier.height(14.dp))

                if (!isLive) {
                    SettingRow("自动连播", if (autoNext) "开" else "关", accent, onAutoNext)
                    SettingRow("预加载下一集", if (autoPreload) "开" else "关", accent, onAutoPreload)
                    Spacer(Modifier.height(8.dp))
                }
                if (audioCount > 1) {
                    SettingRow("音轨", "$audioCount 条 · 点击切换", accent, onAudio)
                }

                // ── 📝 字幕 ──────────────────────────────────
                if (!isLive) {
                    Spacer(Modifier.height(22.dp))
                    GroupHeader("📝 字幕")
                    Spacer(Modifier.height(8.dp))
                    SettingRow("字幕", if (subtitles) "开" else "关", accent, onSubtitles)
                    Spacer(Modifier.height(4.dp))
                    SettingRow("字幕轨道", subtitleTrackLabel, accent, onSubtitleTrack)
                    Spacer(Modifier.height(4.dp))
                    SettingRow("外挂字幕", externalSubtitleLabel, accent, onPickSubtitle)
                    Spacer(Modifier.height(10.dp))

                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        FieldLabel("字幕延迟")
                        Text(
                            text = formatSubtitleOffset(subtitleOffsetMs),
                            color = accent,
                            fontSize = 12.sp,
                        )
                    }
                    Slider(
                        value = subtitleOffsetMs.toFloat(),
                        onValueChange = { onSubtitleOffset((it / 500f).roundToInt() * 500) },
                        valueRange = 0f..5000f,
                        steps = 9,
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = skin.line,
                        ),
                    )
                    Spacer(Modifier.height(6.dp))

                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        FieldLabel("字幕大小")
                        Text(
                            text = "${subtitleSizeDp.toInt()} sp",
                            color = accent,
                            fontSize = 12.sp,
                        )
                    }
                    Slider(
                        value = subtitleSizeDp,
                        onValueChange = { onSubtitleSize(((it / 2f).roundToInt() * 2f).coerceIn(14f, 40f)) },
                        valueRange = 14f..40f,
                        steps = 12,
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = skin.line,
                        ),
                    )
                }

                Spacer(Modifier.height(22.dp))
                GroupHeader("🕒 定时")
                Spacer(Modifier.height(8.dp))
                SheetChipRow(labels = sleepLabels, selected = sleepSelected, accent = accent) { idx ->
                    onSleepTimer(sleepOptions[idx].first)
                }

                Spacer(Modifier.height(22.dp))
                GroupHeader("🔧 其他")
                Spacer(Modifier.height(8.dp))
                SettingRow(
                    label = if (screenLocked) "画面已锁定" else "画面锁定",
                    value = if (screenLocked) "🔒 开" else "关",
                    accent = accent,
                    onClick = { onScreenLock(!screenLocked) },
                )
                SettingRow("画中画", "进入", accent, onPip)
                SettingRow("重新播放", "从本集开头", accent, onRetry)
                SettingRow("全屏", "横屏观看", accent) {
                    onFullscreen()
                    onDismiss()
                }
            }
            Spacer(Modifier.height(8.dp))
                }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // 横屏/全屏：和选集面板一致的右侧固定宽度抽屉
        val panelWidth = (maxWidth * 0.42f).coerceAtMost(380.dp)
        // 首次挂载时先放在屏幕外，再滑入；关闭时滑回屏幕外
        var entered by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { entered = true }
        val panelOffset by animateDpAsState(
            targetValue = if (entered && visible) 0.dp else panelWidth,
            animationSpec = tween(240),
            label = "settingsPanel",
        )
        val sheetOffset by animateDpAsState(
            targetValue = if (entered && visible) 0.dp else maxHeight,
            animationSpec = tween(240),
            label = "settingsSheet",
        )
        if (bottomSheet) {
            // 详情播放页：底部弹层，对齐详情面板——小横条或点击遮罩关闭
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable(
                        interactionSource = scrimInteraction,
                        indication = null,
                        onClick = onDismiss,
                    ),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.92f)
                        .offset(y = sheetOffset)
                        .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .background(skin.overlaySurface)
                        .clickable(interactionSource = contentInteraction, indication = null) {}
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    // 顶部小横条：点击关闭
                    Box(
                        Modifier
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 36.dp, vertical = 10.dp),
                    ) {
                        Box(
                            Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(skin.muted.copy(alpha = 0.3f)),
                        )
                    }
                    Text(
                        text = "播放设置",
                        color = skin.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(12.dp))
                    settingsContent()
                }
            }
        } else {
            Row(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(
                            interactionSource = scrimInteraction,
                            indication = null,
                            onClick = onDismiss,
                        ),
                )
                Column(
                    Modifier
                        .fillMaxHeight()
                        .width(panelWidth)
                        .offset(x = panelOffset)
                        .background(skin.overlaySurface)
                        .clickable(interactionSource = contentInteraction, indication = null) {}
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    // 标题 + 右上角关闭，与选集面板顶部一致
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "播放设置",
                            color = skin.text,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        ControlCircularButton(
                            icon = Icons.Rounded.Close,
                            contentDesc = "关闭",
                            onClick = onDismiss,
                            useSkin = true,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    settingsContent()
                }
            }
        }
    }
}

private fun formatSubtitleOffset(ms: Int): String = when {
    ms == 0 -> "同步"
    ms > 0 -> "+${ms / 1000f}s".trimEnd('0').trimEnd('.') + "s"
    else -> "-${-ms / 1000f}s".trimEnd('0').trimEnd('.') + "s"
}


@Composable
private fun GroupHeader(text: String) {
    val skin = LocalPlayerSkin.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = skin.muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .weight(1f)
                .height(0.5.dp)
                .background(skin.line),
        )
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text = text, color = LocalPlayerSkin.current.muted, fontSize = 11.sp)
}

/** AVBox 风格互斥选项行：每个是圆角胶囊，选中态 = 主题色底 + 主题色描边。 */
@Composable
private fun SheetChipRow(
    labels: List<String>,
    selected: Int,
    accent: Color,
    onSelect: (Int) -> Unit,
) {
    val skin = LocalPlayerSkin.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        labels.forEachIndexed { idx, label ->
            val isSelected = idx == selected
            val shape = RoundedCornerShape(10.dp)
            var focused by remember { mutableStateOf(false) }
            val chipScale by animateFloatAsState(
                targetValue = if (isSelected) 1.06f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "chipScale",
            )
            Box(
                Modifier
                    .scale(chipScale)
                    .clip(shape)
                    .background(
                        when {
                            isSelected -> accent.copy(alpha = 0.18f)
                            focused -> skin.surfaceAlt
                            else -> skin.surface
                        },
                    )
                    .then(
                        if (isSelected) Modifier.border(1.2.dp, accent.copy(alpha = 0.8f), shape)
                        else if (focused) Modifier.border(1.dp, skin.line, shape)
                        else Modifier,
                    )
                    .onFocusChanged { focused = it.isFocused }
                    .clickable { onSelect(idx) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = label,
                    color = if (isSelected) accent else skin.text,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }
}

@Composable
private fun SettingRow(
    label: String,
    value: String,
    accent: Color,
    onClick: () -> Unit,
) {
    val skin = LocalPlayerSkin.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (focused) skin.surfaceAlt else Color.Transparent)
            .then(if (focused) Modifier.border(1.dp, accent.copy(alpha = 0.6f), shape) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, color = skin.text, fontSize = 14.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = value, color = accent, fontSize = 12.sp)
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = accent.copy(alpha = 0.6f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
