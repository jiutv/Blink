package com.blinkbox.tv.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.blinkbox.tv.model.EpgProgram
import com.blinkbox.tv.model.LiveChannel
import com.blinkbox.tv.model.LiveGroup
import com.blinkbox.tv.ui.theme.LocalAccent
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val LiveBg = Color(0xFF0B0B0D)
private val LivePanel = Color(0xFF17171B)
private val LiveSelected = Color(0xFF2A2023)
private val LiveText = Color(0xFFF2F2F5)
private val LiveMuted = Color(0xFF9595A0)
private val LiveLine = Color(0xFF2A2A31)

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
    initialChannel: LiveChannel? = null,
    onChannelSelected: (LiveChannel) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    val context = LocalContext.current
    var selected by remember { mutableStateOf(initialChannel) }
    var groupIndex by remember { mutableStateOf(0) }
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

    val currentGroup = groups.getOrNull(groupIndex)
    val currentProgram = selected?.let { channel ->
        programs[channelKey(channel)]?.firstOrNull { it.isLive(now) }
    }

    Column(
        modifier
            .fillMaxSize()
            .background(LiveBg),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val playerHeight = minOf(maxWidth * 9f / 16f, maxHeight * 0.52f)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                LivePlayerCard(
                    channel = selected,
                    player = player,
                    modifier = Modifier
                        .height(playerHeight)
                        .aspectRatio(16f / 9f),
                )
            }
        }

        if (selected != null) {
            LiveControlBar(
                channel = selected!!,
                program = currentProgram,
                favorite = channelKey(selected!!) in favorites,
                onToggleFavorite = { onToggleFavorite(selected!!) },
                onFullscreen = { selected?.let(onFullscreen) },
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
                    .padding(horizontal = 12.dp, vertical = 8.dp),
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
                        .background(LiveLine),
                )

                LazyColumn(
                    modifier = Modifier
                        .weight(0.66f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(start = 8.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val channels = currentGroup?.channels.orEmpty()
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
    }
}

@Composable
private fun CenterHint(text: String) {
    Box(
        Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = LiveMuted, fontSize = 13.sp)
    }
}

@Composable
private fun LiveControlBar(
    channel: LiveChannel,
    program: EpgProgram?,
    favorite: Boolean,
    onToggleFavorite: () -> Unit,
    onFullscreen: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(LivePanel)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = channel.name,
                color = LiveText,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = program?.let { "${formatClock(it.startMs)}  ${it.title}" } ?: channel.group,
                color = LiveMuted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = if (favorite) "★" else "☆",
            color = if (favorite) Color(0xFFFFC857) else LiveMuted,
            fontSize = 20.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onToggleFavorite)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        Icon(
            imageVector = Icons.Rounded.Fullscreen,
            contentDescription = "全屏播放",
            tint = LiveText,
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onFullscreen)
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
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) LiveSelected else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(
            text = name,
            color = if (selected) accent.primary else LiveText.copy(alpha = 0.82f),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "$count 个频道",
            color = if (selected) accent.primary.copy(alpha = 0.75f) else LiveMuted,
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
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) LiveSelected else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = number.toString(),
            color = if (selected) accent.primary else LiveMuted,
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
                color = if (selected) accent.primary else LiveText,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = program?.let { "${formatClock(it.startMs)}  ${it.title}" } ?: channel.group,
                color = LiveMuted,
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
    modifier: Modifier = Modifier,
) {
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
                channels = listOf(channel),
                initialIndex = 0,
                onBack = {},
                modifier = Modifier.fillMaxSize(),
                embedded = true,
            )
        } else {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                        this.player = player
                    }
                },
                update = { it.player = player },
                modifier = Modifier.fillMaxSize(),
            )
        }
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

internal fun LiveChannel.isWebViewLive(): Boolean =
    url.trim().startsWith("webview://", ignoreCase = true) ||
        urls.any { it.trim().startsWith("webview://", ignoreCase = true) }
