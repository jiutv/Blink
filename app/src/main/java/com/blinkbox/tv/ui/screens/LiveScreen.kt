package com.blinkbox.tv.ui.screens

import android.app.Activity
import android.content.Context
import android.os.BatteryManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.blinkbox.tv.model.EpgProgram
import com.blinkbox.tv.model.LiveChannel
import com.blinkbox.tv.model.LiveGroup
import com.blinkbox.tv.ui.theme.BlinkTheme
import com.blinkbox.tv.ui.theme.LocalAccent
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 直播页：顶部播放器 + 紧凑信息栏 + 左分组/右频道列表。
 * 网页直播也内嵌在顶部播放器里，不再单独打开页面。
 */
@Composable
fun LiveScreen(
    groups: List<LiveGroup>,
    programs: Map<String, List<EpgProgram>>,
    favorites: Set<String>,
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onToggleFavorite: (LiveChannel) -> Unit,
    onFullscreen: (LiveChannel) -> Unit,
    onOpenConfig: () -> Unit,
    onBack: () -> Unit,
    initialChannel: LiveChannel? = null,
    epgUnavailable: Boolean = false,
    onChannelSelected: (LiveChannel) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    val context = LocalContext.current
    var selected by remember { mutableStateOf(initialChannel) }
    var groupIndex by remember { mutableStateOf(0) }
    var settingsOpen by remember { mutableStateOf(false) }
    var videoScale by remember { mutableStateOf("contain") }
    var playbackSpeed by remember { mutableStateOf(1f) }
    var paused by remember { mutableStateOf(false) }
    var webReloadSignal by remember { mutableStateOf(0) }
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true,
            )
        }
    }
    DisposableEffect(Unit) {
        onDispose { player.release() }
    }

    LaunchedEffect(playbackSpeed) {
        runCatching { player.setPlaybackSpeed(playbackSpeed) }
    }

    BackHandler(enabled = settingsOpen) {
        settingsOpen = false
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = System.currentTimeMillis()
        }
    }

    LaunchedEffect(groups) {
        if (selected == null) {
            selected = groups.asSequence()
                .flatMap { it.channels.asSequence() }
                .firstOrNull { it.url.isNotBlank() && !it.isWebViewLive() }
        }
        val target = selected ?: return@LaunchedEffect
        val index = groups.indexOfFirst { group ->
            group.channels.any { it.url == target.url && it.name == target.name }
        }
        if (index >= 0) groupIndex = index
    }

    LaunchedEffect(selected?.url) {
        val channel = selected ?: return@LaunchedEffect
        paused = false
        onChannelSelected(channel)
        val index = groups.indexOfFirst { group ->
            group.channels.any { it.url == channel.url && it.name == channel.name }
        }
        if (index >= 0) groupIndex = index

        if (channel.url.isBlank()) return@LaunchedEffect
        if (channel.isWebViewLive()) {
            runCatching {
                player.pause()
                player.stop()
                player.clearMediaItems()
            }
            return@LaunchedEffect
        }
        val url = com.github.catvod.Proxy.normalize(channel.url)
        if (url.isBlank()) return@LaunchedEffect
        runCatching {
            player.setMediaItem(MediaItem.fromUri(url))
            player.prepare()
            player.playWhenReady = true
        }
    }

    LaunchedEffect(paused, selected?.url) {
        val channel = selected ?: return@LaunchedEffect
        if (channel.isWebViewLive()) return@LaunchedEffect
        if (paused) player.pause() else player.play()
    }

    val currentGroup = groups.getOrNull(groupIndex)
    val currentProgram = selected?.let { channel ->
        programs[channelKey(channel)]?.firstOrNull { it.isLive(now) }
    }
    val baseWebChannels = remember(groups) {
        groups.asSequence()
            .flatMap { it.channels.asSequence() }
            .filter { it.isWebViewLive() }
            .distinctBy { it.name to it.url }
            .toList()
    }
    val webChannels = remember(baseWebChannels, selected?.url) {
        val current = selected
        if (current != null && current.isWebViewLive() &&
            baseWebChannels.none { it.url == current.url && it.name == current.name }
        ) {
            baseWebChannels + current
        } else {
            baseWebChannels
        }
    }
    val webIndex = webChannels.indexOfFirst {
        it.url == selected?.url && it.name == selected?.name
    }.coerceAtLeast(0)

    val colors = BlinkTheme.colors
    HideStatusBar()

    Box(
        modifier
            .fillMaxSize()
            .background(colors.ink)
            .navigationBarsPadding(),
    ) {
        Column(Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val playerHeight = minOf(maxWidth * 9f / 16f, maxHeight * 0.52f)
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    LivePlayerCard(
                        channel = selected,
                        player = player,
                        videoScale = videoScale,
                        playbackSpeed = playbackSpeed,
                        paused = paused,
                        webReloadSignal = webReloadSignal,
                        webChannels = webChannels,
                        webIndex = webIndex,
                        nowMs = now,
                        onBack = onBack,
                        onTogglePause = { paused = !paused },
                        onRefresh = {
                            if (selected?.isWebViewLive() == true) {
                                webReloadSignal += 1
                            } else {
                                runCatching {
                                    player.prepare()
                                    player.playWhenReady = !paused
                                    if (!paused) player.play()
                                }
                            }
                        },
                        onFullscreen = { selected?.let(onFullscreen) },
                        modifier = Modifier
                            .height(playerHeight)
                            .aspectRatio(16f / 9f),
                    )
                }
            }

            selected?.let { channel ->
                LiveControlBar(
                    channel = channel,
                    program = currentProgram,
                    favorite = channelKey(channel) in favorites,
                    onToggleFavorite = { onToggleFavorite(channel) },
                    onOpenSettings = { settingsOpen = true },
                )
            }

        when {
            loading -> CenterHint("正在加载直播源…")
            error != null && groups.isEmpty() -> Column(
                Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("直播加载失败：$error", color = Color(0xFFFF8A80), fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                Text(
                    "重新加载",
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(LocalAccent.current.primary)
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            groups.isEmpty() -> CenterHint("配置接口后，这里会显示直播频道")

            else -> Row(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.card)
                    .padding(8.dp),
            ) {
                LazyColumn(
                    modifier = Modifier
                        .weight(0.34f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    itemsIndexed(groups) { index, group ->
                        GroupRow(
                            name = group.name,
                            count = group.channels.size,
                            selected = index == groupIndex,
                            onClick = { groupIndex = index },
                        )
                    }
                }

                Box(
                    Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp)
                        .background(colors.line.copy(alpha = 0.5f)),
                )

                LazyColumn(
                    modifier = Modifier
                        .weight(0.66f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(start = 8.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val channels = currentGroup?.channels.orEmpty()
                    if (epgUnavailable && channels.isNotEmpty()) {
                        item {
                            Text(
                                text = "节目单源暂不可用，不影响直播播放",
                                color = colors.text.copy(alpha = 0.45f),
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            )
                        }
                    }
                    itemsIndexed(channels) { index, channel ->
                        val active = selected?.let {
                            it.url == channel.url && it.name == channel.name
                        } == true
                        ChannelRow(
                            number = index + 1,
                            channel = channel,
                            program = programs[channelKey(channel)]?.firstOrNull { it.isLive(now) },
                            selected = active,
                            favorite = channelKey(channel) in favorites,
                            onClick = { selected = channel },
                            onToggleFavorite = { onToggleFavorite(channel) },
                        )
                    }
                }
            }
        }
        if (settingsOpen) {
            selected?.let { channel ->
                LiveSettingsSheet(
                    channel = channel,
                    favorite = channelKey(channel) in favorites,
                    scale = videoScale,
                    speed = playbackSpeed,
                    onScale = { videoScale = it },
                    onSpeed = { playbackSpeed = it },
                    onToggleFavorite = { onToggleFavorite(channel) },
                    onRefresh = onRetry,
                    onOpenConfig = {
                        settingsOpen = false
                        onOpenConfig()
                    },
                    onDismiss = { settingsOpen = false },
                )
            }
        }
    }
}
}

@Composable
private fun HideStatusBar() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.hide(WindowInsetsCompat.Type.statusBars())
        onDispose {
            controller?.show(WindowInsetsCompat.Type.statusBars())
        }
    }
}

