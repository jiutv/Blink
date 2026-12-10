package com.blinkbox.tv.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    val scope = PlaybackSettingsScope(
        accent = accent, speed = speed, autoNext = autoNext,
        autoPreload = autoPreload, subtitles = subtitles, audioCount = audioCount,
        subtitleTrackLabel = subtitleTrackLabel, externalSubtitleLabel = externalSubtitleLabel,
        resizeMode = resizeMode, kernelPref = kernelPref, strategyPref = strategyPref,
        subtitleOffsetMs = subtitleOffsetMs, subtitleSizeDp = subtitleSizeDp,
        screenLocked = screenLocked, sleepTimerMin = sleepTimerMin, isLive = isLive,
        showOsd = showOsd, danmakuEnabled = danmakuEnabled, danmakuSize = danmakuSize,
        danmakuAlpha = danmakuAlpha, danmakuSpeed = danmakuSpeed, onSpeed = onSpeed,
        onAutoNext = onAutoNext, onAutoPreload = onAutoPreload, onSubtitles = onSubtitles,
        onSubtitleTrack = onSubtitleTrack, onPickSubtitle = onPickSubtitle, onAudio = onAudio,
        onResize = onResize, onKernel = onKernel, onStrategy = onStrategy,
        onSubtitleOffset = onSubtitleOffset, onSubtitleSize = onSubtitleSize,
        onScreenLock = onScreenLock, onSleepTimer = onSleepTimer, onPip = onPip,
        onRetry = onRetry, onFullscreen = onFullscreen, onToggleOsd = onToggleOsd,
        onToggleDanmaku = onToggleDanmaku, onDanmakuSize = onDanmakuSize,
        onDanmakuAlpha = onDanmakuAlpha, onDanmakuSpeed = onDanmakuSpeed, onDismiss = onDismiss,
    )
    PlaybackSettingsSheetLayout(
        visible = visible,
        bottomSheet = bottomSheet,
        accent = accent,
        onDismiss = onDismiss,
        scope = scope,
    )
}

/** 面板外壳：双 Tab 内容 + 底部弹层 / 右侧抽屉两种容器。 */
@Composable
private fun PlaybackSettingsSheetLayout(
    visible: Boolean,
    bottomSheet: Boolean,
    accent: Color,
    onDismiss: () -> Unit,
    scope: PlaybackSettingsScope,
) {
    val scrimInteraction = remember { MutableInteractionSource() }
    val contentInteraction = remember { MutableInteractionSource() }
    // 0 = 播放参数，1 = 画面
    var tab by remember { mutableIntStateOf(0) }

    // 共享内容：双 Tab + 各组设置项（右侧抽屉与底部弹层复用同一份）
    val settingsContent: @Composable ColumnScope.() -> Unit = {
        PlaybackSettingsTabHeader(
            tab = tab,
            accent = accent,
            onTab = { tab = it },
        )
        Spacer(Modifier.height(16.dp))

        // 内容区独立滚动，标题和 Tab 固定
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            if (tab == 1) {
                // ── 🎬 画面 ──────────────────────────────────
                scope.PictureSettingsSection()
            } else {
                scope.DanmakuSettingsSection()
                scope.PlaybackSettingsSection()
                scope.SubtitleSettingsSection()
                scope.SleepTimerSettingsSection()
                scope.OtherSettingsSection()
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
            PlaybackSettingsBottomSheet(
                offsetY = sheetOffset,
                scrimInteraction = scrimInteraction,
                contentInteraction = contentInteraction,
                onDismiss = onDismiss,
                content = settingsContent,
            )
        } else {
            PlaybackSettingsDrawer(
                panelWidth = panelWidth,
                offsetX = panelOffset,
                scrimInteraction = scrimInteraction,
                contentInteraction = contentInteraction,
                onDismiss = onDismiss,
                content = settingsContent,
            )
        }
    }
}

/** 详情播放页：底部弹层，对齐详情面板——小横条或点击遮罩关闭。 */
@Composable
private fun PlaybackSettingsBottomSheet(
    offsetY: Dp,
    scrimInteraction: MutableInteractionSource,
    contentInteraction: MutableInteractionSource,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val skin = LocalPlayerSkin.current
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
                .offset(y = offsetY)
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
            content()
        }
    }
}

/** 横屏/全屏：标题 + 右上角关闭，与选集面板顶部一致。 */
@Composable
private fun PlaybackSettingsDrawer(
    panelWidth: Dp,
    offsetX: Dp,
    scrimInteraction: MutableInteractionSource,
    contentInteraction: MutableInteractionSource,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val skin = LocalPlayerSkin.current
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
                .offset(x = offsetX)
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
            content()
        }
    }
}
