package com.blinkbox.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** 播放设置面板各子区块的作用域：本界面的入参、派生选项与回调。 */
internal data class PlaybackSettingsScope(
    val accent: Color,
    val speed: Float,
    val autoNext: Boolean,
    val autoPreload: Boolean,
    val subtitles: Boolean,
    val audioCount: Int,
    val subtitleTrackLabel: String,
    val externalSubtitleLabel: String,
    val resizeMode: Int,
    val kernelPref: String,
    val strategyPref: String,
    val subtitleOffsetMs: Int,
    val subtitleSizeDp: Float,
    val screenLocked: Boolean,
    val sleepTimerMin: Int,
    val isLive: Boolean,
    val showOsd: Boolean,
    val danmakuEnabled: Boolean,
    val danmakuSize: Float,
    val danmakuAlpha: Float,
    val danmakuSpeed: Float,
    val onSpeed: (Float) -> Unit,
    val onAutoNext: () -> Unit,
    val onAutoPreload: () -> Unit,
    val onSubtitles: () -> Unit,
    val onSubtitleTrack: () -> Unit,
    val onPickSubtitle: () -> Unit,
    val onAudio: () -> Unit,
    val onResize: (Int) -> Unit,
    val onKernel: (String) -> Unit,
    val onStrategy: (String) -> Unit,
    val onSubtitleOffset: (Int) -> Unit,
    val onSubtitleSize: (Float) -> Unit,
    val onScreenLock: (Boolean) -> Unit,
    val onSleepTimer: (Int) -> Unit,
    val onPip: () -> Unit,
    val onRetry: () -> Unit,
    val onFullscreen: () -> Unit,
    val onToggleOsd: () -> Unit,
    val onToggleDanmaku: () -> Unit,
    val onDanmakuSize: (Float) -> Unit,
    val onDanmakuAlpha: (Float) -> Unit,
    val onDanmakuSpeed: (Float) -> Unit,
    val onDismiss: () -> Unit,
) {
    // 画面比例（Media3 1.11.1 常量从 PlayerView 移到 AspectRatioFrameLayout）
    val resizeEntries: List<Pair<Int, String>> get() = ResizeOptions
    val resizeLabels: List<String> get() = resizeEntries.map { it.second }
    val resizeSelected: Int
        get() = resizeEntries.indexOfFirst { it.first == resizeMode }.coerceAtLeast(0)

    val speedOptions: List<Float> get() = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f, 4f)
    val speedLabels: List<String> get() = speedOptions.map { formatSpeed(it) }
    val speedSelected: Int
        get() = speedOptions.indexOfFirst { kotlin.math.abs(it - speed) < 0.01f }.coerceAtLeast(2)

    // 播放内核（决定播放器实现）与解码策略（只控制硬解/软解）
    val kernelOptions: List<Pair<String, String>> get() = listOf(
        "EXO_FFMPEG" to "Media3+FFmpeg",
        "EXO_DEFAULT" to "Media3",
        "MEDIA_PLAYER" to "系统",
    )
    val kernelLabels: List<String> get() = kernelOptions.map { it.second }
    val kernelSelected: Int
        get() = kernelOptions.indexOfFirst { it.first == kernelPref }.coerceAtLeast(0)

    val strategyOptions: List<Pair<String, String>> get() = listOf(
        "AUTO" to "自动",
        "HARDWARE" to "硬解",
        "SOFTWARE" to "软解",
    )
    val strategyLabels: List<String> get() = strategyOptions.map { it.second }
    val strategySelected: Int
        get() = strategyOptions.indexOfFirst { it.first == strategyPref }.coerceAtLeast(0)

    // 定时关闭
    val sleepOptions: List<Pair<Int, String>>
        get() = listOf(0 to "关", 15 to "15 分", 30 to "30 分", 60 to "60 分", 120 to "120 分")
    val sleepLabels: List<String> get() = sleepOptions.map { it.second }
    val sleepSelected: Int
        get() = sleepOptions.indexOfFirst { it.first == sleepTimerMin }.coerceAtLeast(0)

    // 弹幕样式选项
    val danmakuSizeOptions: List<Float> get() = listOf(14f, 18f, 24f)
    val danmakuSizeLabels: List<String> get() = listOf("小", "中", "大")
    val danmakuSizeSelected: Int
        get() = danmakuSizeOptions.indexOfFirst {
            kotlin.math.abs(it - danmakuSize) < 0.5f
        }.coerceAtLeast(1)
    val danmakuAlphaOptions: List<Float> get() = listOf(0.4f, 0.7f, 0.95f)
    val danmakuAlphaLabels: List<String> get() = listOf("40%", "70%", "95%")
    val danmakuAlphaSelected: Int
        get() = danmakuAlphaOptions.indexOfFirst {
            kotlin.math.abs(it - danmakuAlpha) < 0.05f
        }.coerceAtLeast(2)
    val danmakuSpeedOptions: List<Float> get() = listOf(0.7f, 1f, 1.6f)
    val danmakuSpeedLabels: List<String> get() = listOf("慢", "正常", "快")
    val danmakuSpeedSelected: Int
        get() = danmakuSpeedOptions.indexOfFirst {
            kotlin.math.abs(it - danmakuSpeed) < 0.05f
        }.coerceAtLeast(1)
}

/** 顶部双 Tab：播放参数 / 画面。 */
@Composable
internal fun PlaybackSettingsTabHeader(
    tab: Int,
    accent: Color,
    onTab: (Int) -> Unit,
) {
    val skin = LocalPlayerSkin.current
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
                    .clickable { onTab(idx) }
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
}

@Composable
internal fun PlaybackSettingsScope.PictureSettingsSection() {
    val skin = LocalPlayerSkin.current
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
}

@Composable
internal fun PlaybackSettingsScope.DanmakuSettingsSection() {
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
}

@Composable
internal fun PlaybackSettingsScope.PlaybackSettingsSection() {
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
}

@Composable
internal fun PlaybackSettingsScope.SubtitleSettingsSection() {
    val skin = LocalPlayerSkin.current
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
}

@Composable
internal fun PlaybackSettingsScope.SleepTimerSettingsSection() {
    Spacer(Modifier.height(22.dp))
    GroupHeader("🕒 定时")
    Spacer(Modifier.height(8.dp))
    SheetChipRow(labels = sleepLabels, selected = sleepSelected, accent = accent) { idx ->
        onSleepTimer(sleepOptions[idx].first)
    }
}

@Composable
internal fun PlaybackSettingsScope.OtherSettingsSection() {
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