@Composable
private fun CenterHint(text: String) {
    Box(
        Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = BlinkTheme.colors.muted, fontSize = 13.sp)
    }
}

@Composable
private fun LiveControlBar(
    channel: LiveChannel,
    program: EpgProgram?,
    favorite: Boolean,
    onToggleFavorite: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = BlinkTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.card)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = channel.name,
                color = colors.text,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = program?.let { "${formatClock(it.startMs)}  ${it.title}" } ?: channel.group,
                color = colors.muted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = if (favorite) "★" else "☆",
            color = if (favorite) Color(0xFFFFC857) else colors.muted,
            fontSize = 20.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onToggleFavorite)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        Icon(
            imageVector = Icons.Rounded.Settings,
            contentDescription = "直播设置",
            tint = colors.text,
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onOpenSettings)
                .padding(6.dp),
        )
    }
}

@Composable
private fun GroupRow(
    name: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val accent = LocalAccent.current
    val colors = BlinkTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent.primary.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(
            text = name,
            color = if (selected) accent.primary else colors.text.copy(alpha = 0.82f),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "$count 个频道",
            color = if (selected) accent.primary.copy(alpha = 0.75f) else colors.muted,
            fontSize = 10.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun ChannelRow(
    number: Int,
    channel: LiveChannel,
    program: EpgProgram?,
    selected: Boolean,
    favorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val accent = LocalAccent.current
    val colors = BlinkTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent.primary.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = number.toString(),
            color = if (selected) accent.primary else colors.muted,
            fontSize = 11.sp,
            modifier = Modifier.width(30.dp),
        )
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(channelLogoColor(channel.name)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = channel.name.take(1),
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            if (!channel.logo.isNullOrBlank()) {
                AsyncImage(
                    model = channel.logo,
                    contentDescription = channel.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(3.dp),
                )
            }
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = channel.name,
                color = if (selected) accent.primary else colors.text,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = program?.let { "${formatClock(it.startMs)}  ${it.title}" } ?: channel.group,
                color = colors.muted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (favorite) {
            Text(
                text = "★",
                color = Color(0xFFFFC857),
                fontSize = 14.sp,
                modifier = Modifier
                    .clickable(onClick = onToggleFavorite)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun LivePlayerCard(
    channel: LiveChannel?,
    player: ExoPlayer,
    videoScale: String,
    playbackSpeed: Float,
    paused: Boolean,
    webReloadSignal: Int,
    webChannels: List<LiveChannel>,
    webIndex: Int,
    nowMs: Long,
    onBack: () -> Unit,
    onTogglePause: () -> Unit,
    onRefresh: () -> Unit,
    onFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val battery = remember(nowMs) { batteryPercent(context) }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black),
    ) {
        if (channel == null || channel.url.isBlank()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "选择一个频道开始播放",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 13.sp,
                )
            }
            return@Box
        }
        if (channel.isWebViewLive()) {
            WebViewLiveScreen(
                channels = webChannels.ifEmpty { listOf(channel) },
                initialIndex = webIndex,
                onBack = {},
                modifier = Modifier.fillMaxSize(),
                embedded = true,
                videoScale = videoScale,
                playbackSpeed = playbackSpeed,
                playbackPaused = paused,
                reloadSignal = webReloadSignal,
            )
        } else {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                        resizeMode = resizeModeFor(videoScale)
                        this.player = player
                        player.setPlaybackSpeed(playbackSpeed)
                    }
                },
                update = {
                    it.player = player
                    it.resizeMode = resizeModeFor(videoScale)
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        Box(
            Modifier
                .fillMaxWidth()
                .height(76.dp)
                .align(Alignment.TopStart)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.62f), Color.Transparent),
                    ),
                ),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiveOverlayButton(
                    icon = Icons.Rounded.ArrowBackIosNew,
                    description = "返回",
                    buttonSize = 32.dp,
                    iconSize = 17.dp,
                    onClick = onBack,
                )
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = channel.name,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "线路 1/${channel.urls.size.coerceAtLeast(1)}",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 10.sp,
                        maxLines = 1,
                    )
                }
                Text(
                    text = formatClock(nowMs),
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                )
                Spacer(Modifier.width(5.dp))
                BatteryIndicator(percent = battery)
            }
        }

        Box(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f)),
                    ),
                ),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiveOverlayButton(
                    icon = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    description = if (paused) "继续播放" else "暂停",
                    onClick = onTogglePause,
                )
                Spacer(Modifier.width(8.dp))
                LiveOverlayButton(
                    icon = Icons.Rounded.Refresh,
                    description = "刷新",
                    onClick = onRefresh,
                )
                Spacer(Modifier.weight(1f))
                LiveOverlayButton(
                    icon = Icons.Rounded.Fullscreen,
                    description = "全屏播放",
                    onClick = onFullscreen,
                )
            }
        }
    }
}

