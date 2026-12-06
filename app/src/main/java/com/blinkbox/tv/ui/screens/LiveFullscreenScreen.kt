package com.blinkbox.tv.ui.screens

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.blinkbox.tv.model.LiveChannel
import com.blinkbox.tv.ui.theme.LocalAccent
import kotlinx.coroutines.delay

/**
 * 直播专用全屏播放页，和点播的 PlayerScreen 完全分离。
 *
 * 只接受非网页直播频道；网页直播走 WebViewLiveScreen。
 * 遥控：OK/MENU 频道列表，CH+/− 或左右换台，返回退出。
 */
@Composable
fun LiveFullscreenScreen(
    channels: List<LiveChannel>,
    initialIndex: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (channels.isEmpty()) {
        Box(
            modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            Text("没有可播放的直播频道", color = Color.White, fontSize = 15.sp)
        }
        return
    }

    LockLandscape()

    val context = LocalContext.current
    val accent = LocalAccent.current
    val focusRequester = remember { FocusRequester() }
    var index by remember { mutableStateOf(initialIndex.coerceIn(0, channels.lastIndex)) }
    var listVisible by remember { mutableStateOf(false) }
    var listSelection by remember { mutableStateOf(index) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var buffering by remember { mutableStateOf(true) }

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

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
            }

            override fun onPlayerError(error: PlaybackException) {
                buffering = false
                errorText = error.errorCodeName
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(index) {
        val channel = channels.getOrNull(index) ?: return@LaunchedEffect
        errorText = null
        buffering = true
        val url = com.github.catvod.Proxy.normalize(channel.url)
        if (url.isBlank()) {
            errorText = "频道地址为空"
            buffering = false
            return@LaunchedEffect
        }
        runCatching {
            player.setMediaItem(MediaItem.fromUri(url))
            player.prepare()
            player.playWhenReady = true
        }.onFailure {
            errorText = it.message ?: "播放失败"
            buffering = false
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> player.pause()
                Lifecycle.Event.ON_RESUME -> player.play()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun switchTo(target: Int) {
        if (channels.isEmpty()) return
        index = target.coerceIn(0, channels.lastIndex)
        listSelection = index
        listVisible = false
    }

    fun switchRelative(delta: Int) {
        if (listVisible) {
            listSelection = (listSelection + delta).coerceIn(0, channels.lastIndex)
        } else {
            switchTo(index + delta)
        }
    }

    fun retry() {
        val channel = channels.getOrNull(index) ?: return
        errorText = null
        buffering = true
        val url = com.github.catvod.Proxy.normalize(channel.url)
        runCatching {
            player.setMediaItem(MediaItem.fromUri(url))
            player.prepare()
            player.playWhenReady = true
        }.onFailure {
            errorText = it.message ?: "播放失败"
            buffering = false
        }
    }

    LaunchedEffect(Unit) {
        delay(100)
        runCatching { focusRequester.requestFocus() }
    }

    BackHandler {
        if (listVisible) listVisible = false else onBack()
    }

    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = event.nativeKeyEvent.keyCode
                val repeat = event.nativeKeyEvent.repeatCount > 0
                if (errorText != null) {
                    if (code == KeyEvent.KEYCODE_DPAD_CENTER ||
                        code == KeyEvent.KEYCODE_ENTER ||
                        code == KeyEvent.KEYCODE_NUMPAD_ENTER
                    ) {
                        if (!repeat) retry()
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }
                when (code) {
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER,
                    KeyEvent.KEYCODE_NUMPAD_ENTER,
                    KeyEvent.KEYCODE_MENU,
                    -> {
                        if (!repeat) {
                            if (listVisible) switchTo(listSelection) else {
                                listSelection = index
                                listVisible = true
                            }
                        }
                        true
                    }

                    KeyEvent.KEYCODE_CHANNEL_UP,
                    KeyEvent.KEYCODE_DPAD_UP,
                    -> {
                        if (!repeat) switchRelative(-1)
                        true
                    }

                    KeyEvent.KEYCODE_CHANNEL_DOWN,
                    KeyEvent.KEYCODE_DPAD_DOWN,
                    -> {
                        if (!repeat) switchRelative(1)
                        true
                    }

                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!repeat) switchTo(index - 1)
                        true
                    }

                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!repeat) switchTo(index + 1)
                        true
                    }

                    else -> false
                }
            },
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    keepScreenOn = true
                    this.player = player
                }
            },
            update = { it.player = player },
        )

        Row(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent),
                    ),
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = channels[index].name,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "电视直播 · ${index + 1}/${channels.size}",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 11.sp,
                )
            }
            Text(
                text = "频道",
                color = Color.White,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        listSelection = index
                        listVisible = true
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
            Text(
                text = "返回",
                color = Color.White,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onBack)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }

        if (buffering && errorText == null) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    color = accent.primary,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(38.dp),
                )
            }
        }

        errorText?.let { message ->
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.82f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("直播播放失败", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = message,
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 13.sp,
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "重试",
                            color = Color.White,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent.primary)
                                .clickable { retry() }
                                .padding(horizontal = 22.dp, vertical = 10.dp),
                        )
                        Text(
                            text = "返回",
                            color = Color.White,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable(onClick = onBack)
                                .padding(horizontal = 22.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }

        if (listVisible) {
            Row(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))) {
                Spacer(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { listVisible = false },
                )
                Column(
                    Modifier
                        .width(320.dp)
                        .fillMaxHeight()
                        .background(Color(0xEE0B0B0B))
                        .padding(16.dp),
                ) {
                    Text(
                        text = "频道列表",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        itemsIndexed(channels) { itemIndex, channel ->
                            val selected = itemIndex == listSelection
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (selected) accent.primary.copy(alpha = 0.22f)
                                        else Color.Transparent,
                                    )
                                    .clickable { switchTo(itemIndex) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${itemIndex + 1}",
                                    color = if (selected) accent.primary else Color.White.copy(alpha = 0.45f),
                                    fontSize = 12.sp,
                                    modifier = Modifier.width(28.dp),
                                )
                                Text(
                                    text = channel.name,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.82f),
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "OK 频道列表 · CH+/− 换台 · 返回退出",
            color = Color.White.copy(alpha = 0.5f),
            fontSize = 11.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp),
        )
    }
}
