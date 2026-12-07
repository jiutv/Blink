package com.blinkbox.tv.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.annotation.Keep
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import com.blinkbox.tv.model.LiveChannel
import com.blinkbox.tv.ui.theme.LocalAccent
import kotlinx.coroutines.delay
import org.json.JSONObject

/**
 * 网页直播播放页。
 *
 * 直播源里写 `webview://https://...`，解析器保留协议，点击时进入本页。
 * 视频由 WebView 内的官方网页播放，注入 js/ysp_live.js 负责铺满、换台和 ready 上报。
 * 本页只负责直播，不接触点播链路和 ExoPlayer。
 */
@Composable
fun WebViewLiveScreen(
    channels: List<LiveChannel>,
    initialIndex: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    embedded: Boolean = false,
    videoScale: String = "contain",
    playbackSpeed: Float = 1f,
    playbackPaused: Boolean = false,
    reloadSignal: Int = 0,
) {
    if (channels.isEmpty()) {
        Box(
            modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            Text("没有可播放的网页频道", color = Color.White, fontSize = 15.sp)
        }
        return
    }

    if (!embedded) {
        LockLandscape()
    }

    val context = LocalContext.current
    val controller = remember(channels) {
        WebViewLiveController(context, channels, initialIndex)
    }
    val accent = LocalAccent.current
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(controller, initialIndex) {
        if (initialIndex != controller.currentIndex) {
            controller.selectIndex(initialIndex)
        }
    }

    LaunchedEffect(controller, videoScale, playbackSpeed) {
        controller.setVideoScale(videoScale)
        controller.setPlaybackSpeed(playbackSpeed)
    }

    LaunchedEffect(controller, playbackPaused) {
        controller.setPlaybackPaused(playbackPaused)
    }

    var lastHandledReload by remember(controller) { mutableStateOf(reloadSignal) }

    LaunchedEffect(controller, reloadSignal) {
        if (reloadSignal != lastHandledReload) {
            lastHandledReload = reloadSignal
            controller.retry()
        }
    }

    LaunchedEffect(Unit) {
        if (embedded) return@LaunchedEffect
        delay(120)
        runCatching { focusRequester.requestFocus() }
    }

    DisposableEffect(controller) {
        onDispose { controller.destroy() }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> controller.pause()
                Lifecycle.Event.ON_RESUME -> controller.resume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = !embedded && controller.listVisible) {
        controller.toggleList()
    }

    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable(enabled = !embedded)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = event.nativeKeyEvent.keyCode
                val repeat = event.nativeKeyEvent.repeatCount > 0
                if (controller.errorText != null) {
                    if (code == KeyEvent.KEYCODE_DPAD_CENTER ||
                        code == KeyEvent.KEYCODE_ENTER ||
                        code == KeyEvent.KEYCODE_NUMPAD_ENTER
                    ) {
                        if (!repeat) controller.retry()
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }
                when (code) {
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER,
                    KeyEvent.KEYCODE_NUMPAD_ENTER,
                    -> {
                        if (!repeat) controller.confirmSelection()
                        true
                    }

                    KeyEvent.KEYCODE_DPAD_UP -> {
                        if (controller.listVisible) controller.moveSelection(-1)
                        else controller.toggleList()
                        true
                    }

                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (controller.listVisible) controller.moveSelection(1)
                        else controller.toggleList()
                        true
                    }

                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!repeat) controller.switchRelative(-1)
                        true
                    }

                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!repeat) controller.switchRelative(1)
                        true
                    }

                    KeyEvent.KEYCODE_CHANNEL_UP -> {
                        if (!repeat) controller.switchRelative(-1)
                        true
                    }

                    KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                        if (!repeat) controller.switchRelative(1)
                        true
                    }

                    KeyEvent.KEYCODE_MENU -> {
                        if (!repeat) controller.toggleList()
                        true
                    }

                    else -> false
                }
            },
    ) {
        key(controller) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx -> controller.createWebView(ctx) },
                update = { view ->
                    view.isFocusable = false
                    view.isFocusableInTouchMode = false
                },
            )
        }

        if (!embedded) {
            Row(
            Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = controller.currentName,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "网页直播 · ${controller.currentIndex + 1}/${channels.size}",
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
                    .clickable { controller.toggleList() }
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
        }

        if (controller.showCover) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        color = accent.primary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(38.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = controller.statusText,
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 14.sp,
                    )
                }
            }
        }

        controller.errorText?.let { message ->
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.84f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "播放失败",
                        color = Color.White,
                        fontSize = if (embedded) 15.sp else 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = message,
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = if (embedded) 12.sp else 13.sp,
                    )
                    Spacer(Modifier.height(if (embedded) 10.dp else 18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "重试",
                            color = Color.White,
                            fontSize = if (embedded) 12.sp else 14.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent.primary)
                                .clickable { controller.retry() }
                                .padding(
                                    horizontal = if (embedded) 14.dp else 22.dp,
                                    vertical = if (embedded) 7.dp else 10.dp,
                                ),
                        )
                        if (!embedded) {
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
        }

        if (!embedded && controller.listVisible) {
            Row(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))) {
                Spacer(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { controller.toggleList() },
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
                        itemsIndexed(channels) { index, channel ->
                            val selected = index == controller.listSelection
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (selected) accent.primary.copy(alpha = 0.22f)
                                        else Color.Transparent,
                                    )
                                    .clickable { controller.select(index) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${index + 1}",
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

        if (!embedded) {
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
}

/**
 * 网页直播状态机：
 *
 * 页内换台（默认） -> 3 秒未被页面接受 -> 整页 loadUrl
 * 页内已接受 -> 10 秒没画面 -> 整页 loadUrl
 * 整页加载 -> 20 秒没画面 / 主框架错误 -> reload 一次
 * 重试 -> 12 秒没画面 -> 错误面板
 *
 * JS 侧会在 changeTV 成功时回 onSwitchAccepted，找不到频道时回 onSwitchFailed，
 * 视频真正出画面时回 onReady(token)。所有回调都带 token，旧回调直接丢弃。
 */
@SuppressLint("SetJavaScriptEnabled")
private class WebViewLiveController(
    private val context: Context,
    val channels: List<LiveChannel>,
    initialIndex: Int,
) {
    private enum class Mode {
        IDLE,
        IN_PAGE_WAIT_ACCEPT,
        IN_PAGE_WAIT_READY,
        FULL_LOAD,
        RETRY,
        ERROR,
    }

    private val main = Handler(Looper.getMainLooper())
    private val scripts = mutableMapOf<String, String>()

    private var webView: WebView? = null
    private var seq = 0
    private var mode = Mode.IDLE
    private var timeout: Runnable? = null
    private var retried = false
    private var pageReady = false
    private var appPaused = false
    private var lastStallReload = 0L
    private var videoScale = "contain"
    private var playbackSpeed = 1f
    private var playbackPaused = false

    private var pendingIndex: Int? = null
    private var pendingUrl: String? = null
    private var pendingName: String? = null

    var currentIndex by mutableStateOf(
        initialIndex.coerceIn(0, channels.lastIndex.coerceAtLeast(0)),
    )
        private set
    var listSelection by mutableStateOf(currentIndex)
        private set
    var listVisible by mutableStateOf(false)
        private set
    var showCover by mutableStateOf(true)
        private set
    var statusText by mutableStateOf("正在打开网页…")
        private set
    var errorText by mutableStateOf<String?>(null)
        private set

    val currentName: String
        get() = channels.getOrNull(currentIndex)?.name ?: "网页直播"

    @SuppressLint("SetJavaScriptEnabled")
    fun createWebView(ctx: Context): WebView {
        val view = WebView(ctx)
        webView = view
        view.setBackgroundColor(AndroidColor.BLACK)
        view.isFocusable = false
        view.isFocusableInTouchMode = false

        with(view.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            loadsImagesAutomatically = true
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = WebSettings.LOAD_DEFAULT
            allowFileAccess = false
            allowContentAccess = false
            setGeolocationEnabled(false)
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            setSaveFormData(false)
            userAgentString = desktopUserAgent(ctx)
        }

        CookieManager.getInstance().setAcceptThirdPartyCookies(view, true)
        view.addJavascriptInterface(Bridge(), "TvboxWebLive")
        view.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                pageReady = false
                if (mode == Mode.FULL_LOAD || mode == Mode.RETRY) showCover = true
            }

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                injectScripts()
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (view == null) return
                injectScripts()
                pageReady = true
                if (mode != Mode.FULL_LOAD && mode != Mode.RETRY) return

                val token = seq
                view.evaluateJavascript(
                    "window.__bbNativePaused=${if (appPaused) 1 else 0};" +
                        "window.__bbSeq=$token;",
                    null,
                )

                if (pendingUrl == null) return
                view.postDelayed({
                    if (token != seq) return@postDelayed
                    // 整页加载完成后，URL 里已经带正确的 pid，直接等视频出画。
                    // 页内换台只在已经播放、且同页时才尝试，失败会回退到这里。
                    view.evaluateJavascript(
                        "window.__tvboxBoot && window.__tvboxBoot(" +
                            "$token, ${quote(pendingName ?: channels.getOrNull(currentIndex)?.name.orEmpty())})",
                        null,
                    )
                }, 350)
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                errorResponse: WebResourceError?,
            ) {
                if (request?.isForMainFrame != true) return
                handleLoadError(errorResponse?.description?.toString().orEmpty())
            }

            override fun onReceivedHttpError(
                view: WebView?,
                request: WebResourceRequest?,
                errorResponse: WebResourceResponse?,
            ) {
                if (request?.isForMainFrame != true) return
                if ((errorResponse?.statusCode ?: 0) >= 400) {
                    handleLoadError("HTTP ${errorResponse?.statusCode}")
                }
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?,
            ): Boolean {
                val uri = request?.url ?: return true
                return !isNavigable(uri)
            }

            @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return true
                return !isNavigable(uri)
            }
        }
        view.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (newProgress >= 15) injectScripts()
            }
        }

        startInitial()
        return view
    }

    fun switchTo(index: Int) {
        if (channels.isEmpty()) return
        val targetIndex = index.coerceIn(0, channels.lastIndex)
        if (targetIndex == currentIndex && mode == Mode.IDLE) {
            listVisible = false
            return
        }

        val target = channels[targetIndex]
        val targetUrl = webUrl(target.url)
        val token = ++seq

        pendingIndex = targetIndex
        pendingName = target.name
        pendingUrl = targetUrl
        cancelTimeout()
        errorText = null
        showCover = true
        statusText = "正在切换到 ${target.name}…"
        listVisible = false
        pauseOldVideo()

        if (mode == Mode.IDLE && pageReady && canInPage(targetUrl)) {
            mode = Mode.IN_PAGE_WAIT_ACCEPT
            injectScripts()
            webView?.evaluateJavascript("window.__bbSeq=$token;", null)
            webView?.evaluateJavascript(
                "window.__tvboxInPageGo && window.__tvboxInPageGo(" +
                    "${quote(targetUrl)}, ${quote(target.name)}, $token)",
                null,
            )
            schedule(IN_PAGE_ACCEPT_MS, token) {
                if (token == seq && mode == Mode.IN_PAGE_WAIT_ACCEPT) {
                    loadFull(targetUrl, token, "in-page not accepted")
                }
            }
        } else {
            loadFull(targetUrl, token, "not same page")
        }
    }

    fun switchRelative(delta: Int) {
        if (channels.isEmpty()) return
        if (listVisible) {
            moveSelection(delta)
            return
        }
        switchTo((currentIndex + delta).coerceIn(0, channels.lastIndex))
    }

    fun toggleList() {
        if (channels.isEmpty()) return
        listVisible = !listVisible
        if (listVisible) listSelection = currentIndex
    }

    fun moveSelection(delta: Int) {
        if (!listVisible || channels.isEmpty()) return
        listSelection = (listSelection + delta).coerceIn(0, channels.lastIndex)
    }

    fun confirmSelection() {
        if (!listVisible) {
            toggleList()
            return
        }
        switchTo(listSelection)
    }

    fun select(index: Int) {
        if (channels.isEmpty()) return
        listSelection = index.coerceIn(0, channels.lastIndex)
        switchTo(listSelection)
    }

    fun selectIndex(index: Int) {
        if (channels.isEmpty()) return
        val target = index.coerceIn(0, channels.lastIndex)
        if (target == currentIndex) return
        switchTo(target)
    }

    fun retry() {
        if (channels.isEmpty()) return
        val index = pendingIndex ?: currentIndex
        val url = pendingUrl ?: webUrl(channels[index].url)
        val token = ++seq
        pendingIndex = index
        pendingUrl = url
        pendingName = pendingName ?: channels[index].name
        errorText = null
        loadFull(url, token, "manual retry")
    }

    fun pause() {
        appPaused = true
        webView?.onPause()
        webView?.evaluateJavascript(
            "window.__bbNativePaused=1; window.__tvboxPause && window.__tvboxPause()",
            null,
        )
    }

    fun resume() {
        appPaused = false
        webView?.onResume()
        if (playbackPaused) {
            setPlaybackPaused(true)
            return
        }
        webView?.evaluateJavascript(
            "window.__bbNativePaused=0; window.__bbMediaPaused=0; " +
                "window.__tvboxPlay && window.__tvboxPlay()",
            null,
        )
    }

    fun destroy() {
        cancelTimeout()
        webView?.let {
            it.removeJavascriptInterface("TvboxWebLive")
            it.stopLoading()
            it.loadUrl("about:blank")
            it.destroy()
        }
        webView = null
    }

    private fun startInitial() {
        if (channels.isEmpty()) return
        val index = currentIndex.coerceIn(0, channels.lastIndex)
        currentIndex = index
        listSelection = index
        pendingIndex = index
        pendingName = channels[index].name
        pendingUrl = webUrl(channels[index].url)
        seq += 1
        loadFull(pendingUrl!!, seq, "initial")
    }

    private fun loadFull(url: String, token: Int, reason: String) {
        if (token != seq) return
        mode = Mode.FULL_LOAD
        retried = false
        pageReady = false
        cancelTimeout()
        errorText = null
        showCover = true
        statusText = if (reason == "initial") {
            "正在打开网页…"
        } else {
            "正在打开 ${pendingName ?: "网页直播"}…"
        }
        webView?.stopLoading()
        webView?.loadUrl(url)
        schedule(FULL_LOAD_MS, token) {
            if (token == seq && mode == Mode.FULL_LOAD) retryOnce(token)
        }
    }

    private fun retryOnce(token: Int) {
        if (token != seq || mode != Mode.FULL_LOAD) return
        if (retried) {
            fail(token)
            return
        }
        retried = true
        mode = Mode.RETRY
        showCover = true
        statusText = "正在重试…"

        val url = pendingUrl ?: webUrl(channels[currentIndex].url)
        webView?.stopLoading()
        webView?.loadUrl(url)
        schedule(RETRY_MS, token) {
            if (token == seq && mode == Mode.RETRY) fail(token)
        }
    }

    private fun handleLoadError(message: String) {
        when (mode) {
            Mode.FULL_LOAD -> retryOnce(seq)
            Mode.RETRY -> fail(seq)
            Mode.IN_PAGE_WAIT_ACCEPT, Mode.IN_PAGE_WAIT_READY -> {
                val token = seq
                loadFull(pendingUrl ?: webUrl(channels[currentIndex].url), token, message)
            }
            else -> Unit
        }
    }

    private fun handleReady(token: Int) {
        if (token != seq) return
        if ((mode == Mode.FULL_LOAD || mode == Mode.RETRY) && !pageReady) return
        cancelTimeout()
        mode = Mode.IDLE
        pageReady = true
        showCover = false
        errorText = null
        statusText = ""
        currentIndex = pendingIndex ?: currentIndex
        listSelection = currentIndex
    }

    private fun handleAccepted(token: Int) {
        if (token != seq || mode != Mode.IN_PAGE_WAIT_ACCEPT) return
        mode = Mode.IN_PAGE_WAIT_READY
        schedule(IN_PAGE_READY_MS, token) {
            if (token == seq && mode == Mode.IN_PAGE_WAIT_READY) {
                loadFull(
                    pendingUrl ?: webUrl(channels[currentIndex].url),
                    token,
                    "in-page accepted but not ready",
                )
            }
        }
    }

    private fun handleFailed(token: Int) {
        if (token != seq) return
        if (mode != Mode.IN_PAGE_WAIT_ACCEPT && mode != Mode.IN_PAGE_WAIT_READY) return
        loadFull(
            pendingUrl ?: webUrl(channels[currentIndex].url),
            token,
            "in-page failed",
        )
    }

    private fun handleStall() {
        if (mode != Mode.IDLE) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastStallReload < STALL_COOLDOWN_MS) return
        lastStallReload = now

        val index = currentIndex
        val url = webUrl(channels[index].url)
        val token = ++seq
        pendingIndex = index
        pendingName = channels[index].name
        pendingUrl = url
        loadFull(url, token, "stall")
    }

    private fun fail(token: Int) {
        if (token != seq) return
        cancelTimeout()
        mode = Mode.ERROR
        pageReady = false
        showCover = false
        errorText = "网页加载失败，请检查网络或换台"
    }

    private fun schedule(delayMs: Long, token: Int, action: () -> Unit) {
        cancelTimeout()
        timeout = Runnable {
            if (token == seq) action()
        }.also { main.postDelayed(it, delayMs) }
    }

    private fun cancelTimeout() {
        timeout?.let { main.removeCallbacks(it) }
        timeout = null
    }

    private fun injectScripts() {
        val url = webView?.url ?: pendingUrl ?: channels.getOrNull(currentIndex)?.url
        val script = scriptFor(url)
        if (script.isBlank()) return
        webView?.evaluateJavascript(script, null)
        webView?.evaluateJavascript(
            "window.__tvboxSetScale && window.__tvboxSetScale('$videoScale')",
            null,
        )
        webView?.evaluateJavascript(
            "window.__tvboxSetSpeed && window.__tvboxSetSpeed($playbackSpeed)",
            null,
        )
        if (playbackPaused) {
            webView?.evaluateJavascript(
                "window.__tvboxPause && window.__tvboxPause()",
                null,
            )
        }
    }

    private fun scriptFor(url: String?): String {
        val pageUrl = webView?.url ?: pendingUrl ?: url
            ?: channels.getOrNull(currentIndex)?.url
        val host = pageUrl?.let {
            runCatching { Uri.parse(webUrl(it)).host }.getOrNull()
        }
        val asset = when {
            isYangshipinHost(host) -> "js/ysp_live.js"
            isJstvHost(host) -> "js/jstv_live.js"
            isMgtvHost(host) -> "js/mgtv_live.js"
            isHbtvHost(host) -> "js/hbtv_live.js"
            else -> "js/web_live.js"
        }
        return scripts.getOrPut(asset) {
            runCatching {
                context.assets.open(asset).bufferedReader().use { it.readText() }
            }.getOrDefault("")
        }
    }

    fun setVideoScale(scale: String) {
        videoScale = scale
        webView?.evaluateJavascript(
            "window.__tvboxSetScale && window.__tvboxSetScale('$scale')",
            null,
        )
    }

    fun setPlaybackSpeed(speed: Float) {
        playbackSpeed = speed
        webView?.evaluateJavascript(
            "window.__tvboxSetSpeed && window.__tvboxSetSpeed($speed)",
            null,
        )
    }

    fun setPlaybackPaused(paused: Boolean) {
        playbackPaused = paused
        if (paused) {
            webView?.evaluateJavascript(
                "window.__tvboxPause && window.__tvboxPause()",
                null,
            )
        } else {
            webView?.evaluateJavascript(
                "window.__tvboxPlay && window.__tvboxPlay()",
                null,
            )
        }
    }

    private fun pauseOldVideo() {
        webView?.evaluateJavascript("window.__tvboxPause && window.__tvboxPause()", null)
    }

    private fun canInPage(targetUrl: String): Boolean {
        val current = webView?.url ?: return false
        val currentUri = runCatching { Uri.parse(current) }.getOrNull() ?: return false
        val targetUri = runCatching { Uri.parse(targetUrl) }.getOrNull() ?: return false
        if (isHbtvHost(currentUri.host)) return false
        if (!isAllowedHost(currentUri.host) || !isAllowedHost(targetUri.host)) return false
        return sameSiteHost(currentUri.host) == sameSiteHost(targetUri.host) &&
            currentUri.path == targetUri.path
    }

    private fun isNavigable(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "http" && scheme != "https") return false
        return isAllowedHost(uri.host)
    }

    private fun isAllowedHost(host: String?): Boolean {
        val h = host?.lowercase() ?: return false
        return h == "yangshipin.cn" || h.endsWith(".yangshipin.cn") ||
            h == "cctv.com" || h.endsWith(".cctv.com") ||
            h == "cctv.cn" || h.endsWith(".cctv.cn") ||
            h == "mgtv.com" || h.endsWith(".mgtv.com") ||
            h == "hitv.com" || h.endsWith(".hitv.com") ||
            h == "nmtv.cn" || h.endsWith(".nmtv.cn") ||
            h == "ngcz.tv" || h.endsWith(".ngcz.tv") ||
            h == "hebtv.com" || h.endsWith(".hebtv.com") ||
            h == "jstv.com" || h.endsWith(".jstv.com")
    }

    private fun isJstvHost(host: String?): Boolean {
        val h = host?.lowercase() ?: return false
        return h == "jstv.com" || h.endsWith(".jstv.com")
    }

    private fun isMgtvHost(host: String?): Boolean {
        val h = host?.lowercase() ?: return false
        return h == "mgtv.com" || h.endsWith(".mgtv.com") ||
            h == "hitv.com" || h.endsWith(".hitv.com")
    }

    private fun isHbtvHost(host: String?): Boolean {
        val h = host?.lowercase() ?: return false
        return h == "hebtv.com" || h.endsWith(".hebtv.com")
    }

    private fun isYangshipinHost(host: String?): Boolean {
        val h = host?.lowercase() ?: return false
        return h == "yangshipin.cn" || h.endsWith(".yangshipin.cn")
    }

    private fun sameSiteHost(host: String?): String =
        host?.lowercase()?.removePrefix("www.")?.removePrefix("m.") ?: ""

    private fun webUrl(raw: String): String {
        val text = raw.trim()
        return when {
            text.startsWith("webview://", ignoreCase = true) -> text.substring(10).trim()
            text.startsWith("video://", ignoreCase = true) -> text.substring(8).trim()
            else -> text
        }
    }

    private fun desktopUserAgent(ctx: Context): String {
        val raw = runCatching { WebSettings.getDefaultUserAgent(ctx) }.getOrDefault("")
        val version = Regex("Chrome/(\\d+)").find(raw)?.groupValues?.getOrNull(1) ?: "120"
        return "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/$version.0.0.0 Safari/537.36"
    }

    private fun quote(value: String): String = JSONObject.quote(value)

    @Keep
    private inner class Bridge {
        @JavascriptInterface
        fun onReady(token: Int) {
            main.post { handleReady(token) }
        }

        @JavascriptInterface
        fun onSwitchAccepted(token: Int) {
            main.post { handleAccepted(token) }
        }

        @JavascriptInterface
        fun onSwitchFailed(token: Int) {
            main.post { handleFailed(token) }
        }

        @JavascriptInterface
        fun onStall() {
            main.post { handleStall() }
        }
    }

    private companion object {
        const val IN_PAGE_ACCEPT_MS = 3_000L
        const val IN_PAGE_READY_MS = 10_000L
        const val FULL_LOAD_MS = 20_000L
        const val RETRY_MS = 12_000L
        const val STALL_COOLDOWN_MS = 30_000L
    }
}