@Composable
private fun LiveOverlayButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    buttonSize: Dp = 34.dp,
    iconSize: Dp = 20.dp,
) {
    Box(
        Modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = Color.White,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun BatteryIndicator(percent: Int) {
    val level = percent.coerceIn(0, 100)
    Canvas(Modifier.size(width = 22.dp, height = 11.dp)) {
        val stroke = 1.4.dp.toPx()
        val bodyWidth = size.width * 0.86f
        val bodyHeight = size.height
        drawRect(
            color = Color.White.copy(alpha = 0.85f),
            size = Size(bodyWidth, bodyHeight),
            style = Stroke(width = stroke),
        )
        drawRect(
            color = Color.White.copy(alpha = 0.85f),
            topLeft = Offset(bodyWidth + stroke, bodyHeight * 0.3f),
            size = Size(size.width * 0.07f, bodyHeight * 0.4f),
        )
        drawRect(
            color = if (level <= 20) Color(0xFFFF5252) else Color.White.copy(alpha = 0.9f),
            topLeft = Offset(stroke, stroke),
            size = Size(
                (bodyWidth - stroke * 2f) * (level / 100f),
                bodyHeight - stroke * 2f,
            ),
        )
    }
}

private fun batteryPercent(context: Context): Int {
    val manager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val value = manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
    return if (value in 0..100) value else 100
}

private fun resizeModeFor(scale: String): Int = when (scale) {
    "fill" -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    "cover" -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
}

@Composable
private fun LiveSettingsSheet(
    channel: LiveChannel,
    favorite: Boolean,
    scale: String,
    speed: Float,
    onScale: (String) -> Unit,
    onSpeed: (Float) -> Unit,
    onToggleFavorite: () -> Unit,
    onRefresh: () -> Unit,
    onOpenConfig: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = BlinkTheme.colors
    val accent = LocalAccent.current
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .background(colors.card)
                .clickable { }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "直播设置",
                        color = colors.text,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = channel.name,
                        color = colors.muted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "关闭",
                    color = colors.muted,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }

            Spacer(Modifier.height(18.dp))
            LiveSettingLabel("画面比例")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "contain" to "自适应",
                    "fill" to "拉伸",
                    "cover" to "裁剪",
                ).forEach { (value, label) ->
                    LiveSettingChip(label, scale == value) { onScale(value) }
                }
            }

            Spacer(Modifier.height(18.dp))
            LiveSettingLabel("播放速度")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { value ->
                    LiveSettingChip(
                        label = if (value == value.toInt().toFloat()) "${value.toInt()}x" else "${value}x",
                        selected = speed == value,
                    ) { onSpeed(value) }
                }
            }

            Spacer(Modifier.height(18.dp))
            LiveSettingAction(
                title = if (favorite) "取消收藏" else "收藏当前频道",
                subtitle = if (favorite) "已加入直播收藏" else "加入直播收藏",
                accent = accent.primary,
                onClick = onToggleFavorite,
            )
            LiveSettingAction(
                title = "直播源管理",
                subtitle = "管理分组、启用或禁用直播源",
                accent = accent.primary,
                onClick = onOpenConfig,
            )
            LiveSettingAction(
                title = "刷新直播源",
                subtitle = "重新拉取频道和节目单",
                accent = accent.primary,
                onClick = {
                    onRefresh()
                    onDismiss()
                },
            )
        }
    }
}

@Composable
private fun LiveSettingLabel(text: String) {
    Text(
        text = text,
        color = BlinkTheme.colors.text,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun LiveSettingChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = BlinkTheme.colors
    val accent = LocalAccent.current
    Text(
        text = label,
        color = if (selected) accent.primary else colors.text.copy(alpha = 0.78f),
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selected) accent.primary.copy(alpha = 0.14f)
                else colors.ink.copy(alpha = 0.55f),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

@Composable
private fun LiveSettingAction(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
) {
    val colors = BlinkTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = colors.muted, fontSize = 10.sp)
        }
        Text("›", color = accent, fontSize = 20.sp)
    }
}

private fun channelKey(channel: LiveChannel): String =
    channel.tvgId?.takeIf { it.isNotBlank() }
        ?: channel.tvgName?.takeIf { it.isNotBlank() }
        ?: channel.name

private fun formatClock(ms: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))

private val channelLogoColors = listOf(
    Color(0xFFE5835A),
    Color(0xFFD9A05B),
    Color(0xFF7FA88B),
    Color(0xFF6E8FB5),
    Color(0xFF9B7EB8),
    Color(0xFFC77C8E),
)

private fun channelLogoColor(name: String): Color =
    channelLogoColors[(name.hashCode() and 0x7FFFFFFF) % channelLogoColors.size]

internal fun LiveChannel.isWebViewLive(): Boolean {
    fun isWeb(raw: String): Boolean {
        val text = raw.trim()
        return text.startsWith("webview://", ignoreCase = true) ||
            text.startsWith("video://", ignoreCase = true)
    }
    return isWeb(url) || urls.any { isWeb(it) }
}
