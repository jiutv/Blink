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

/** 播放页两套主题：云金浅色 / 云金深色，自动跟随系统。 */
private enum class PlayerThemeMode { AUTO, LIGHT, DARK }

private data class PlayerSkin(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val line: Color,
    val overlaySurface: Color,
)

private val LightPlayerSkin = PlayerSkin(
    dark = false,
    bg = Color(0xFFF7EEE5),
    surface = Color(0xFFFFF9F3),
    surfaceAlt = Color(0xFFEFE0D2),
    text = Color(0xFF3B2C24),
    muted = Color(0xFF8B7465),
    accent = Color(0xFF8A5A3B),
    onAccent = Color(0xFFFFF8F0),
    line = Color(0x1F3B2C24),
    overlaySurface = Color(0xFAFFF9F3),
)

private val DarkPlayerSkin = PlayerSkin(
    dark = true,
    bg = Color(0xFF17110C),
    surface = Color(0xFF221A14),
    surfaceAlt = Color(0xFF2C221A),
    text = Color(0xFFF7F1E8),
    muted = Color(0xFFA3968A),
    accent = Color(0xFFD9A66C),
    onAccent = Color(0xFF2A1B0F),
    line = Color(0x1FF7F1E8),
    overlaySurface = Color(0xFA221A14),
)

private val LocalPlayerSkin = staticCompositionLocalOf { LightPlayerSkin }

@Composable
fun PlayerScreen(
    item: MediaItem,
    detail: MediaDetail?,
    detailError: String? = null,
    /** 站点接口地址，用来把相对播放地址补全成可在浏览器打开的完整链接 */
    siteBaseUrl: String? = null,
    isFavorite: Boolean,
    sourceCandidates: List<MediaItem>,
    sourceSearching: Boolean,
    initialIndex: Int,
    startPositionMs: Long,
    /** 直播等没有详情页的播放源，直接使用导航传入的集列表。 */
    fallbackEpisodes: List<Episode> = emptyList(),
    /** 换源后在新源里按集名定位到同一集；为 null 时按 [initialIndex] 定位。 */
    preferredEpisodeName: String? = null,
    /** 当前影片的历史记录，用于竖屏“继续观看”和剧集进度线。 */
    resumeEntry: HistoryEntry? = null,
    playerKernel: String = "EXO_FFMPEG",
    /** 解码策略：AUTO / HARDWARE / SOFTWARE（系统 MediaPlayer 内核忽略） */
    decodeStrategy: String = "AUTO",
    /** 播放页主题：AUTO / LIGHT / DARK（来自全局设置） */
    themeMode: String = "LIGHT",
    /** 配置根级的弹幕地址模板，JAR 未返回 danmaku 时使用 */
    danmakuTemplate: String? = null,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onFindSources: () -> Unit,
    onRetryDetail: () -> Unit,
    onSwitchSource: (MediaItem, String?, Int, Long) -> Unit,
    onError: () -> Unit,
    onResolve: suspend (Episode) -> Result<PlaybackSource>,
    onProgress: (Episode, Long, Long) -> Unit,
    /** 线路全部失败时请求跨站换源：集名、组内序号、播放进度。 */
    onAutoSwitchSource: (String?, Int, Long) -> Unit = { _, _, _ -> },
    /** 已尝试全部线路和片源，由 ViewModel 回传。 */
    autoSourceExhausted: Boolean = false,
    /** 设置里的「自动换源」开关：关闭后失败只提示重试。 */
    autoSwitchEnabled: Boolean = true,
    /** 手动重试/换源时清空自动换源记录。 */
    onResetAutoFailover: () -> Unit = {},
) {
    // 直播没有详情页，用导航传入的集列表兜底，避免起播时无集可播
    val episodes = detail?.episodes?.takeIf { it.isNotEmpty() } ?: fallbackEpisodes
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isLive = item.siteKey == "live"
    // 历史记录在播放过程中会持续更新，这里按影片快照一次，避免播放中反复弹出续播提示
    val resumeSnapshot = remember(item.siteKey, item.id) { resumeEntry }
    // 本次播放会话里每集的最新进度（集名 -> 位置/时长），切集回看时优先使用
    val sessionPositions = remember(item.siteKey, item.id) { mutableStateMapOf<String, Pair<Long, Long>>() }
    var lastPlayedEpisode by remember(item.siteKey, item.id) { mutableStateOf<Episode?>(null) }
    var playbackStarted by remember(item.siteKey, item.id) { mutableStateOf(false) }
    // 直播没有详情页，不能沿用上一个影片留下的错误状态
    val pageError = if (isLive) null else detailError
    val resolvedStartIndex = remember(episodes) {
        findEpisodeIndex(episodes, preferredEpisodeName, initialIndex)
    }
    var index by remember(episodes) { mutableIntStateOf(resolvedStartIndex) }
    var error by remember { mutableStateOf<String?>(null) }
    var resolving by remember { mutableStateOf(false) }
    var retryCount by remember { mutableIntStateOf(0) }
    var errorReported by remember { mutableStateOf(false) }
    var pendingStartMs by remember { mutableStateOf(startPositionMs) }
    // 自动换线/换源：已试线路、顶部轻提示、是否已请求跨站换源
    val triedGroups = remember(item.siteKey, item.id, episodes) { mutableSetOf<String>() }
    var failoverHint by remember { mutableStateOf<String?>(null) }
    var autoSourceRequested by remember { mutableStateOf(false) }
    // 由「自动换线」触发的 index 变化：需要保留已试线路与进度
    var lineSwitchInProgress by remember { mutableStateOf(false) }
    var lineSwitchPosition by remember { mutableStateOf<Long?>(null) }
    /** 本次播放已经自动尝试过的解码方式，避免硬解/软解之间来回死循环。 */
    val decodeAttempts = remember(item.siteKey, item.id) { mutableSetOf<String>() }
    // 最终错误层允许用户关闭，避免每次失败都被弹窗挡住
    var dismissedPageError by remember(pageError) { mutableStateOf(false) }
    var dismissedEmptySource by remember(detail?.item?.siteKey, detail?.item?.id, episodes.size) {
        mutableStateOf(false)
    }
    // 切换解码方式前的播放进度，播放器重建后从这里接着播
    var pendingDecoderResumeMs by remember { mutableLongStateOf(0L) }
    var speed by remember { mutableFloatStateOf(1f) }
    var tempSpeedActive by remember { mutableStateOf(false) }
    var subtitles by remember { mutableStateOf(true) }
    var autoNext by remember { mutableStateOf(true) }
    var autoPreload by remember { mutableStateOf(true) }
    var audioIndex by remember { mutableIntStateOf(0) }
    var currentTracks by remember { mutableStateOf<Tracks?>(null) }
    var preloaded by remember { mutableStateOf<Pair<String, PlaybackSource>?>(null) }
    // 时移回看：timeshift 模板 + 原始播放源 + 回看锚点（0 表示停在直播边缘）
    var timeshiftConfig by remember { mutableStateOf<PlaybackTimeshift?>(null) }
    var timeshiftOrigin by remember { mutableStateOf<PlaybackSource?>(null) }
    var timeshiftAnchorMs by remember { mutableLongStateOf(0L) }
    var timeshiftNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var timeshiftSeeking by remember { mutableStateOf(false) }
    var timeshiftToken by remember { mutableIntStateOf(0) }
    var resizeMode by remember { mutableIntStateOf(RESIZE_MODE_FIT) }
    // 播放信息 OSD（分辨率/解码/倍速/进度/片源）
    var showOsd by remember { mutableStateOf(false) }
    // 剧集列表正序/倒序展示
    var episodesDescending by remember { mutableStateOf(false) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    var subtitleViewRef by remember { mutableStateOf<androidx.media3.ui.SubtitleView?>(null) }
    // 字幕设置（AVBox 同款：偏移 ±0.5s、字号 ±）
    var subtitleOffsetMs by remember { mutableIntStateOf(0) }
    var subtitleSizeDp by remember { mutableFloatStateOf(22f) }
    // 字幕轨道：0 = 自动，1..n 对应 textGroups[n-1]
    var subtitleIndex by remember { mutableIntStateOf(0) }
    // 外挂字幕（SAF 选择）
    var externalSubtitle by remember { mutableStateOf<Uri?>(null) }
    var externalSubtitleName by remember { mutableStateOf("") }
    var activeSource by remember { mutableStateOf<PlaybackSource?>(null) }
    var castOpen by remember { mutableStateOf(false) }
    var castScanning by remember { mutableStateOf(false) }
    var castDevices by remember { mutableStateOf<List<DlnaDevice>>(emptyList()) }
    // 弹幕：开关与样式轻量持久化；地址优先用 JAR 返回，缺省回落到配置模板
    val danmakuPrefs = remember {
        context.getSharedPreferences("blinkbox_danmaku", Context.MODE_PRIVATE)
    }
    var danmakuEnabled by remember { mutableStateOf(danmakuPrefs.getBoolean("enabled", true)) }
    var danmakuSize by remember { mutableFloatStateOf(danmakuPrefs.getFloat("size", 18f)) }
    var danmakuAlpha by remember { mutableFloatStateOf(danmakuPrefs.getFloat("alpha", 0.95f)) }
    var danmakuSpeed by remember { mutableFloatStateOf(danmakuPrefs.getFloat("speed", 1f)) }
    var danmakuItems by remember { mutableStateOf<List<DanmakuItem>>(emptyList()) }
    LaunchedEffect(castOpen) {
        if (castOpen) {
            castScanning = true
            castDevices = emptyList()
            castDevices = DlnaCast.discover(context)
            castScanning = false
        }
    }
    val danmakuUrl = remember(activeSource?.danmakuUrl, danmakuTemplate, item.name, index, episodes) {
        val raw = activeSource?.danmakuUrl?.takeIf { it.isNotBlank() }
            ?: danmakuTemplate?.takeIf { it.isNotBlank() }
        raw?.let {
            fillDanmakuTemplate(it, item.name, episodes.getOrNull(index)?.name.orEmpty())
        }
    }
    LaunchedEffect(danmakuUrl) {
        // 切集/换源时先清掉上一集的弹幕，避免新数据回来前串台
        danmakuItems = emptyList()
        if (!danmakuUrl.isNullOrBlank()) {
            danmakuItems = DanmakuLoader.load(danmakuUrl).getOrDefault(emptyList())
        }
    }
    // 片头/片尾：移植 FongMi 语义，按剧记忆毫秒值
    // <0 = 自动（跟随片源标记跳过），0 = 不跳过，>0 = 固定毫秒
    val skipPrefs = remember {
        context.getSharedPreferences("blinkbox_player_skip", Context.MODE_PRIVATE)
    }
    val skipKey = "${item.siteKey}:${item.id}"
    var introSkipMs by remember(skipKey) {
        mutableLongStateOf(readSkipMs(skipPrefs, "intro", skipKey))
    }
    var outroSkipMs by remember(skipKey) {
        mutableLongStateOf(readSkipMs(skipPrefs, "outro", skipKey))
    }
    // 数据源下发的 skips（片头 / 中段 / 片尾），由 startSource 填充
    var activeSkips by remember(skipKey) { mutableStateOf(emptyList<PlaybackSkip>()) }
    // 本集是否已经自动跳过片头 / 触发过片尾，避免用户手动拖回后又被拉走
    val episodeSkipKey = "${index}:${episodes.getOrNull(index)?.url.orEmpty()}"
    var introAutoApplied by remember(episodeSkipKey) { mutableStateOf(false) }
    var outroTriggered by remember(episodeSkipKey) { mutableStateOf(false) }
    fun applyIntroSkip(valueMs: Long) {
        introSkipMs = valueMs
        runCatching {
            skipPrefs.edit().putLong("introMs:$skipKey", valueMs).apply()
        }
        introAutoApplied = false
    }
    fun applyOutroSkip(valueMs: Long) {
        outroSkipMs = valueMs
        runCatching {
            skipPrefs.edit().putLong("outroMs:$skipKey", valueMs).apply()
        }
        outroTriggered = false
    }
    // 本集起播位置：用于避免播放器刚 prepare 时 position 还是 0 就误判为“在片头”
    var episodeStartMs by remember(episodeSkipKey) { mutableLongStateOf(0L) }
    // 字幕延迟：内置 SubtitleView 不支持偏移，延迟期间由 Compose 覆盖层在到点后显示
    var delayedCues by remember { mutableStateOf<List<Cue>>(emptyList()) }
    var lastShiftCues by remember { mutableStateOf<List<Cue>>(emptyList()) }
    var lastShiftOffset by remember { mutableIntStateOf(0) }
    var cueShiftToken by remember { mutableIntStateOf(0) }
    // 画面锁定（横屏防误触）
    var screenLocked by remember { mutableStateOf(false) }
    // 控制栏可见性（横屏自动隐藏，竖屏始终显示）
    var controlsVisible by remember { mutableStateOf(true) }
    // 最近一次交互时间：手势/拖动进度条只刷新这个值，不强弹控制栏
    var lastInteractionAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // 任何用户交互都重置计时器
    fun markInteractive() {
        controlsVisible = true
        lastInteractionAt = System.currentTimeMillis()
    }
    fun touchControls() {
        lastInteractionAt = System.currentTimeMillis()
    }
    // 播放内核（EXO_FFMPEG / EXO_DEFAULT / MEDIA_PLAYER）与解码策略（AUTO / HARDWARE / SOFTWARE）分开控制
    var kernelPref by remember { mutableStateOf(playerKernel) }
    var strategyPref by remember { mutableStateOf(decodeStrategy) }
    // 解码失败后的临时自动降级；只对当前这一集有效，换集/换线/换片后恢复用户选择
    var autoStrategy by remember(item.siteKey, item.id) { mutableStateOf<String?>(null) }
    // 内核决定播放器实现；策略只在内核支持时生效，系统 MediaPlayer 固定为自动
    val activeKernel = kernelPref
    val activeStrategy = if (activeKernel == "MEDIA_PLAYER") "AUTO" else (autoStrategy ?: strategyPref)
    // 已应用的内核 + 策略组合：用于区分“切解码”和“换集”，避免换集时重复起播
    var decoderApplied by remember(item.siteKey, item.id) { mutableStateOf(activeKernel to activeStrategy) }

    /** 切集/换线统一入口：换集后自动降级失效，回到用户选择的解码策略。 */
    fun switchEpisodeIndex(newIndex: Int) {
        if (newIndex == index) return
        if (autoStrategy != null) {
            autoStrategy = null
            // 同步标记，避免解码 effect 把“换集”当成“切解码”再重播一次
            decoderApplied = kernelPref to strategyPref
        }
        index = newIndex
    }
    // 定时关闭：0=关，其他=分钟数
    var sleepTimerMin by remember { mutableIntStateOf(0) }
    // 快速连点剧集时，只让最后一次解析结果生效
    var resolveToken by remember { mutableIntStateOf(0) }
    // 播放状态（定时关闭和控制栏都依赖它，提前定义）
    var playIsPlaying by remember { mutableStateOf(false) }
    // 全屏是独立的 UI 状态，不跟设备方向绑定：TV/平板恒横屏时也能退回详情页
    val configuration = LocalConfiguration.current
    val systemDark = (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    val playerThemeMode = when (themeMode.uppercase(Locale.ROOT)) {
        "AUTO" -> PlayerThemeMode.AUTO
        "DARK" -> PlayerThemeMode.DARK
        else -> PlayerThemeMode.LIGHT
    }
    val playerSkin = when (playerThemeMode) {
        PlayerThemeMode.AUTO -> if (systemDark) DarkPlayerSkin else LightPlayerSkin
        PlayerThemeMode.LIGHT -> LightPlayerSkin
        PlayerThemeMode.DARK -> DarkPlayerSkin
    }
    var fullscreen by remember {
        mutableStateOf(configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
    }
    // 强制横屏锁定：竖屏视频全屏时用户主动锁横屏
    var forceLandscapeLock by remember { mutableStateOf(false) }
    // 电视/盒子不参与方向切换（很多 TV 的 smallestScreenWidthDp 也只有 540）；手机/平板可以转
    val isPhoneLike = (configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) !=
        Configuration.UI_MODE_TYPE_TELEVISION
    // 手机物理旋转时同步全屏状态；平板/TV 恒横屏，不能跟着方向走
    LaunchedEffect(configuration.orientation) {
        if (!isPhoneLike) return@LaunchedEffect
        val nowLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (nowLandscape != fullscreen) {
            fullscreen = nowLandscape
            controlsVisible = true
            touchControls()
        }
    }
    var settingsOpen by remember { mutableStateOf(false) }
    // 详情面板（展示在播放器下方区域内）
    var showSynopsis by remember(item.id) { mutableStateOf(false) }
    // 设置面板退场动画期间保持挂载
    var settingsMounted by remember { mutableStateOf(false) }
    LaunchedEffect(settingsOpen) {
        if (settingsOpen) {
            settingsMounted = true
        } else {
            // 关闭面板后重新开始自动隐藏倒计时，避免控制栏瞬间消失
            touchControls()
            delay(280)
            settingsMounted = false
        }
    }
    // 横屏选集抽屉 / 换源抽屉
    var episodesOpen by remember { mutableStateOf(false) }
    var sourcesOpen by remember { mutableStateOf(false) }
    // 竖屏续播提示：点过就不再显示
    var resumeDismissed by remember(item.siteKey, item.id) { mutableStateOf(false) }
    // 缓冲进度 / 实时网速 / 视频分辨率
    var playBuffered by remember { mutableIntStateOf(0) }
    var bitrateEstimate by remember { mutableLongStateOf(0L) }
    var videoWidth by remember { mutableIntStateOf(0) }
    var videoHeight by remember { mutableIntStateOf(0) }
    // 竖屏视频（短剧常见 9:16）：竖屏页按视频比例展示，全屏时不强制横屏
    val isPortraitVideo = videoWidth > 0 && videoHeight > videoWidth
    // 遥控器焦点：控制栏出现时落到返回键，避免方向键没有落点
    val backFocusRequester = remember { FocusRequester() }

    val bandwidthMeter = remember(context) {
        DefaultBandwidthMeter.getSingletonInstance(context)
    }

    val player = remember(activeKernel, activeStrategy) {
        // 内核：
        // EXO_FFMPEG：Media3 + Jellyfin ffmpeg 扩展（格式最全）
        // EXO_DEFAULT：Media3 默认内核
        // MEDIA_PLAYER：当前映射到 EXO_DEFAULT，策略固定自动，不参与自动降级
        // 策略：
        // AUTO：硬解优先 + 解码失败回退
        // HARDWARE：强制硬解，不做回退
        // SOFTWARE：优先 Android 软件解码器
        // 注意：这里用的是 active*，自动降级只改当前播放器，不改用户设置
        val factory = DefaultRenderersFactory(context).apply {
            if (activeKernel == "EXO_FFMPEG") {
                setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            }
            when (activeStrategy) {
                "HARDWARE" -> {
                    setMediaCodecSelector(MediaCodecSelector.DEFAULT)
                    setEnableDecoderFallback(false)
                }
                "SOFTWARE" -> {
                    setMediaCodecSelector(MediaCodecSelector.PREFER_SOFTWARE)
                    setEnableDecoderFallback(true)
                }
                else -> {
                    setMediaCodecSelector(MediaCodecSelector.DEFAULT)
                    setEnableDecoderFallback(true)
                }
            }
        }
        ExoPlayer.Builder(context, factory)
            .setBandwidthMeter(bandwidthMeter)
            .build()
    }
    var autoRevertTempSpeedJob: kotlinx.coroutines.Job? = null
    lateinit var stopTempSpeed: () -> Unit
    val startTempSpeed: () -> Unit = {
        tempSpeedActive = true
        val boost = (speed * 2f).coerceAtMost(4f)
        player.setPlaybackSpeed(boost)
        markInteractive()
        android.widget.Toast.makeText(
            context,
            "临时加速 ${if (boost == boost.toInt().toFloat()) boost.toInt() else boost}x  再次点击暂停键恢复",
            android.widget.Toast.LENGTH_SHORT,
        ).show()
        autoRevertTempSpeedJob?.cancel()
        autoRevertTempSpeedJob = scope.launch {
            delay(10_000)
            stopTempSpeed()
        }
    }
    stopTempSpeed = {
        if (tempSpeedActive) {
            tempSpeedActive = false
            autoRevertTempSpeedJob?.cancel()
            autoRevertTempSpeedJob = null
            player.setPlaybackSpeed(speed)
        }
    }
    val groups = remember(episodes) { episodes.map { it.group }.distinct() }
    var groupIndex by remember(episodes) { mutableIntStateOf(0) }
    val audioGroups = currentTracks?.groups
        ?.filter { it.type == C.TRACK_TYPE_AUDIO && it.isSupported }
        .orEmpty()
    val textGroups = currentTracks?.groups
        ?.filter { it.type == C.TRACK_TYPE_TEXT && it.isSupported }
        .orEmpty()

    // 退到后台（Home 键 / 切走 App）时暂停播放，回到前台再恢复；画中画不会触发 onStop，不受影响
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeOnForeground by remember { mutableStateOf(false) }
    var appInBackground by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    appInBackground = true
                    // 正在解析新集时也算“想继续看”，回前台后自动接着播
                    resumeOnForeground = player.playWhenReady || resolving
                    if (player.playWhenReady) player.pause()
                }
                Lifecycle.Event.ON_START -> {
                    appInBackground = false
                    if (resumeOnForeground) {
                        resumeOnForeground = false
                        player.play()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun jumpToGroup(gIdx: Int) {
        groupIndex = gIdx
        val targetGroup = groups.getOrNull(gIdx) ?: return
        val target = episodes.indexOfFirst { it.group == targetGroup }
        if (target >= 0) switchEpisodeIndex(target)
    }

    fun cycleAudio() {
        if (audioGroups.isEmpty()) return
        audioIndex = (audioIndex + 1) % audioGroups.size
        val group = audioGroups[audioIndex]
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
            .build()
    }

    fun applySpeed() {
        player.setPlaybackSpeed(speed)
    }

    fun trackLabel(group: Tracks.Group, fallback: Int): String {
        val format = group.mediaTrackGroup.takeIf { it.length > 0 }?.getFormat(0)
        val name = format?.label?.takeIf { it.isNotBlank() }
            ?: format?.language?.takeIf { it.isNotBlank() && it != "und" }
        return name ?: "字幕 $fallback"
    }

    fun applySubtitleSelection() {
        val builder = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitles)
        if (subtitles) {
            val group = textGroups.getOrNull(subtitleIndex - 1)
            if (group != null) {
                builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
            } else {
                builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
            }
        }
        player.trackSelectionParameters = builder.build()
    }

    fun toggleSubtitles() {
        subtitles = !subtitles
        subtitleIndex = if (subtitles && textGroups.isNotEmpty()) 1 else 0
        applySubtitleSelection()
    }

    fun cycleSubtitle() {
        if (textGroups.isEmpty()) {
            toggleSubtitles()
            return
        }
        when {
            !subtitles -> {
                subtitles = true
                subtitleIndex = 1
            }
            subtitleIndex >= textGroups.size -> {
                subtitles = false
                subtitleIndex = 0
            }
            else -> subtitleIndex += 1
        }
        applySubtitleSelection()
    }

    fun subtitleTrackLabel(): String = when {
        !subtitles -> "关"
        textGroups.isEmpty() -> "开（无内嵌）"
        subtitleIndex <= 0 -> "自动"
        else -> trackLabel(textGroups[subtitleIndex - 1], subtitleIndex)
    }

    // ── 字幕偏移 + 字号（每次变了实时 apply 到 SubtitleView） ──
    LaunchedEffect(subtitleOffsetMs, subtitleSizeDp, subtitleViewRef) {
        subtitleViewRef?.let { view ->
            // Media3 1.11.1：setTextSize → setFixedTextSize
            view.setFixedTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, subtitleSizeDp)
            // 有延迟时隐藏内置字幕，避免它提前显示；改由 Compose 覆盖层延迟渲染
            view.visibility = if (subtitleOffsetMs > 0) View.GONE else View.VISIBLE
        }
    }

    // ── 定时关闭：到点了自动暂停 ──
    LaunchedEffect(sleepTimerMin, playIsPlaying) {
        if (sleepTimerMin > 0 && playIsPlaying) {
            delay(sleepTimerMin * 60_000L)
            if (player.isPlaying) {
                player.pause()
                sleepTimerMin = 0
            }
        }
    }

    // ── 自动隐藏控制栏（横屏/竖屏通用，3s 无操作且播放中才隐藏） ──
    LaunchedEffect(controlsVisible, settingsOpen, episodesOpen, sourcesOpen, screenLocked, fullscreen, playIsPlaying) {
        // 仅在横屏全屏锁定后才走「极简锁定」：控制层照常 3 秒自动隐藏，只留解锁按钮
        val lockedLandscape = screenLocked && fullscreen && !isPortraitVideo
        if (settingsOpen || episodesOpen || sourcesOpen) { controlsVisible = true; return@LaunchedEffect }
        if ((screenLocked || !playIsPlaying) && !lockedLandscape) { controlsVisible = true; return@LaunchedEffect }
        if (!controlsVisible) return@LaunchedEffect
        while (controlsVisible) {
            delay(250)
            if (settingsOpen || episodesOpen || sourcesOpen) return@LaunchedEffect
            if ((screenLocked || !playIsPlaying) && !lockedLandscape) return@LaunchedEffect
            if (System.currentTimeMillis() - lastInteractionAt >= 3000) {
                controlsVisible = false
            }
        }
    }

    // 横屏控制栏出现时把遥控器焦点交给返回键（PlayerView 不再抢焦点）
    LaunchedEffect(fullscreen, controlsVisible, settingsOpen, episodesOpen, sourcesOpen, screenLocked) {
        if (fullscreen && controlsVisible && !settingsOpen && !episodesOpen && !sourcesOpen && !screenLocked) {
            runCatching { backFocusRequester.requestFocus() }
        }
    }

    fun startSource(source: PlaybackSource, positionMs: Long) {
        activeSource = source
        activeSkips = source.skips
        // 只在新片源自带 timeshift 时更新回看模板；时移重播返回的地址不含 timeshift，沿用原模板
        source.timeshift?.takeIf { it.isValid(System.currentTimeMillis()) }?.let { config ->
            timeshiftConfig = config
            timeshiftOrigin = source
            timeshiftNowMs = System.currentTimeMillis()
        }
        val dataSource = OkHttpDataSource.Factory(PlaybackHttp.client)
            .setDefaultRequestProperties(com.blinkbox.tv.data.UserAgents.resolveHeaders(source.headers))
        val itemBuilder = ExoMediaItem.Builder().setUri(source.url)
        externalSubtitle?.let { uri ->
            itemBuilder.setSubtitleConfigurations(
                listOf(
                    ExoMediaItem.SubtitleConfiguration.Builder(uri)
                        .setMimeType(subtitleMimeType(uri, externalSubtitleName))
                        .setLanguage("und")
                        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                        .build(),
                ),
            )
        }
        source.drm?.let { drm ->
            val scheme = when {
                drm.type.contains("playready", true) -> C.PLAYREADY_UUID
                drm.type.contains("widevine", true) -> C.WIDEVINE_UUID
                drm.type.contains("clearkey", true) -> C.CLEARKEY_UUID
                drm.key.trimStart().startsWith("{") && drm.key.contains("\"keys\"", true) ->
                    C.CLEARKEY_UUID
                else -> null
            }
            if (scheme != null) {
                itemBuilder.setDrmConfiguration(
                    ExoMediaItem.DrmConfiguration.Builder(scheme)
                        .setLicenseUri(drm.key.takeIf { it.isNotBlank() })
                        .setLicenseRequestHeaders(drm.header)
                        .setMultiSession(scheme != C.CLEARKEY_UUID)
                        .setForceDefaultLicenseUri(drm.forceKey)
                        .build(),
                )
            }
        }
        val mediaSource = DefaultMediaSourceFactory(dataSource)
            .createMediaSource(itemBuilder.build())
        player.setMediaSource(mediaSource, positionMs.coerceAtLeast(0L))
        player.prepare()
        // 后台时只准备好不发声，回前台再继续
        player.playWhenReady = !appInBackground
        player.setPlaybackSpeed(speed)
    }

    // 外挂字幕：选择后重新构建 MediaItem 并保持当前进度
    val subtitlePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            externalSubtitle = uri
            externalSubtitleName = querySubtitleName(context, uri)
            subtitles = true
            subtitleIndex = 0
            applySubtitleSelection()
            activeSource?.let { startSource(it, player.currentPosition) }
        }
    }

    /** 请求 timeshift 模板在某个时间点的真实地址；接口可能直接返回播放列表。 */
    suspend fun resolveTimeshiftSource(
        config: PlaybackTimeshift,
        epochMs: Long,
        headers: Map<String, String>,
    ): Result<PlaybackSource> = withContext(Dispatchers.IO) {
        runCatching {
            val templateUrl = config.urlAt(epochMs)
            val builder = okhttp3.Request.Builder().url(templateUrl)
            headers.forEach { (key, value) -> runCatching { builder.header(key, value) } }
            PlaybackHttp.client.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) error("时移接口 HTTP ${response.code}")
                val body = response.body?.string().orEmpty().trimStart('\uFEFF')
                if (!body.startsWith("{")) {
                    // 直接返回播放列表：模板地址本身即可播放
                    return@use PlaybackSource(
                        templateUrl,
                        com.blinkbox.tv.data.UserAgents.resolveHeaders(
                            com.blinkbox.tv.data.ConfigHeaders.merged(headers),
                        ),
                    )
                }
                val json = org.json.JSONObject(body)
                val msg = json.optString("msg")
                if (msg.isNotBlank()) error(msg)
                val real = json.optString("url").ifBlank { json.optString("playUrl") }
                if (real.isBlank()) error("时移接口缺少播放地址")
                val merged = LinkedHashMap(headers)
                json.optJSONObject("header")?.let { header ->
                    header.keys().forEach { key -> merged[key] = header.optString(key) }
                }
                PlaybackSource(
                    com.github.catvod.Proxy.normalize(real),
                    com.blinkbox.tv.data.UserAgents.resolveHeaders(
                        com.blinkbox.tv.data.ConfigHeaders.merged(merged),
                    ),
                )
            }
        }
    }

    fun returnToLive() {
        val origin = timeshiftOrigin ?: return
        timeshiftToken += 1
        timeshiftSeeking = false
        timeshiftAnchorMs = 0L
        failoverHint = "已回到直播"
        startSource(origin, 0L)
    }

    fun seekTimeshift(virtualMs: Long) {
        val config = timeshiftConfig ?: return
        if (timeshiftSeeking) return
        val now = System.currentTimeMillis()
        val windowStart = config.startAt(now)
        val duration = (now - windowStart).coerceAtLeast(0L)
        val target = virtualMs.coerceIn(0L, duration)
        // 拖到接近直播边缘直接回到直播
        if (duration - target <= 10_000L) {
            returnToLive()
            return
        }
        val epoch = windowStart + target
        val origin = timeshiftOrigin ?: return
        val token = ++timeshiftToken
        timeshiftSeeking = true
        failoverHint = "时移加载中…"
        scope.launch {
            val result = resolveTimeshiftSource(config, epoch, origin.headers)
            if (token != timeshiftToken) return@launch
            timeshiftSeeking = false
            result.onSuccess { source ->
                timeshiftAnchorMs = epoch
                startSource(source, 0L)
                failoverHint = "时移回看 ${formatClock(epoch)}"
            }.onFailure { failure ->
                failoverHint = "时移播放失败：${failure.message ?: "未知错误"}"
            }
        }
    }

    fun captureCurrentProgress() {
        if (isLive) return
        val previous = lastPlayedEpisode ?: return
        if (player.mediaItemCount == 0) return
        val duration = player.duration
        if (duration > 0L) {
            sessionPositions[previous.name] = player.currentPosition.coerceAtLeast(0L) to duration
        }
    }

    val episodesByGroup = remember(episodes) { episodes.groupBy { it.group } }

    fun indexInCurrentGroup(episode: Episode): Int {
        val groupEpisodes = episodesByGroup[episode.group] ?: return 0
        return groupEpisodes.indexOfFirst { it.url == episode.url }.coerceAtLeast(0)
    }

    /** 播放失败时切到下一条未试线路：同名集优先，其次同序号，保持播放进度。 */
    fun switchToNextLine(positionMs: Long): Boolean {
        val current = episodes.getOrNull(index) ?: return false
        triedGroups += current.group
        val startAt = groups.indexOf(current.group)
        if (startAt < 0) return false
        val orderInGroup = indexInCurrentGroup(current)
        val targetGroup = groups.drop(startAt + 1).firstOrNull {
            it !in triedGroups && episodesByGroup[it].orEmpty().isNotEmpty()
        } ?: return false
        val lineEpisodes = episodesByGroup[targetGroup].orEmpty()
        val targetOffset = EpisodeMatcher.indexOfSameEpisode(
            currentName = current.name,
            targetNames = lineEpisodes.map { it.name },
            fallbackIndex = orderInGroup,
        )
        val target = lineEpisodes.getOrNull(targetOffset) ?: return false
        val targetIndex = episodes.indexOf(target)
        if (targetIndex < 0 || targetIndex == index) return false
        triedGroups += targetGroup
        lineSwitchPosition = positionMs.coerceAtLeast(0L)
        lineSwitchInProgress = true
        failoverHint = "线路播放失败，已自动切换到「$targetGroup」"
        switchEpisodeIndex(targetIndex)
        return true
    }

    /** 线路全部失败：请求跨站换源，保持当前集和进度。 */
    fun requestSourceFailover(positionMs: Long) {
        if (isLive || autoSourceRequested) return
        autoSourceRequested = true
        failoverHint = "线路已全部失败，正在自动换源…"
        val episode = episodes.getOrNull(index)
        onAutoSwitchSource(
            episode?.name,
            index,
            positionMs.coerceAtLeast(0L),
        )
    }

    fun playEpisode(episode: Episode, positionMs: Long) {
        captureCurrentProgress()
        episodeStartMs = positionMs.coerceAtLeast(0L)
        lastPlayedEpisode = episode
        error = null
        // 新一集重新判定时移；旧的回看锚点与进行中的时移请求全部作废
        timeshiftConfig = null
        timeshiftOrigin = null
        timeshiftAnchorMs = 0L
        timeshiftSeeking = false
        timeshiftToken += 1
        val token = ++resolveToken
        // 切集立刻停掉上一集，避免解析新地址期间旧集的声音还在继续
        player.stop()
        player.clearMediaItems()
        // 清掉上一集残留的延迟字幕
        delayedCues = emptyList()
        lastShiftCues = emptyList()
        val cached = preloaded?.takeIf { it.first == episode.url }?.second
        if (cached != null) {
            resolving = false
            preloaded = null
            startSource(cached, positionMs)
            return
        }
        resolving = true
        scope.launch {
            val result = onResolve(episode)
            // 期间用户又点了别的集，本次结果直接丢弃
            if (token != resolveToken) return@launch
            resolving = false
            result.onSuccess { source -> startSource(source, positionMs) }
                .onFailure { failure ->
                    if (autoSwitchEnabled && !isLive && switchToNextLine(positionMs)) {
                        // 已自动切到下一条线路
                    } else if (autoSwitchEnabled && !isLive) {
                        requestSourceFailover(positionMs)
                    } else {
                        error = "播放地址解析失败：${failure.message ?: "未知错误"}"
                        if (!errorReported) {
                            errorReported = true
                            onError()
                        }
                    }
                }
        }
    }

    LaunchedEffect(index, episodes) {
        val episode = episodes.getOrNull(index) ?: return@LaunchedEffect
        // 自动换线引起的切集：保留已试线路和自动换源状态；手动切集则重开一轮
        val fromLineSwitch = lineSwitchInProgress
        lineSwitchInProgress = false
        if (!fromLineSwitch) {
            triedGroups.clear()
            failoverHint = null
            autoSourceRequested = false
        }
        // 切集前先记下上一集的最新位置
        if (playbackStarted) captureCurrentProgress()
        // 首次进入沿用导航传入的起点；切集时恢复该集上次看到的位置（已看完则从头播）
        val restoredPosition = lineSwitchPosition ?: if (!playbackStarted) {
            pendingStartMs
        } else {
            pendingStartMs.takeIf { it > 0L } ?: run {
                val session = sessionPositions[episode.name]
                when {
                    // 本场会话里的进度最新
                    session != null && session.second > 0L ->
                        if (session.first >= session.second * 0.95) 0L else session.first
                    else -> {
                        val progress = resumeSnapshot?.episodePositions?.get(episode.name)
                        val fallback = resumeSnapshot?.takeIf { it.episodeName == episode.name }
                        when {
                            progress != null -> if (progress.finished) 0L else progress.positionMs
                            fallback != null -> if (fallback.finished) 0L else fallback.positionMs
                            else -> 0L
                        }
                    }
                }.coerceAtLeast(0L)
            }
        }
        lineSwitchPosition = null
        playbackStarted = true
        retryCount = 0
        decodeAttempts.clear()
        errorReported = false
        // 点开就记历史：进度沿用该集已保存的值，不必等看满 30 秒
        onProgress(episode, restoredPosition, 0L)
        playEpisode(episode, restoredPosition)
        pendingStartMs = 0L
        val gIdx = groups.indexOfFirst { it == episode.group }
        if (gIdx >= 0) groupIndex = gIdx
    }

    LaunchedEffect(index) {
        // 固定本次轮询对应的集，避免刚自动连播、播放器还没切过来时把上一集的位置写到新集上
        val loopIndex = index
        while (true) {
            delay(5000)
            val episode = episodes.getOrNull(loopIndex) ?: continue
            // 正在解析新集（播放器已清空）时不写进度，避免把上一集的位置或 0 记到新集上
            if (player.mediaItemCount == 0) continue
            val duration = player.duration
            if (!isLive && duration > 0L && player.currentPosition.toDouble() > duration * 0.7) {
                val next = episodes.getOrNull(loopIndex + 1)
                if (next != null && preloaded?.first != next.url) {
                    onResolve(next).onSuccess { source -> preloaded = next.url to source }
                }
            }
            val position = player.currentPosition.coerceAtLeast(0L)
            if (!isLive && duration > 0L) {
                sessionPositions[episode.name] = position to duration
            }
            onProgress(episode, position, duration.coerceAtLeast(0L))
        }
    }

    // 轻提示自动消失，不打断播放
    LaunchedEffect(failoverHint) {
        if (failoverHint != null) {
            delay(2600)
            failoverHint = null
        }
    }

    // 片源本身不可用（详情失败/没有剧集）：不等用户点重试，直接自动换源
    LaunchedEffect(pageError, episodes, detail, autoSwitchEnabled) {
        if (isLive || !autoSwitchEnabled || autoSourceRequested) return@LaunchedEffect
        val sourceFailed = pageError != null || (detail != null && episodes.isEmpty())
        if (!sourceFailed) return@LaunchedEffect
        autoSourceRequested = true
        failoverHint = "当前片源不可用，正在自动换源…"
        onAutoSwitchSource(null, 0, 0L)
    }

    // 自动换源也找不到可用片源：此时才允许出现错误层
    LaunchedEffect(autoSourceExhausted) {
        if (autoSourceExhausted && !isLive) {
            failoverHint = null
            error = "已尝试全部线路和片源，仍无法播放"
            if (!errorReported) {
                errorReported = true
                onError()
            }
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(err: PlaybackException) {
                val episode = episodes.getOrNull(index)
                val position = player.currentPosition.coerceAtLeast(0L)
                val code = err.errorCode
                val decodeError = code == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                    code == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
                    code == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ||
                    code == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                    code == PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED
                val httpError = code == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
                    code == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND
                val parseError = code == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
                    code == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ||
                    code == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                    code == PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED

                // 第一层：解码失败先切软解；软解仍失败再切硬解试一次，之后才换线
                // 系统 MediaPlayer 内核不支持策略切换，不参与自动降级
                if (episode != null && decodeError && activeKernel != "MEDIA_PLAYER") {
                    val current = autoStrategy ?: strategyPref
                    val next = when {
                        current != "SOFTWARE" && "SOFTWARE" !in decodeAttempts -> "SOFTWARE"
                        current != "HARDWARE" && "HARDWARE" !in decodeAttempts -> "HARDWARE"
                        else -> null
                    }
                    if (next != null) {
                        decodeAttempts += current
                        failoverHint = if (next == "SOFTWARE") {
                            "解码失败，已切换软解并继续播放"
                        } else {
                            "解码失败，已切换硬解并继续播放"
                        }
                        pendingDecoderResumeMs = position
                        // 只改本次播放的临时解码策略，不动用户设置
                        autoStrategy = next
                        return
                    }
                }

                // 第二层：解析/鉴权错误重新解析一次，比同 URL 重试更有意义
                if (episode != null && retryCount < 1 && (parseError || httpError)) {
                    retryCount += 1
                    failoverHint = if (parseError) "播放地址异常，正在重新解析…" else "片源请求失败，正在重新解析…"
                    scope.launch { playEpisode(episode, position) }
                    return
                }

                // 第三层：网络/未知错误同地址静默重试一次
                if (episode != null && retryCount < 1 && !decodeError && !parseError && !httpError) {
                    retryCount += 1
                    failoverHint = "播放失败，正在自动重试…"
                    scope.launch {
                        delay(1200)
                        playEpisode(episode, position)
                    }
                    return
                }

                if (autoSwitchEnabled && !isLive) {
                    // 第四层：自动切下一条线路
                    if (episode != null && switchToNextLine(position)) return
                    // 第五层：线路用尽，自动跨站换源
                    requestSourceFailover(position)
                    return
                }

                error = "播放失败：${err.errorCodeName}"
                if (!errorReported) {
                    errorReported = true
                    onError()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    retryCount = 0
                    applySpeed()
                }
                if (playbackState == Player.STATE_ENDED) {
                    // 看完后立即按“已看完”落库，避免下次仍提示继续观看
                    val episode = episodes.getOrNull(index)
                    val duration = player.duration.coerceAtLeast(0L)
                    if (episode != null && duration > 0L) {
                        onProgress(episode, duration, duration)
                    }
                }
                if (playbackState == Player.STATE_ENDED && autoNext && !isLive && index < episodes.lastIndex) {
                    switchEpisodeIndex(index + 1)
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                currentTracks = tracks
            }
        }
        player.addListener(listener)
        onDispose {
            if (player.mediaItemCount > 0) {
                episodes.getOrNull(index)?.let { episode ->
                    onProgress(episode, player.currentPosition.coerceAtLeast(0), player.duration.coerceAtLeast(0))
                }
            }
            player.removeListener(listener)
            player.release()
        }
    }

    // 切换内核或解码策略会重建播放器实例，这里按切换前的进度重新拉起当前集，避免停在黑屏。
    // 只切解码时复用已解析好的播放源：不重新请求 JAR/解析接口，也不会清掉时移状态。
    LaunchedEffect(activeKernel, activeStrategy) {
        val applied = activeKernel to activeStrategy
        if (applied == decoderApplied) return@LaunchedEffect
        decoderApplied = applied
        val resume = pendingDecoderResumeMs
        pendingDecoderResumeMs = 0L
        val episode = episodes.getOrNull(index) ?: return@LaunchedEffect
        val reuse = activeSource?.takeIf { lastPlayedEpisode?.url == episode.url }
        if (reuse != null) {
            error = null
            startSource(reuse, resume)
        } else {
            playEpisode(episode, resume)
        }
    }

    // ── 播放器状态（自定义控制栏用） ─────────────────────
    var playPosition by remember { mutableIntStateOf(0) }
    var playDuration by remember { mutableIntStateOf(0) }

    // 时移窗口每秒推进一次：窗口右端永远是“现在”
    LaunchedEffect(timeshiftConfig) {
        while (timeshiftConfig != null) {
            timeshiftNowMs = System.currentTimeMillis()
            delay(1000)
        }
    }
    val tsWindowStart = timeshiftConfig?.startAt(timeshiftNowMs) ?: 0L
    val tsDurationMs = if (timeshiftConfig != null) {
        (timeshiftNowMs - tsWindowStart).coerceAtLeast(0L)
    } else {
        0L
    }
    // 只有直播流（时长未知）或已经进入回看时才启用独立时移时间轴，
    // 避免普通点播源恰好带 timeshift 字段时被错误接管进度条。
    val tsActive = timeshiftConfig != null && tsDurationMs > 0L &&
        (isLive || playDuration <= 0 || timeshiftAnchorMs > 0L)
    val tsAtLive = timeshiftAnchorMs <= 0L
    // 回看时：锚点到窗口起点的偏移 + 播放器内部进度 = 虚拟时间轴位置
    val tsPositionMs = when {
        !tsActive -> 0L
        tsAtLive -> tsDurationMs
        else -> ((timeshiftAnchorMs - tsWindowStart) + playPosition)
            .coerceIn(0L, tsDurationMs)
    }
    // 时移可用时，控制栏按可拖动进度条渲染；停在直播边缘仍显示 LIVE
    val barLive = isLive && (!tsActive || tsAtLive)

    // 片头/片尾：FongMi 语义，<0 自动跟随片源，0 不跳过，>0 固定毫秒

    // 轮询协程只跟随 player 重建，这里用最新值避免切集/换源后读到旧列表
    val latestEpisodes by rememberUpdatedState(episodes)
    val latestSkips by rememberUpdatedState(activeSkips)

    // 播放中 250ms 轮询；暂停且控制栏隐藏时降到 1s，避免无意义的持续重组。
    // 只在数值真正变化时写 State；缓冲/网速只在控制栏可见时才更新。
    LaunchedEffect(player) {
        while (true) {
            val playing = player.isPlaying
            val position = player.currentPosition.coerceAtLeast(0L).toInt()
            if (position != playPosition) playPosition = position
            val duration = if (player.duration > 0L) player.duration.toInt() else 0
            if (duration != playDuration) playDuration = duration
            if (playing != playIsPlaying) playIsPlaying = playing
            if (controlsVisible) {
                val buffered = player.bufferedPosition.coerceAtLeast(0L).toInt()
                if (buffered != playBuffered) playBuffered = buffered
                val bitrate = bandwidthMeter.bitrateEstimate
                if (bitrate != bitrateEstimate) bitrateEstimate = bitrate
            }
            val videoGroup = currentTracks?.groups?.firstOrNull {
                it.type == C.TRACK_TYPE_VIDEO && it.isSupported
            }
            val videoFormat = videoGroup?.mediaTrackGroup
                ?.takeIf { it.length > 0 }
                ?.getFormat(0)
            videoWidth = videoFormat?.width ?: 0
            videoHeight = videoFormat?.height ?: 0
            // 字幕延迟：记录当前字幕，等延迟到点后再交给覆盖层显示
            if (isLive || subtitleOffsetMs <= 0) {
                if (delayedCues.isNotEmpty()) delayedCues = emptyList()
            } else {
                val cues = player.currentCues.cues
                if (cues != lastShiftCues || subtitleOffsetMs != lastShiftOffset) {
                    lastShiftCues = cues
                    lastShiftOffset = subtitleOffsetMs
                    val token = ++cueShiftToken
                    val shiftMs = subtitleOffsetMs
                    scope.launch {
                        delay(shiftMs.toLong())
                        if (token == cueShiftToken) delayedCues = cues
                    }
                }
            }
            // 自动跳过：片头 / 中段 / 片尾（按剧设置 + 数据源 skips）
            if (!isLive && playDuration > 0) {
                val durationMs = playDuration.toLong()
                val capMs = durationMs / 2
                val posMs = playPosition.toLong()
                val skips = latestSkips
                if (!introAutoApplied) {
                    // <0 = 自动跟随片源 opening 片段；>0 = 固定毫秒；0 = 不跳过
                    val openingEnd = skips.firstOrNull {
                        it.isOpening && !it.isToEnd() && it.start == 0L
                    }?.end?.takeIf { it in 1L until capMs } ?: 0L
                    val configured = introSkipMs
                    val target = when {
                        configured > 0L -> configured.takeIf { it in 1L until capMs } ?: 0L
                        configured < 0L -> openingEnd
                        else -> 0L
                    }
                    // 续播点在片头之后时不能往回跳
                    val from = maxOf(posMs, episodeStartMs)
                    if (target > 0L && from < target) player.seekTo(target)
                    introAutoApplied = true
                }
                skips.firstOrNull { it.isMiddle && it.contains(posMs) }?.end?.let { end ->
                    player.seekTo(end.coerceIn(posMs, durationMs))
                }
                if (!outroTriggered) {
                    val remaining = durationMs - posMs
                    val endingSegment = skips.any { it.isEnding && it.contains(posMs) }
                    val configured = outroSkipMs
                    val trigger = when {
                        configured > 0L -> configured in 1L until capMs && remaining <= configured
                        configured < 0L -> endingSegment
                        else -> false
                    }
                    // 没有配置片尾且片尾片段也没命中时，自动连播开启则在剩余 2~3s 时预触发下一集
                    // （提前切集避免 STATE_ENDED 竞争，也消掉结尾黑屏间隙）
                    val preTrigger = !trigger && autoNext &&
                        remaining in 2000L..3000L &&
                        index < latestEpisodes.lastIndex
                    if (trigger || preTrigger) {
                        outroTriggered = true
                        if (index < latestEpisodes.lastIndex) {
                            switchEpisodeIndex(index + 1)
                        } else {
                            player.seekTo(durationMs)
                        }
                    }
                }
            }
            // 控制栏可见时 250ms（拖动/进度需要跟手）；隐藏时 1s 足够，
            // 自动跳过片头片尾/中段广告仍能在一秒内命中。
            delay(if (controlsVisible) 250L else 1000L)
        }
    }

    val currentEpisode = episodes.getOrNull(index)
    // 展示用的完整播放链接：相对地址补全成可在浏览器打开的 http(s) 地址
    val playPageUrl = remember(currentEpisode?.url, siteBaseUrl) {
        currentEpisode?.url?.let { absolutePlayUrl(it, siteBaseUrl) }.orEmpty()
    }
    val accent = remember(playerSkin) {
        AccentPalette(
            name = if (playerSkin.dark) "云金 · 深" else "云金 · 浅",
            primary = playerSkin.accent,
            secondary = if (playerSkin.dark) Color(0xFFB97A4A) else Color(0xFF6E452C),
            glow = playerSkin.accent.copy(alpha = 0.28f),
        )
    }
    val activity = context.findActivity()

    fun exitFullscreen() {
        // 退出全屏 = 回到详情页 UI；全屏状态与设备方向解耦
        fullscreen = false
        forceLandscapeLock = false
        settingsOpen = false
        episodesOpen = false
        sourcesOpen = false
        if (isPhoneLike) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    fun leavePlayer() {
        // 直接离开播放页，方向由 onDispose 统一恢复
        onBack()
    }

    // PlayerScreen 退出时无条件恢复 Activity 方向 + 系统栏
    // （不管什么路径离开——返回键、onBack()、进程被杀重启，都要重置，否则 App 下次进来还是横屏）
    DisposableEffect(Unit) {
        onDispose {
            activity?.apply {
                // 1. 恢复方向传感器（允许横竖屏旋转）
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                // 2. 恢复系统栏（退出全屏）
                WindowCompat.getInsetsController(window, window.decorView)
                    ?.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // 横屏即全屏：隐藏系统栏，退回竖屏或离开页面时恢复
    DisposableEffect(fullscreen) {
        val controller = activity?.window?.let {
            WindowCompat.getInsetsController(it, it.decorView)
        }
        if (fullscreen) {
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }

    // 横屏选集抽屉打开时，返回键先关抽屉
    BackHandler(enabled = episodesOpen) { episodesOpen = false }

    // 换源抽屉打开时，返回键先关抽屉
    BackHandler(enabled = sourcesOpen) { sourcesOpen = false }

    // 画面锁定时，返回键先解锁
    BackHandler(enabled = screenLocked) { screenLocked = false }

    // 设置面板打开时，返回键先关面板
    BackHandler(enabled = settingsOpen) { settingsOpen = false }

    // 详情面板打开时，返回键先关面板
    BackHandler(enabled = showSynopsis) { showSynopsis = false }

    // 全屏 → 返回键先收控制栏；控制栏已收起时退回竖屏播放详情页
    BackHandler(enabled = fullscreen && !screenLocked && !settingsOpen && !episodesOpen && !sourcesOpen) {
        if (controlsVisible) {
            controlsVisible = false
        } else {
            exitFullscreen()
        }
    }

    // 非全屏（竖屏详情）+ 面板关 + 未锁定 → 离开播放页
    BackHandler(enabled = !fullscreen && !settingsOpen && !episodesOpen && !sourcesOpen && !screenLocked) {
        leavePlayer()
    }

    fun toggleFullscreen() {
        val target = !fullscreen
        fullscreen = target
        forceLandscapeLock = false
        settingsOpen = false
        episodesOpen = false
        markInteractive()
        if (target) {
            // 竖屏视频（短剧）全屏时保持竖屏，只有横屏视频才强制横屏；
            // 用户可后续点"强制横屏"按钮覆盖
            if (!isPortraitVideo) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        } else if (isPhoneLike) {
            // 手机退出全屏：强制回竖屏详情
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            // 平板/TV：恢复系统方向，靠 fullscreen 标记展示详情布局
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    fun toggleForceLandscape() {
        forceLandscapeLock = !forceLandscapeLock
        if (forceLandscapeLock) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            // 取消强制：竖屏视频回到竖屏，横屏视频保持横屏
            if (isPortraitVideo) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            } else {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    val waitingDetail = detail == null && pageError == null && !isLive

    // 画面锁定期间固定当前屏幕方向，解锁后恢复
    var lockOrientationApplied by remember { mutableStateOf(false) }
    LaunchedEffect(screenLocked) {
        val act = activity ?: return@LaunchedEffect
        if (screenLocked) {
            if (!lockOrientationApplied) {
                val landscape =
                    act.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                act.requestedOrientation = if (landscape) {
                    ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT
                }
                lockOrientationApplied = true
            }
        } else if (lockOrientationApplied) {
            lockOrientationApplied = false
            act.requestedOrientation = when {
                fullscreen && !isPortraitVideo -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                fullscreen -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                isPhoneLike -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    CompositionLocalProvider(LocalPlayerSkin provides playerSkin) {
    BoxWithConstraints(Modifier.fillMaxSize().background(playerSkin.bg)) {
        // 竖屏视频按实际比例（9:16 等）展示，横屏视频仍用 16:9
        val videoAspect = if (isPortraitVideo) {
            (videoWidth.toFloat() / videoHeight.toFloat()).coerceIn(0.5f, 0.75f)
        } else {
            16f / 9f
        }
        // 竖屏小窗高度 ↔ 全屏高度之间做动画，播放器 View 始终是同一个
        val videoAreaHeight by animateDpAsState(
            targetValue = if (fullscreen) {
                maxHeight
            } else if (isPortraitVideo) {
                // 竖屏详情页：视频区域封顶为屏幕高度的约 45%，留出空间给详情卡
                val raw = (maxWidth / videoAspect).coerceAtMost(maxHeight)
                raw.coerceAtMost(maxHeight * 0.45f)
            } else {
                (maxWidth / videoAspect).coerceAtMost(maxHeight)
            },
            animationSpec = tween(durationMillis = 320),
            label = "playerVideoHeight",
        )
        // 竖屏视频全屏时沿用竖屏轻量控制层，不再显示横屏那一整套按钮
        if (fullscreen && !isPortraitVideo) {
            // ── 横屏 / 全屏：视频铺满，只留返回与标题 ──────────────────
            Box(
                Modifier
                    .fillMaxSize()
                    .onKeyEvent { event ->
                        // 控制栏隐藏时，任何按键先把它亮起来，再让按键继续传递
                        if (event.type == KeyEventType.KeyDown && !controlsVisible && !screenLocked && !settingsOpen && !episodesOpen && !sourcesOpen) {
                            controlsVisible = true
                        }
                        false // 不拦截按键，继续传递
                    }
            ) {
                if (subtitleOffsetMs > 0) {
                    SubtitleOverlay(
                        cues = delayedCues,
                        fontSizeDp = subtitleSizeDp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 72.dp),
                    )
                }

                // 手势层：左亮度 / 右音量 / 横滑快进 / 双击快进快退
                PlayerGestureLayer(
                    enabled = !screenLocked && !settingsOpen && !episodesOpen && !sourcesOpen,
                    isLive = isLive,
                    durationMs = playDuration,
                    positionMs = playPosition,
                    accent = accent.primary,
                    onInteraction = { touchControls() },
                    onSingleTap = {
                        if (!screenLocked && !settingsOpen && !episodesOpen && !sourcesOpen) {
                            touchControls()
                            controlsVisible = !controlsVisible
                        }
                    },
                    onSeek = { player.seekTo(it.toLong()) },
                    onPlayPause = {
                        if (player.isPlaying) player.pause() else player.play()
                    },
                    onSpeedBoost = { boosting ->
                        player.setPlaybackSpeed(if (boosting) 3f else speed)
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                // 锁定态：透明点击层，单击唤出解锁按钮，双击不响应（不压暗画面）
                if (screenLocked) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(onDoubleTap = {}) {
                                    touchControls()
                                    controlsVisible = !controlsVisible
                                }
                            },
                    )
                }

                AnimatedVisibility(
                    visible = controlsVisible && !screenLocked,
                    enter = slideInVertically(tween(120)) { -it } + fadeIn(tween(120)),
                    exit = slideOutVertically(tween(120)) { -it } + fadeOut(tween(120)),
                    modifier = Modifier.align(Alignment.TopStart),
                ) {
                    LandscapeTopBar(
                        title = item.name,
                        resolution = if (videoWidth > 0 && videoHeight > 0) {
                            "${videoWidth}×${videoHeight}"
                        } else {
                            null
                        },
                        episodeLabel = if (!isLive && episodes.isNotEmpty()) {
                            "第 ${index + 1}/${episodes.size} 集"
                        } else {
                            null
                        },
                        speed = speed,
                        isFavorite = isFavorite,
                        isLive = isLive,
                        accent = accent.primary,
                        backFocusRequester = backFocusRequester,
                        onBack = { markInteractive(); exitFullscreen() },
                        onPip = { context.findActivity()?.enterPipSafely() },
                        onToggleFavorite = onToggleFavorite,
                        onOpenSources = if (isLive) {
                            null
                        } else {
                            {
                                markInteractive()
                                sourcesOpen = true
                                if (sourceCandidates.isEmpty() && !sourceSearching) onFindSources()
                            }
                        },
                    )
                }

                AnimatedVisibility(
                    visible = controlsVisible && !screenLocked,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(180)),
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 12.dp),
                ) {
                    SideRatioButton(
                        accent = accent.primary,
                        resizeMode = resizeMode,
                        onPick = {
                            resizeMode = it
                            markInteractive()
                        },
                    )
                }

                AnimatedVisibility(
                    visible = controlsVisible,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(180)),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 12.dp),
                ) {
                    SideLockButton(
                        locked = screenLocked,
                        accent = accent.primary,
                        onToggle = {
                            screenLocked = it
                            markInteractive()
                        },
                    )
                }

                if (showOsd && !screenLocked) {
                    PlaybackInfoOsd(
                        width = videoWidth,
                        height = videoHeight,
                        decoderText = decoderLabel(activeKernel, activeStrategy),
                        speed = speed,
                        positionMs = playPosition,
                        durationMs = playDuration,
                        bufferedMs = playBuffered,
                        sourceName = item.siteName,
                        accent = accent.primary,
                        onDismiss = { showOsd = false },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 16.dp, top = 64.dp),
                    )
                }

                if (waitingDetail) {
                    CircularProgressIndicator(
                        color = accent.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(26.dp),
                    )
                }

                // 自定义底部控制栏（淡入淡出）
                AnimatedVisibility(
                    visible = controlsVisible && !screenLocked,
                    enter = slideInVertically(tween(120)) { it } + fadeIn(tween(120)),
                    exit = slideOutVertically(tween(120)) { it } + fadeOut(tween(120)),
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    PlayerControlBar(
                        positionMs = if (tsActive) tsPositionMs.toInt() else playPosition,
                        durationMs = if (tsActive) tsDurationMs.toInt() else playDuration,
                        bufferedMs = if (tsActive) tsDurationMs.toInt() else playBuffered,
                        netSpeedBps = bitrateEstimate,
                        isFullscreen = true,
                        isPortraitVideo = isPortraitVideo,
                        forceLandscapeLock = forceLandscapeLock,
                        onToggleForceLandscape = { markInteractive(); toggleForceLandscape() },
                        onUserInteraction = { touchControls() },
                        isPlaying = playIsPlaying,
                        accent = accent.primary,
                        isLive = barLive,
                        timeshiftStartMs = if (tsActive) tsWindowStart else 0L,
                        speed = speed,
                        subtitlesOn = subtitles,
                        hasPrev = index > 0,
                        hasNext = index < episodes.lastIndex,
                        onSeek = {
                            markInteractive()
                            if (tsActive) seekTimeshift(it.toLong()) else player.seekTo(it.toLong())
                        },
                        onPlayPause = {
                            markInteractive()
                            if (player.isPlaying) player.pause() else player.play()
                        },
                        onSeekBack10 = {
                            markInteractive()
                            if (tsActive) {
                                seekTimeshift(tsPositionMs - 10000L)
                            } else {
                                player.seekTo((player.currentPosition - 10000L).coerceAtLeast(0L))
                            }
                        },
                        onSeekForward10 = {
                            markInteractive()
                            if (tsActive) {
                                seekTimeshift(tsPositionMs + 10000L)
                            } else {
                                val target = player.currentPosition + 10000L
                                if (playDuration > 0) {
                                    target.coerceAtMost(playDuration.toLong())
                                } else {
                                    target
                                }.let { player.seekTo(it) }
                            }
                        },
                        onPrev = { markInteractive(); if (index > 0) switchEpisodeIndex(index - 1) },
                        onNext = { markInteractive(); if (index < episodes.lastIndex) switchEpisodeIndex(index + 1) },
                        introSkipMs = introSkipMs,
                        outroSkipMs = outroSkipMs,
                        onSetIntroSkip = {
                            markInteractive()
                            val pos = player.currentPosition.coerceAtLeast(0L)
                            val limit = opEdLimitMs(playDuration.toLong())
                            when {
                                limit <= 0L -> Unit
                                pos < 1000L ->
                                    android.widget.Toast.makeText(context, "播放 1 秒后再设置片头", android.widget.Toast.LENGTH_SHORT).show()
                                pos > limit ->
                                    android.widget.Toast.makeText(
                                        context,
                                        "片头只能设在开头 ${formatSkipMillis(limit)} 内",
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                else -> {
                                    applyIntroSkip(pos)
                                    android.widget.Toast.makeText(
                                        context,
                                        "片头已设为 ${formatSkipMillis(pos)}",
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        },
                        onResetIntroSkip = {
                            markInteractive()
                            applyIntroSkip(SKIP_AUTO_MS)
                            android.widget.Toast.makeText(context, "片头已恢复自动", android.widget.Toast.LENGTH_SHORT).show()
                        },
                        onSetOutroSkip = {
                            markInteractive()
                            val remaining = playDuration.toLong() - player.currentPosition.coerceAtLeast(0L)
                            val limit = opEdLimitMs(playDuration.toLong())
                            when {
                                limit <= 0L -> Unit
                                remaining < 1000L ->
                                    android.widget.Toast.makeText(context, "请提前一点设置片尾", android.widget.Toast.LENGTH_SHORT).show()
                                remaining > limit ->
                                    android.widget.Toast.makeText(
                                        context,
                                        "片尾只能设在结尾 ${formatSkipMillis(limit)} 内",
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                else -> {
                                    applyOutroSkip(remaining)
                                    android.widget.Toast.makeText(
                                        context,
                                        "片尾已设为 ${formatSkipMillis(remaining)}",
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        },
                        onResetOutroSkip = {
                            markInteractive()
                            applyOutroSkip(SKIP_AUTO_MS)
                            android.widget.Toast.makeText(context, "片尾已恢复自动", android.widget.Toast.LENGTH_SHORT).show()
                        },
                        onToggleSubtitles = if (isLive) null else ({ markInteractive(); toggleSubtitles() }),
                        onOpenEpisodes = if (!isLive && episodes.isNotEmpty()) {
                            ({ markInteractive(); episodesOpen = true })
                        } else {
                            null
                        },
                        onToggleFullscreen = { markInteractive(); exitFullscreen() },
                        onOpenSettings = { markInteractive(); settingsOpen = true },
                        showWhenLocked = !screenLocked,
                        onStartTempSpeed = startTempSpeed,
                        onStopTempSpeed = stopTempSpeed,
                    )
                }
            }
        }

        // 竖屏详情页（视频 + 信息）。全屏时视频高度动画展开，信息被顶出屏幕
        Column(Modifier.fillMaxSize().zIndex(-1f)) {
            // ── 视频区域（竖屏/全屏共用的唯一播放器实例）────────
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(videoAreaHeight)
                    .background(
                        if (fullscreen) {
                            SolidColor(Color.Black)
                        } else {
                            Brush.verticalGradient(
                                listOf(
                                    item.artSeed.heroColor().copy(alpha = 0.18f),
                                    playerSkin.bg,
                                ),
                            )
                        },
                    ),
            ) {
                    VideoSurface(
                        player,
                        resizeMode = resizeMode,
                        onPlayerView = { playerViewRef = it },
                        onSubtitleView = { subtitleViewRef = it },
                    )

                    DanmakuOverlay(
                        player = player,
                        items = danmakuItems,
                        enabled = danmakuEnabled,
                        fontSizeSp = danmakuSize,
                        alpha = danmakuAlpha,
                        speed = danmakuSpeed,
                        modifier = Modifier.fillMaxSize(),
                    )

                    if (subtitleOffsetMs > 0) {
                        SubtitleOverlay(
                            cues = delayedCues,
                            fontSizeDp = subtitleSizeDp,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 44.dp),
                        )
                    }

                    if (waitingDetail) {
                        CircularProgressIndicator(
                            color = accent.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(26.dp),
                        )
                    }

                    // 轻点画面：切换播放状态；长按切换控制层显示
                    Box(
                        Modifier
                            .matchParentSize()
                            .pointerInput(screenLocked, settingsOpen, episodesOpen, sourcesOpen, fullscreen) {
                                detectTapGestures(
                                    onTap = {
                                        if ((!fullscreen || isPortraitVideo) && !screenLocked && !settingsOpen && !episodesOpen && !sourcesOpen) {
                                            // 竖屏小窗：轻点切换播放/暂停（核心诉求）
                                            if (!fullscreen && isPortraitVideo) {
                                                touchControls()
                                                if (player.isPlaying) player.pause() else player.play()
                                            } else {
                                                touchControls()
                                                controlsVisible = !controlsVisible
                                            }
                                        }
                                    },
                                    onLongPress = {
                                        if ((!fullscreen || isPortraitVideo) && !screenLocked && !settingsOpen && !episodesOpen && !sourcesOpen) {
                                            touchControls()
                                            controlsVisible = !controlsVisible
                                        }
                                    },
                                )
                            },
                    )

                    // ── 竖屏视频专用浮层：进度条 + 播放/全屏 ──
                    if (!fullscreen && isPortraitVideo && !isLive) {
                        val posMs = playPosition.toLong()
                        val durMs = playDuration.toLong()
                        val progressFrac = if (durMs > 0) (posMs.toFloat() / durMs).coerceIn(0f, 1f) else 0f
                        val buffFrac = if (durMs > 0) (playBuffered.toFloat() / durMs).coerceIn(0f, 1f) else 0f

                        // 顶部浮层：时间 + 细进度条（始终可见，视频上直接显示）
                        Row(
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent),
                                    ),
                                )
                                .padding(start = 10.dp, end = 10.dp, top = 28.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = formatTime(playPosition),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(1.5.dp))
                                    .background(Color.White.copy(alpha = 0.25f)),
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(buffFrac)
                                        .background(Color.White.copy(alpha = 0.35f)),
                                )
                                Box(
                                    Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(progressFrac)
                                        .background(accent.primary),
                                )
                            }
                            Text(
                                text = formatTime(playDuration),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }

                        // 左下：播放/暂停、右下：全屏（controlsVisible 时淡入，方便长按调出控制层）
                        AnimatedVisibility(
                            visible = controlsVisible,
                            enter = fadeIn(tween(180)),
                            exit = fadeOut(tween(180)),
                        ) {
                            Row(
                                Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(start = 12.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ControlCircularButton(
                                    icon = if (playIsPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDesc = if (playIsPlaying) "暂停" else "播放",
                                    onClick = {
                                        touchControls()
                                        if (player.isPlaying) player.pause() else player.play()
                                    },
                                    onLongClick = startTempSpeed,
                                )
                            }
                        }
                        AnimatedVisibility(
                            visible = controlsVisible,
                            enter = fadeIn(tween(180)),
                            exit = fadeOut(tween(180)),
                        ) {
                            Row(
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 12.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ControlCircularButton(
                                    icon = Icons.Rounded.Fullscreen,
                                    contentDesc = "全屏",
                                    onClick = { touchControls(); toggleFullscreen() },
                                )
                            }
                        }
                    }

                    if (showOsd && !screenLocked) {
                        PlaybackInfoOsd(
                            width = videoWidth,
                            height = videoHeight,
                            decoderText = decoderLabel(activeKernel, activeStrategy),
                            speed = speed,
                            positionMs = playPosition,
                            durationMs = playDuration,
                            bufferedMs = playBuffered,
                            sourceName = item.siteName,
                            accent = accent.primary,
                            onDismiss = { showOsd = false },
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 12.dp, top = 60.dp),
                        )
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = controlsVisible && (!fullscreen || isPortraitVideo),
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(180)),
                        modifier = Modifier.align(Alignment.TopStart),
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent),
                                    ),
                                )
                                .statusBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BackIconButton(
                                onBack = {
                                    // 竖屏视频全屏时，返回键先退回竖屏详情
                                    if (fullscreen && isPortraitVideo) exitFullscreen() else leavePlayer()
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = buildString {
                                        append(item.name)
                                        val episodeLabel = episodes.getOrNull(index)?.name
                                        if (!isLive && !episodeLabel.isNullOrBlank()) {
                                            append("  ")
                                            append(episodeLabel)
                                        }
                                    },
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (videoWidth > 0 && videoHeight > 0) {
                                    Text(
                                        text = "${videoWidth}×${videoHeight}",
                                        color = Color.White.copy(alpha = 0.55f),
                                        fontSize = 10.sp,
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            ControlCircularButton(
                                icon = Icons.Rounded.Settings,
                                contentDesc = "设置",
                                onClick = { touchControls(); settingsOpen = true },
                            )
                        }
                    }

                    // 自定义底部控制栏（淡入淡出）—— 竖屏小窗用视频区浮层，这里跳过
                    androidx.compose.animation.AnimatedVisibility(
                        visible = controlsVisible && (!fullscreen || isPortraitVideo) && !(isPortraitVideo && !fullscreen),
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(180)),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        PlayerControlBar(
                            positionMs = if (tsActive) tsPositionMs.toInt() else playPosition,
                            durationMs = if (tsActive) tsDurationMs.toInt() else playDuration,
                            bufferedMs = if (tsActive) tsDurationMs.toInt() else playBuffered,
                            netSpeedBps = 0L,
                            isPlaying = playIsPlaying,
                            accent = accent.primary,
                            isLive = barLive,
                            timeshiftStartMs = if (tsActive) tsWindowStart else 0L,
                            speed = speed,
                            subtitlesOn = subtitles,
                            hasPrev = index > 0,
                            hasNext = index < episodes.lastIndex,
                            onUserInteraction = { touchControls() },
                            onSeek = {
                                touchControls()
                                if (tsActive) seekTimeshift(it.toLong()) else player.seekTo(it.toLong())
                            },
                            onPlayPause = {
                                touchControls()
                                if (player.isPlaying) player.pause() else player.play()
                            },
                            onSeekBack10 = {
                                if (tsActive) {
                                    seekTimeshift(tsPositionMs - 10000L)
                                } else {
                                    player.seekTo((player.currentPosition - 10000L).coerceAtLeast(0L))
                                }
                            },
                            onSeekForward10 = {
                                if (tsActive) {
                                    seekTimeshift(tsPositionMs + 10000L)
                                } else {
                                    val target = player.currentPosition + 10000L
                                    if (playDuration > 0) {
                                        target.coerceAtMost(playDuration.toLong())
                                    } else {
                                        target
                                    }.let { player.seekTo(it) }
                                }
                            },
                            onPrev = { if (index > 0) switchEpisodeIndex(index - 1) },
                            onNext = { if (index < episodes.lastIndex) switchEpisodeIndex(index + 1) },
                            onToggleSubtitles = if (isLive) null else ({ toggleSubtitles() }),
                            onOpenEpisodes = if (!isLive && episodes.isNotEmpty()) {
                                ({ touchControls(); episodesOpen = true })
                            } else {
                                null
                            },
                            onToggleFullscreen = { toggleFullscreen() },
                            showExitIcon = fullscreen,
                            onOpenSettings = { touchControls(); settingsOpen = true },
                            showSettings = false,
                            onStartTempSpeed = startTempSpeed,
                            onStopTempSpeed = stopTempSpeed,
                        )
                    }
                }

                // ── 竖屏小窗：视频下方黑色圆角选集条 ──
                if (!fullscreen && isPortraitVideo && !isLive && episodes.isNotEmpty()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.Black.copy(alpha = 0.82f))
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() },
                            ) {
                                touchControls()
                                episodesOpen = true
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = buildString {
                                    append("选集")
                                    item.remarks?.takeIf { it.isNotBlank() && it.length <= 8 }?.let {
                                        append(" · ").append(it)
                                    }
                                    if (episodes.isNotEmpty()) {
                                        append(" · 全").append(episodes.size).append("集")
                                    }
                                },
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ExpandLess,
                            contentDescription = "选集",
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // ── 下方：信息卡 + 操作 + 剧集 ───────────────────────
                PlayerDetailColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    playerSkin = playerSkin,
                    item = item,
                    detail = detail,
                    isFavorite = isFavorite,
                    accent = accent,
                    isLive = isLive,
                    episodes = episodes,
                    groups = groups,
                    groupIndex = groupIndex,
                    index = index,
                    episodesDescending = episodesDescending,
                    danmakuEnabled = danmakuEnabled,
                    sourceCandidates = sourceCandidates,
                    sourceSearching = sourceSearching,
                    sessionPositions = sessionPositions,
                    resumeSnapshot = resumeSnapshot,
                    startPositionMs = startPositionMs,
                    playPosition = playPosition,
                    playDuration = playDuration,
                    resumeDismissed = resumeDismissed,
                    currentEpisode = currentEpisode,
                    player = player,
                    onToggleFavorite = onToggleFavorite,
                    onFindSources = onFindSources,
                    onSwitchSource = onSwitchSource,
                    jumpToGroup = { jumpToGroup(it) },
                    playEpisode = { ep, pos -> playEpisode(ep, pos) },
                    onShowSynopsis = { showSynopsis = true },
                    onDismissResume = { resumeDismissed = true },
                    onResumeEpisode = { i, ms -> pendingStartMs = ms; switchEpisodeIndex(i) },
                    onToggleDanmaku = {
                        val turningOn = !danmakuEnabled
                        danmakuEnabled = turningOn
                        danmakuPrefs.edit().putBoolean("enabled", danmakuEnabled).apply()
                        if (turningOn && danmakuItems.isEmpty()) {
                            val msg = if (danmakuUrl.isNullOrBlank()) {
                                "当前源没有提供弹幕地址"
                            } else {
                                "弹幕地址没有返回数据，该集可能无弹幕"
                            }
                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    },
                    onOpenCast = { castOpen = true },
                    onOpenSettings = { settingsOpen = true },
                    onToggleOrder = { episodesDescending = !episodesDescending },
                    onSelectEpisode = { idx -> resumeDismissed = true; switchEpisodeIndex(idx) },
                )

                if (castOpen) {
                    CastDialog(
                        devices = castDevices,
                        scanning = castScanning,
                        onDismiss = { castOpen = false },
                        onRefresh = {
                            scope.launch {
                                castScanning = true
                                castDevices = emptyList()
                                castDevices = DlnaCast.discover(context)
                                castScanning = false
                            }
                        },
                        onSelect = { device ->
                            val url = activeSource?.url.orEmpty()
                            if (url.isBlank() || url.contains("127.0.0.1") || url.contains("localhost")) {
                                android.widget.Toast.makeText(
                                    context,
                                    "当前是本地代理地址，无法投屏",
                                    android.widget.Toast.LENGTH_LONG,
                                ).show()
                            } else {
                                scope.launch {
                                    val message = DlnaCast.play(device, url, item.name)
                                    android.widget.Toast.makeText(
                                        context,
                                        message,
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                    castOpen = false
                                }
                            }
                        },
                    )
                }
            }

        // 详情面板：与设置面板同样的弹出方式，但只在播放器下方区域展开
        AnimatedVisibility(
            visible = showSynopsis,
            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 3 },
            exit = fadeOut(tween(160)) + slideOutVertically(tween(200)) { it / 3 },
        ) {
            PlaybackDetailSheet(
                modifier = Modifier.padding(top = videoAreaHeight),
                item = item,
                detail = detail,
                episodeCount = episodes.size,
                playUrl = playPageUrl,
                accent = accent.primary,
                onDismiss = { showSynopsis = false },
            )
        }

        if (settingsMounted) {
            AnimatedVisibility(
                visible = settingsOpen,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(260)),
            ) {
                PlaybackSettingsSheet(
                    visible = settingsOpen,
                    // 竖屏详情播放页改为底部弹层；横屏全屏保持右侧抽屉
                    bottomSheet = !fullscreen,
                    accent = accent.primary,
                    speed = speed,
                    autoNext = autoNext,
                    autoPreload = autoPreload,
                    subtitles = subtitles,
                    audioCount = audioGroups.size,
                    subtitleTrackLabel = subtitleTrackLabel(),
                    externalSubtitleLabel = if (externalSubtitle != null) {
                        externalSubtitleName.ifBlank { "已加载" }
                    } else {
                        "未选择"
                    },
                    resizeMode = resizeMode,
                    kernelPref = kernelPref,
                    strategyPref = strategyPref,
                    subtitleOffsetMs = subtitleOffsetMs,
                    subtitleSizeDp = subtitleSizeDp,
                    screenLocked = screenLocked,
                    sleepTimerMin = sleepTimerMin,
                    isLive = isLive,
                    showOsd = showOsd,
                    danmakuEnabled = danmakuEnabled,
                    danmakuSize = danmakuSize,
                    danmakuAlpha = danmakuAlpha,
                    danmakuSpeed = danmakuSpeed,
                    onSpeed = {
                        speed = it
                        applySpeed()
                    },
                    onAutoNext = { autoNext = !autoNext },
                    onAutoPreload = { autoPreload = !autoPreload },
                    onSubtitles = { toggleSubtitles() },
                    onSubtitleTrack = { cycleSubtitle() },
                    onPickSubtitle = {
                        runCatching {
                            subtitlePicker.launch(arrayOf("text/*", "application/x-subrip", "*/*"))
                        }
                    },
                    onAudio = { cycleAudio() },
                    onResize = { resizeMode = it },
                    onKernel = { selected ->
                        // 手动切换视为新的解码尝试，清掉之前的自动降级记录
                        decodeAttempts.clear()
                        val currentlyActive = activeKernel to activeStrategy
                        val nextStrategy = if (selected == "MEDIA_PLAYER") "AUTO" else strategyPref
                        pendingDecoderResumeMs = if ((selected to nextStrategy) != currentlyActive) {
                            player.currentPosition.coerceAtLeast(0L)
                        } else {
                            0L
                        }
                        // 用户显式选择优先于自动降级
                        autoStrategy = null
                        kernelPref = selected
                    },
                    onStrategy = { selected ->
                        decodeAttempts.clear()
                        val currentlyActive = activeKernel to activeStrategy
                        pendingDecoderResumeMs = if ((kernelPref to selected) != currentlyActive) {
                            player.currentPosition.coerceAtLeast(0L)
                        } else {
                            0L
                        }
                        autoStrategy = null
                        strategyPref = selected
                    },
                    onSubtitleOffset = { subtitleOffsetMs = it },
                    onSubtitleSize = { subtitleSizeDp = it },
                    onScreenLock = { screenLocked = it },
                    onSleepTimer = { sleepTimerMin = it },
                    onPip = { context.findActivity()?.enterPipSafely() },
                    onRetry = {
                        // 手动重试：清空自动换线/换源记录，从当前集重新开始
                        onResetAutoFailover()
                        triedGroups.clear()
                        failoverHint = null
                        autoSourceRequested = false
                        error = null
                        errorReported = false
                        retryCount = 0
                        currentEpisode?.let { playEpisode(it, 0L) }
                    },
                    onFullscreen = { toggleFullscreen() },
                    onToggleOsd = { showOsd = !showOsd },
                    onToggleDanmaku = {
                        val turningOn = !danmakuEnabled
                        danmakuEnabled = turningOn
                        danmakuPrefs.edit().putBoolean("enabled", danmakuEnabled).apply()
                        if (turningOn && danmakuItems.isEmpty()) {
                            val msg = if (danmakuUrl.isNullOrBlank()) {
                                "当前源没有提供弹幕地址"
                            } else {
                                "弹幕地址没有返回数据，该集可能无弹幕"
                            }
                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDanmakuSize = {
                        danmakuSize = it
                        danmakuPrefs.edit().putFloat("size", it).apply()
                    },
                    onDanmakuAlpha = {
                        danmakuAlpha = it
                        danmakuPrefs.edit().putFloat("alpha", it).apply()
                    },
                    onDanmakuSpeed = {
                        danmakuSpeed = it
                        danmakuPrefs.edit().putFloat("speed", it).apply()
                    },
                    onDismiss = { settingsOpen = false },
                )
            }
        }

        // 横屏选集抽屉
        if (episodesOpen) {
            EpisodeDrawer(
                episodes = episodes,
                currentIndex = index,
                accent = accent.primary,
                onSelect = {
                    switchEpisodeIndex(it)
                    episodesOpen = false
                },
                onDismiss = { episodesOpen = false },
            )
        }

        // 自动换线/换源轻提示：顶部胶囊，只提示不打断
        AnimatedVisibility(
            visible = failoverHint != null,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 72.dp),
        ) {
            Text(
                text = failoverHint.orEmpty(),
                color = playerSkin.text,
                fontSize = 13.sp,
                maxLines = 2,
                modifier = Modifier
                    .background(playerSkin.overlaySurface, RoundedCornerShape(50))
                    .border(1.dp, playerSkin.line, RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        // 播放错误覆盖层：只有自动重试、换线、换源都失败后才出现
        error?.let { message ->
            PlaybackErrorOverlay(
                message = message,
                accent = accent.primary,
                onRetry = {
                    onResetAutoFailover()
                    triedGroups.clear()
                    failoverHint = null
                    autoSourceRequested = false
                    error = null
                    errorReported = false
                    retryCount = 0
                    decodeAttempts.clear()
                    currentEpisode?.let { playEpisode(it, 0L) }
                },
                onSwitchSource = if (!isLive) {
                    {
                        sourcesOpen = true
                        onFindSources()
                    }
                } else {
                    null
                },
                onDismiss = { error = null },
            )
        }

        // 详情加载失败：自动换源全部失败或已关闭自动换源时才提示
        if (error == null && (autoSourceExhausted || !autoSwitchEnabled) && !dismissedPageError) {
            pageError?.let { message ->
                if (episodes.isEmpty()) {
                    PlaybackErrorOverlay(
                        message = message,
                        accent = accent.primary,
                        onRetry = {
                            dismissedPageError = true
                            onResetAutoFailover()
                            onRetryDetail()
                        },
                        onSwitchSource = {
                            sourcesOpen = true
                            onFindSources()
                        },
                        onDismiss = { dismissedPageError = true },
                    )
                }
            }
        }

        // 详情已加载却没有可播放剧集：自动换源也失败或已关闭时才提示
        if (error == null && (autoSourceExhausted || !autoSwitchEnabled) && pageError == null && !isLive &&
            detail != null && episodes.isEmpty() && !sourcesOpen && !dismissedEmptySource
        ) {
            PlaybackErrorOverlay(
                message = "这个片源没有可播放的剧集，可以点「换源」换一个片源",
                accent = accent.primary,
                onRetry = {
                    dismissedEmptySource = true
                    onResetAutoFailover()
                    onRetryDetail()
                },
                onSwitchSource = {
                    sourcesOpen = true
                    onFindSources()
                },
                onDismiss = { dismissedEmptySource = true },
            )
        }

        // 换源抽屉（全屏/竖屏都可打开），放在最后保证盖在错误层之上
        if (sourcesOpen) {
            SourceDrawer(
                sources = sourceCandidates,
                searching = sourceSearching,
                accent = accent.primary,
                onSelect = { cand ->
                    sourcesOpen = false
                    onSwitchSource(cand, currentEpisode?.name, index, player.currentPosition.coerceAtLeast(0L))
                },
                onRefresh = onFindSources,
                onDismiss = { sourcesOpen = false },
            )
        }
    }
    }
}

@Composable
private fun VideoSurface(
    player: ExoPlayer,
    resizeMode: Int = RESIZE_MODE_FIT,
    onPlayerView: (PlayerView) -> Unit = {},
    onSubtitleView: (androidx.media3.ui.SubtitleView) -> Unit = {},
) {
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                this.player = player
                useController = false  // 我们自己写控制栏
                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                // 不再抢焦点：否则遥控器方向键全被 PlayerView 吃掉，Compose 控制栏收不到按键
                isFocusable = false
                isFocusableInTouchMode = false
                setResizeMode(resizeMode)
                onPlayerView(this)
                subtitleView?.let { onSubtitleView(it) }
            }
        },
        update = { view ->
            view.player = player
            view.setResizeMode(resizeMode)
        },
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun BackIconButton(onBack: () -> Unit, focusRequester: FocusRequester? = null) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier
            .size(36.dp)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .scale(if (focused) 1.08f else 1f)
            .clip(shape)
            .background(if (focused) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.12f))
            .then(
                if (focused) Modifier.border(1.5.dp, Color.White.copy(alpha = 0.9f), shape) else Modifier,
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onBack),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.ArrowBackIosNew,
            contentDescription = "返回",
            tint = Color.White,
            modifier = Modifier.size(16.dp),
        )
    }
}

/** 毫秒 → "H:MM:SS" 或 "M:SS" */
private fun formatTime(ms: Int): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%d:%02d", m, s)
}

/** 时移回看用真实时钟显示（HH:mm:ss）。 */
private fun formatClock(epochMs: Long): String =
    java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
        .format(java.util.Date(epochMs))

/** 取 SAF 选中文件的显示名，失败时返回空串。 */
private fun querySubtitleName(context: Context, uri: Uri): String = runCatching {
    context.contentResolver
        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0) cursor.getString(index) else null
        }
}.getOrNull().orEmpty()

/** 按文件名后缀推断外挂字幕 MIME。 */
private fun subtitleMimeType(uri: Uri, name: String): String {
    val lower = name.lowercase().ifBlank { uri.toString().lowercase() }
    return when {
        lower.endsWith(".ass") || lower.endsWith(".ssa") -> MimeTypes.TEXT_SSA
        lower.endsWith(".vtt") -> MimeTypes.TEXT_VTT
        lower.endsWith(".ttml") || lower.endsWith(".dfxp") -> MimeTypes.APPLICATION_TTML
        lower.endsWith(".sub") -> MimeTypes.APPLICATION_SUBRIP
        else -> MimeTypes.APPLICATION_SUBRIP
    }
}

// 画面比例选项（侧边按钮与设置面板共用）
private val ResizeOptions = listOf(
    RESIZE_MODE_FIT to "默认",
    RESIZE_MODE_FIXED_WIDTH to "16:9",
    RESIZE_MODE_FIXED_HEIGHT to "4:3",
    RESIZE_MODE_FILL to "填充",
    RESIZE_MODE_ZOOM to "裁剪",
)

// 片头/片尾取值：<0 自动跟随片源片段，0 不跳过，>0 固定毫秒
private const val SKIP_AUTO_MS = -1L

/** 与 FongMi 一致的可设置范围：短片 3 分钟、30 分钟内 6 分钟、其余 10 分钟。 */
private fun opEdLimitMs(durationMs: Long): Long = when {
    durationMs <= 0L -> 0L
    durationMs < 15 * 60_000L -> 3 * 60_000L
    durationMs < 30 * 60_000L -> 6 * 60_000L
    else -> 10 * 60_000L
}

/** 读取按剧记忆的片头/片尾；旧版按秒存储的值一次性迁移为毫秒。 */
private fun readSkipMs(
    prefs: android.content.SharedPreferences,
    kind: String,
    key: String,
): Long {
    if (prefs.contains("${kind}Ms:$key")) return prefs.getLong("${kind}Ms:$key", SKIP_AUTO_MS)
    val legacy = prefs.getInt("$kind:$key", -1)
    val value = if (legacy > 0) legacy * 1000L else SKIP_AUTO_MS
    prefs.edit().putLong("${kind}Ms:$key", value).apply()
    return value
}

/** 毫秒 → `1:30` / `45s`。 */
private fun formatSkipMillis(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val m = total / 60
    val s = total % 60
    return if (m > 0) "$m:${s.toString().padStart(2, '0')}" else "${s}s"
}

private fun formatBitrate(bps: Long): String {
    if (bps <= 0L) return ""
    return if (bps >= 1_000_000L) {
        String.format(java.util.Locale.US, "%.1f Mb/s", bps / 1_000_000.0)
    } else {
        "${bps / 1000} KB/s"
    }
}

/** 横屏顶部：返回 + 片名 + 倍速/分辨率/集数 + 快捷入口。 */
@Composable
private fun LandscapeTopBar(
    title: String,
    resolution: String?,
    episodeLabel: String?,
    speed: Float,
    isFavorite: Boolean,
    isLive: Boolean,
    accent: Color,
    backFocusRequester: FocusRequester,
    onBack: () -> Unit,
    onPip: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenSources: (() -> Unit)? = null,
) {
    // 顶部栏右侧：当前时间 + 电量（仅全屏使用）
    val context = LocalContext.current
    var batteryPct by remember { mutableIntStateOf(-1) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    var clock by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            clock = formatter.format(Date())
            delay(15_000)
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.62f), Color.Transparent),
                ),
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BackIconButton(onBack = onBack, focusRequester = backFocusRequester)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (speed != 1f) {
                    Spacer(Modifier.width(6.dp))
                    SpeedBadge(speed, accent)
                }
                if (episodeLabel != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = episodeLabel,
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
            }
            if (resolution != null && resolution.isNotBlank()) {
                Text(
                    text = resolution,
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 10.sp,
                )
            }
        }
        if (onOpenSources != null) {
            ControlCircularButton(
                icon = Icons.Rounded.SwapHoriz,
                contentDesc = "换源",
                onClick = onOpenSources,
            )
            Spacer(Modifier.width(8.dp))
        }
        if (!isLive) {
            ControlCircularButton(
                icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDesc = if (isFavorite) "取消收藏" else "收藏",
                onClick = onToggleFavorite,
                tint = if (isFavorite) accent else Color.White,
            )
            Spacer(Modifier.width(8.dp))
        }
        // 右上角状态：电量图标 → 时间，横向一行
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BatteryStatusIcon(level = batteryPct)
            if (clock.isNotBlank()) {
                Text(
                    text = clock,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        ControlCircularButton(
            icon = Icons.Rounded.PictureInPictureAlt,
            contentDesc = "画中画",
            onClick = onPip,
        )
    }
}

/** 顶栏电量图标：按电量填充，低电量变红；未知电量只画外框。 */
@Composable
private fun BatteryStatusIcon(level: Int) {
    val known = level in 0..100
    val color = when {
        !known -> Color.White.copy(alpha = 0.65f)
        level <= 20 -> Color(0xFFF87171)
        else -> Color.White
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(17.dp)
                .height(9.dp)
                .border(1.dp, color.copy(alpha = 0.85f), RoundedCornerShape(2.dp))
                .padding(1.5.dp),
        ) {
            if (level > 0) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(level.coerceAtMost(100) / 100f)
                        .background(color, RoundedCornerShape(1.dp)),
                )
            }
        }
        Box(
            Modifier
                .width(2.dp)
                .height(4.dp)
                .background(
                    color.copy(alpha = 0.85f),
                    RoundedCornerShape(topEnd = 1.dp, bottomEnd = 1.dp),
                ),
        )
    }
}

@Composable
private fun SpeedBadge(speed: Float, accent: Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.22f))
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = formatSpeed(speed),
            color = accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** 左边缘：画面比例。 */
@Composable
private fun SideRatioButton(
    accent: Color,
    resizeMode: Int,
    onPick: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        ControlCircularButton(
            icon = Icons.Rounded.AspectRatio,
            contentDesc = "画面比例",
            onClick = { expanded = true },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = Color(0xF21E1712),
        ) {
            ResizeOptions.forEach { (mode, label) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = label,
                            color = if (mode == resizeMode) accent else BlinkTheme.colors.text,
                            fontSize = 12.sp,
                        )
                    },
                    onClick = {
                        expanded = false
                        onPick(mode)
                    },
                )
            }
        }
    }
}

/** 右边缘：锁定。 */
@Composable
private fun SideLockButton(
    locked: Boolean,
    accent: Color,
    onToggle: (Boolean) -> Unit,
) {
    ControlCircularButton(
        icon = if (locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
        contentDesc = if (locked) "解锁" else "锁定",
        onClick = { onToggle(!locked) },
        tint = if (locked) accent else Color.White,
    )
}

/** 横屏选集抽屉：右侧面板 + 遮罩。 */
@Composable
private fun EpisodeDrawer(
    episodes: List<Episode>,
    currentIndex: Int,
    accent: Color,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val skin = LocalPlayerSkin.current
    val scrimInteraction = remember { MutableInteractionSource() }
    val panelInteraction = remember { MutableInteractionSource() }
    // 正序/倒序展示 + 打开时自动定位当前集
    var descending by remember { mutableStateOf(false) }
    val displayOrder = remember(episodes, descending) {
        if (descending) episodes.indices.reversed().toList() else episodes.indices.toList()
    }
    val gridState = rememberLazyGridState()
    LaunchedEffect(currentIndex, descending) {
        val pos = displayOrder.indexOf(currentIndex)
        if (pos >= 0) gridState.scrollToItem(pos)
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val panelWidth = (maxWidth * 0.42f).coerceAtMost(380.dp)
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
                    .background(skin.overlaySurface)
                    .clickable(interactionSource = panelInteraction, indication = null) {}
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "选集 · 共 ${episodes.size} 集",
                        color = skin.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(accent.copy(alpha = 0.16f))
                            .clickable { descending = !descending }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = if (descending) "倒序" else "正序",
                            color = accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    ControlCircularButton(
                        icon = Icons.Rounded.Close,
                        contentDesc = "关闭",
                        onClick = onDismiss,
                        useSkin = true,
                    )
                }
                Spacer(Modifier.height(12.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    state = gridState,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    gridItemsIndexed(displayOrder) { _, realIdx ->
                        val ep = episodes[realIdx]
                        val selected = realIdx == currentIndex
                        val shape = RoundedCornerShape(10.dp)
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(
                                    if (selected) {
                                        accent.copy(alpha = 0.18f)
                                    } else {
                                        skin.surfaceAlt
                                    },
                                )
                                .then(
                                    if (selected) {
                                        Modifier.border(1.2.dp, accent.copy(alpha = 0.8f), shape)
                                    } else {
                                        Modifier.border(1.dp, skin.line, shape)
                                    },
                                )
                                .clickable { onSelect(realIdx) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = ep.name,
                                color = if (selected) accent else skin.text,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 换源抽屉：全屏/竖屏都可用，列出当前片源的候选替身。 */
@Composable
private fun SourceDrawer(
    sources: List<MediaItem>,
    searching: Boolean,
    accent: Color,
    onSelect: (MediaItem) -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    val skin = LocalPlayerSkin.current
    val scrimInteraction = remember { MutableInteractionSource() }
    val panelInteraction = remember { MutableInteractionSource() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val panelWidth = (maxWidth * 0.42f).coerceAtMost(380.dp)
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
                    .background(skin.overlaySurface)
                    .clickable(interactionSource = panelInteraction, indication = null) {}
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "换源",
                        color = skin.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    ControlCircularButton(
                        icon = Icons.Rounded.Close,
                        contentDesc = "关闭",
                        onClick = onDismiss,
                        useSkin = true,
                    )
                }
                Spacer(Modifier.height(12.dp))
                when {
                    searching -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            color = accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("搜索可用源中…", color = skin.muted, fontSize = 13.sp)
                    }
                    sources.isEmpty() -> Column {
                        Text("暂时没有找到其他可用源", color = skin.muted, fontSize = 13.sp)
                        Spacer(Modifier.height(10.dp))
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent.copy(alpha = 0.18f))
                                .clickable(onClick = onRefresh)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "重新搜索",
                                color = accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    else -> LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(sources, key = { _, c -> "${c.siteKey}-${c.id}" }) { _, cand ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(skin.surfaceAlt)
                                    .clickable { onSelect(cand) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = cand.siteName.take(1).ifBlank { "源" },
                                        color = accent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = cand.name,
                                        color = skin.text,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(text = cand.siteName, color = skin.muted, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 延迟字幕覆盖层：内置 SubtitleView 不支持偏移，这里按延迟后的 cues 渲染文字。 */
@Composable
private fun SubtitleOverlay(
    cues: List<Cue>,
    fontSizeDp: Float,
    modifier: Modifier = Modifier,
) {
    val text = remember(cues) {
        cues.mapNotNull { it.text?.toString()?.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }
    if (text.isBlank()) return
    Text(
        text = text,
        color = Color.White,
        fontSize = fontSizeDp.sp,
        lineHeight = (fontSizeDp * 1.25f).sp,
        textAlign = TextAlign.Center,
        style = TextStyle(
            shadow = Shadow(color = Color.Black, offset = Offset(1f, 1f), blurRadius = 4f),
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
    )
}

/** 播放/详情错误覆盖层。 */
@Composable
private fun PlaybackErrorOverlay(
    message: String,
    accent: Color,
    onRetry: () -> Unit,
    onSwitchSource: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val skin = LocalPlayerSkin.current
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(skin.overlaySurface)
                .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {}
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(30.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "播放出错了",
                color = skin.text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                color = skin.muted,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ErrorAction(label = "重试", accent = accent, onClick = onRetry)
                val switch = onSwitchSource
                if (switch != null) {
                    ErrorAction(label = "换源", accent = accent, primary = true, onClick = switch)
                }
            }
        }
    }
}

@Composable
private fun ErrorAction(
    label: String,
    accent: Color,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    val skin = LocalPlayerSkin.current
    Box(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (primary) accent else skin.surfaceAlt)
            .border(1.dp, accent.copy(alpha = if (primary) 0.9f else 0.35f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp),
    ) {
        Text(
            text = label,
            color = if (primary) skin.onAccent else skin.text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

/** 覆盖在视频上的控制栏：时间在进度条上面，按钮在进度条左下角。 */
@Composable
private fun PlayerControlBar(
    positionMs: Int,
    durationMs: Int,
    bufferedMs: Int,
    isPlaying: Boolean,
    accent: Color,
    isLive: Boolean,
    /** 时移回看时传窗口起点 epoch，进度条与气泡显示真实时钟而不是相对时长。 */
    timeshiftStartMs: Long = 0L,
    speed: Float = 1f,
    subtitlesOn: Boolean = true,
    hasPrev: Boolean = true,
    hasNext: Boolean = true,
    netSpeedBps: Long = 0L,
    isFullscreen: Boolean = false,
    isPortraitVideo: Boolean = false,
    forceLandscapeLock: Boolean = false,
    onToggleForceLandscape: () -> Unit = {},
    showExitIcon: Boolean = false,
    onUserInteraction: () -> Unit = {},
    onSeek: (Int) -> Unit,
    onPlayPause: () -> Unit,
    onSeekBack10: () -> Unit,
    onSeekForward10: () -> Unit,
    onPrev: () -> Unit = {},
    onNext: () -> Unit = {},
    introSkipMs: Long = SKIP_AUTO_MS,
    outroSkipMs: Long = SKIP_AUTO_MS,
    onSetIntroSkip: () -> Unit = {},
    onResetIntroSkip: () -> Unit = {},
    onSetOutroSkip: () -> Unit = {},
    onResetOutroSkip: () -> Unit = {},
    onToggleSubtitles: (() -> Unit)? = null,
    onOpenEpisodes: (() -> Unit)? = null,
    onToggleFullscreen: (() -> Unit)? = null,
    onOpenSettings: () -> Unit,
    showSettings: Boolean = true,
    showWhenLocked: Boolean = true,
    onStartTempSpeed: () -> Unit = {},
    onStopTempSpeed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (!showWhenLocked) return
    // 全屏使用 AVBox 风格：时间合并显示，进度条独占一行，传输键在下一行
    if (isFullscreen) {
        FullscreenControlBar(
            positionMs = positionMs,
            durationMs = durationMs,
            bufferedMs = bufferedMs,
            netSpeedBps = netSpeedBps,
            isPlaying = isPlaying,
            accent = accent,
            isLive = isLive,
            isPortraitVideo = isPortraitVideo,
            forceLandscapeLock = forceLandscapeLock,
            onToggleForceLandscape = onToggleForceLandscape,
            timeshiftStartMs = timeshiftStartMs,
            hasPrev = hasPrev,
            hasNext = hasNext,
            onUserInteraction = onUserInteraction,
            onSeek = onSeek,
            onPlayPause = onPlayPause,
            onSeekBack10 = onSeekBack10,
            onSeekForward10 = onSeekForward10,
            onPrev = onPrev,
            onNext = onNext,
            introSkipMs = introSkipMs,
            outroSkipMs = outroSkipMs,
            onSetIntroSkip = onSetIntroSkip,
            onResetIntroSkip = onResetIntroSkip,
            onSetOutroSkip = onSetOutroSkip,
            onResetOutroSkip = onResetOutroSkip,
            onOpenEpisodes = onOpenEpisodes,
            onToggleFullscreen = onToggleFullscreen,
            onOpenSettings = onOpenSettings,
            onStartTempSpeed = onStartTempSpeed,
            onStopTempSpeed = onStopTempSpeed,
            modifier = modifier,
        )
        return
    }
    // 拖动进度时的手指位置（-1 表示没在拖）
    var scrubFraction by remember { mutableFloatStateOf(-1f) }
    Box(
        modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)),
                ),
            )
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 播放/暂停（支持长按临时加速）
            ControlCircularButton(
                icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDesc = if (isPlaying) "暂停（长按临时加速）" else "播放",
                onClick = onPlayPause,
                onLongClick = onStartTempSpeed,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = when {
                    isLive -> "LIVE"
                    timeshiftStartMs > 0L -> formatClock(timeshiftStartMs + positionMs)
                    else -> formatTime(positionMs)
                },
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.width(10.dp))

            // 进度条与时间同一行，贴近屏幕底部（参考 AVBox / TVBox 的布局）
            Box(Modifier.weight(1f)) {
            // 进度条：轨道 + 缓冲 + 已播 + 拖动预览
            if (durationMs > 0) {
                val fraction = (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
                val animated by animateFloatAsState(fraction, label = "scrub")
                val shown = if (scrubFraction >= 0f) scrubFraction else animated
                val bufferedFraction = (bufferedMs.toFloat() / durationMs).coerceIn(0f, 1f)
                // 拖动时轨道加粗、拇指放大，手感更明显
                val scrubbing = scrubFraction >= 0f
                val trackHeight by animateDpAsState(
                    targetValue = if (scrubbing) 5.dp else 3.dp,
                    animationSpec = tween(120),
                    label = "trackHeight",
                )
                val thumbSize by animateDpAsState(
                    targetValue = if (scrubbing) 14.dp else 10.dp,
                    animationSpec = tween(120),
                    label = "thumbSize",
                )

                BoxWithConstraints(
                    Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                        .pointerInput(durationMs, isLive) {
                            if (durationMs <= 0) return@pointerInput
                            var touchWidth = 1f
                            detectDragGestures(
                                onDragStart = { offset ->
                                    onUserInteraction()
                                    touchWidth = size.width.toFloat().coerceAtLeast(1f)
                                    scrubFraction = (offset.x / touchWidth).coerceIn(0f, 1f)
                                },
                                onDrag = { change, _ ->
                                    onUserInteraction()
                                    scrubFraction = (change.position.x / touchWidth).coerceIn(0f, 1f)
                                    change.consume()
                                },
                                onDragEnd = {
                                    if (scrubFraction >= 0f) {
                                        onSeek((scrubFraction * durationMs).toInt())
                                    }
                                    scrubFraction = -1f
                                },
                                onDragCancel = { scrubFraction = -1f },
                            )
                        }
                        .pointerInput(durationMs, isLive) {
                            if (durationMs <= 0) return@pointerInput
                            detectTapGestures { offset ->
                                onUserInteraction()
                                val ratio = (offset.x / size.width).coerceIn(0f, 1f)
                                onSeek((ratio * durationMs).toInt())
                            }
                        },
                ) {
                    val barWidth = maxWidth
                    Box(
                        Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxWidth()
                            .height(trackHeight)
                            .background(Color.White.copy(alpha = 0.24f), RoundedCornerShape(4.dp)),
                    )
                    if (bufferedFraction > 0f) {
                        Box(
                            Modifier
                                .align(Alignment.CenterStart)
                                .fillMaxWidth(bufferedFraction)
                                .height(trackHeight)
                                .background(Color.White.copy(alpha = 0.35f), RoundedCornerShape(4.dp)),
                        )
                    }
                    Box(
                        Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxWidth(shown)
                            .height(trackHeight)
                            .background(accent, RoundedCornerShape(4.dp)),
                    )
                    Box(
                        Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = (barWidth * shown - thumbSize / 2).coerceAtLeast(0.dp))
                            .size(thumbSize)
                            .background(Color.White, CircleShape),
                    )
                    if (scrubFraction >= 0f) {
                        val bubbleWidth = if (timeshiftStartMs > 0L) 66.dp else 54.dp
                        val bubbleX = (barWidth * scrubFraction - bubbleWidth / 2)
                            .coerceIn(0.dp, (barWidth - bubbleWidth).coerceAtLeast(0.dp))
                        Box(
                            Modifier
                                .align(Alignment.TopStart)
                                .offset(x = bubbleX, y = (-30).dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            val previewMs = (scrubFraction * durationMs).toInt()
                            Text(
                                text = if (timeshiftStartMs > 0L) {
                                    formatClock(timeshiftStartMs + previewMs)
                                } else {
                                    formatTime(previewMs)
                                },
                                color = Color.Black,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            } else if (isLive) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.28f), RoundedCornerShape(2.dp)),
                )
            }
            }

            Spacer(Modifier.width(10.dp))
            if (durationMs > 0) {
                Text(
                    text = formatTime(durationMs),
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            Spacer(Modifier.width(4.dp))

            // 非全屏也能快捷切换字幕 / 选集
            if (onToggleSubtitles != null) {
                ControlCircularButton(
                    icon = if (subtitlesOn) Icons.Rounded.Subtitles else Icons.Rounded.Subtitles,
                    contentDesc = if (subtitlesOn) "关闭字幕" else "开启字幕",
                    onClick = { onUserInteraction(); onToggleSubtitles() },
                    tint = if (subtitlesOn) Color.White else Color.White.copy(alpha = 0.5f),
                )
                Spacer(Modifier.width(6.dp))
            }
            onOpenEpisodes?.let { open ->
                ControlCircularButton(
                    icon = Icons.Rounded.PlaylistPlay,
                    contentDesc = "选集",
                    onClick = open,
                )
                Spacer(Modifier.width(6.dp))
            }

            onToggleFullscreen?.let { toggle ->
                ControlCircularButton(
                    icon = if (showExitIcon) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                    contentDesc = if (showExitIcon) "退出全屏" else "全屏",
                    onClick = toggle,
                )
            }
            if (showSettings) {
                ControlCircularButton(
                    icon = Icons.Rounded.Settings,
                    contentDesc = "设置",
                    onClick = onOpenSettings,
                )
            }
        }
    }
}

/**
 * 全屏控制栏（参考 AVBox）：
 * 第一行「当前 / 总时长」与网速，第二行整条进度条，第三行传输键与页面按钮。
 * 播放键不再压住进度条。
 */
@Composable
private fun FullscreenControlBar(
    positionMs: Int,
    durationMs: Int,
    bufferedMs: Int,
    netSpeedBps: Long,
    isPlaying: Boolean,
    accent: Color,
    isLive: Boolean,
    isPortraitVideo: Boolean = false,
    forceLandscapeLock: Boolean = false,
    onToggleForceLandscape: () -> Unit = {},
    timeshiftStartMs: Long = 0L,
    hasPrev: Boolean,
    hasNext: Boolean,
    onUserInteraction: () -> Unit,
    onSeek: (Int) -> Unit,
    onPlayPause: () -> Unit,
    onSeekBack10: () -> Unit,
    onSeekForward10: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    introSkipMs: Long = SKIP_AUTO_MS,
    outroSkipMs: Long = SKIP_AUTO_MS,
    onSetIntroSkip: () -> Unit = {},
    onResetIntroSkip: () -> Unit = {},
    onSetOutroSkip: () -> Unit = {},
    onResetOutroSkip: () -> Unit = {},
    onOpenEpisodes: (() -> Unit)?,
    onToggleFullscreen: (() -> Unit)?,
    onOpenSettings: () -> Unit,
    onStartTempSpeed: () -> Unit = {},
    onStopTempSpeed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var scrubFraction by remember { mutableFloatStateOf(-1f) }
    Box(
        modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                ),
            )
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when {
                        isLive -> "LIVE"
                        timeshiftStartMs > 0L ->
                            "${formatClock(timeshiftStartMs + positionMs)} / ${formatTime(durationMs)}"
                        else -> "${formatTime(positionMs)} / ${formatTime(durationMs)}"
                    },
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.weight(1f))
                val speedText = formatBitrate(netSpeedBps)
                if (speedText.isNotBlank()) {
                    Text(
                        text = speedText,
                        color = Color.White.copy(alpha = 0.45f),
                        fontSize = 10.sp,
                    )
                }
            }
            Spacer(Modifier.height(2.dp))

            if (durationMs > 0) {
                val fraction = (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
                val animated by animateFloatAsState(fraction, label = "fsScrub")
                val shown = if (scrubFraction >= 0f) scrubFraction else animated
                val bufferedFraction = (bufferedMs.toFloat() / durationMs).coerceIn(0f, 1f)
                val scrubbing = scrubFraction >= 0f
                val trackHeight by animateDpAsState(
                    targetValue = if (scrubbing) 5.dp else 3.dp,
                    animationSpec = tween(120),
                    label = "fsTrackHeight",
                )
                val thumbSize by animateDpAsState(
                    targetValue = if (scrubbing) 12.dp else 8.dp,
                    animationSpec = tween(120),
                    label = "fsThumbSize",
                )
                BoxWithConstraints(
                    Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                        .pointerInput(durationMs, isLive) {
                            if (durationMs <= 0) return@pointerInput
                            var touchWidth = 1f
                            detectDragGestures(
                                onDragStart = { offset ->
                                    onUserInteraction()
                                    touchWidth = size.width.toFloat().coerceAtLeast(1f)
                                    scrubFraction = (offset.x / touchWidth).coerceIn(0f, 1f)
                                },
                                onDrag = { change, _ ->
                                    onUserInteraction()
                                    scrubFraction = (change.position.x / touchWidth).coerceIn(0f, 1f)
                                    change.consume()
                                },
                                onDragEnd = {
                                    if (scrubFraction >= 0f) {
                                        onSeek((scrubFraction * durationMs).toInt())
                                    }
                                    scrubFraction = -1f
                                },
                                onDragCancel = { scrubFraction = -1f },
                            )
                        }
                        .pointerInput(durationMs, isLive) {
                            if (durationMs <= 0) return@pointerInput
                            detectTapGestures { offset ->
                                onUserInteraction()
                                val ratio = (offset.x / size.width).coerceIn(0f, 1f)
                                onSeek((ratio * durationMs).toInt())
                            }
                        },
                ) {
                    val barWidth = maxWidth
                    Box(
                        Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxWidth()
                            .height(trackHeight)
                            .background(Color.White.copy(alpha = 0.24f), RoundedCornerShape(4.dp)),
                    )
                    if (bufferedFraction > 0f) {
                        Box(
                            Modifier
                                .align(Alignment.CenterStart)
                                .fillMaxWidth(bufferedFraction)
                                .height(trackHeight)
                                .background(Color.White.copy(alpha = 0.35f), RoundedCornerShape(4.dp)),
                        )
                    }
                    Box(
                        Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxWidth(shown)
                            .height(trackHeight)
                            .background(Color.White.copy(alpha = 0.92f), RoundedCornerShape(4.dp)),
                    )
                    Box(
                        Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = (barWidth * shown - thumbSize / 2).coerceAtLeast(0.dp))
                            .size(thumbSize)
                            .background(Color.White, CircleShape),
                    )
                    if (scrubFraction >= 0f) {
                        val bubbleWidth = if (timeshiftStartMs > 0L) 66.dp else 54.dp
                        val bubbleX = (barWidth * scrubFraction - bubbleWidth / 2)
                            .coerceIn(0.dp, (barWidth - bubbleWidth).coerceAtLeast(0.dp))
                        Box(
                            Modifier
                                .align(Alignment.TopStart)
                                .offset(x = bubbleX, y = (-28).dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            val previewMs = (scrubFraction * durationMs).toInt()
                            Text(
                                text = if (timeshiftStartMs > 0L) {
                                    formatClock(timeshiftStartMs + previewMs)
                                } else {
                                    formatTime(previewMs)
                                },
                                color = Color.Black,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            } else if (isLive) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.24f), RoundedCornerShape(4.dp)),
                )
            }

            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ControlCircularButton(
                    icon = Icons.Rounded.Replay10,
                    contentDesc = "快退10秒",
                    onClick = onSeekBack10,
                )
                Spacer(Modifier.width(6.dp))
                ControlCircularButton(
                    icon = Icons.Rounded.SkipPrevious,
                    contentDesc = "上一集",
                    onClick = onPrev,
                    enabled = hasPrev,
                )
                Spacer(Modifier.width(10.dp))
                ControlCircularButton(
                    icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDesc = if (isPlaying) "暂停（长按临时加速）" else "播放",
                    onClick = onPlayPause,
                    onLongClick = onStartTempSpeed,
                )
                Spacer(Modifier.width(10.dp))
                ControlCircularButton(
                    icon = Icons.Rounded.SkipNext,
                    contentDesc = "下一集",
                    onClick = onNext,
                    enabled = hasNext,
                )
                Spacer(Modifier.width(6.dp))
                ControlCircularButton(
                    icon = Icons.Rounded.Forward10,
                    contentDesc = "快进10秒",
                    onClick = onSeekForward10,
                )
                if (!isLive && durationMs > 0) {
                    Spacer(Modifier.width(10.dp))
                    SkipPointButton(
                        label = "片头",
                        valueMs = introSkipMs,
                        onClick = onSetIntroSkip,
                        onLongClick = onResetIntroSkip,
                    )
                    Spacer(Modifier.width(6.dp))
                    SkipPointButton(
                        label = "片尾",
                        valueMs = outroSkipMs,
                        onClick = onSetOutroSkip,
                        onLongClick = onResetOutroSkip,
                    )
                }
                Spacer(Modifier.weight(1f))
                // 竖屏视频场景：给一个强制横屏锁定按钮
                if (isPortraitVideo) {
                    ControlCircularButton(
                        icon = Icons.Rounded.SwapHoriz,
                        contentDesc = if (forceLandscapeLock) "取消强制横屏" else "强制横屏",
                        onClick = onToggleForceLandscape,
                        tint = if (forceLandscapeLock) accent else Color.White,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                onOpenEpisodes?.let { open ->
                    ControlCircularButton(
                        icon = Icons.Rounded.PlaylistPlay,
                        contentDesc = "选集",
                        onClick = open,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                onToggleFullscreen?.let { toggle ->
                    ControlCircularButton(
                        icon = Icons.Rounded.FullscreenExit,
                        contentDesc = "退出全屏",
                        onClick = toggle,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                ControlCircularButton(
                    icon = Icons.Rounded.Settings,
                    contentDesc = "设置",
                    onClick = onOpenSettings,
                )
            }
        }
    }
}

/**
 * 控制栏片头 / 片尾按钮（对齐 FongMi）：
 * 未设置显示「片头」「片尾」，设置后显示时长；
 * 点击按当前位置记录，长按恢复自动跟随片源。
 *
 * 注意：pointerInput key 必须用稳定值（label.hashCode()），不能用 valueMs，
 * 否则点击时值变化会导致 pointerInput 中途取消/重建，吞掉后续手势。
 */
@Composable
private fun SkipPointButton(
    label: String,
    valueMs: Long,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val stableKey = remember(label) { label.hashCode() }
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier
            .height(28.dp)
            .clip(shape)
            .background(
                if (focused) {
                    Color.White.copy(alpha = 0.22f)
                } else {
                    Color.White.copy(alpha = 0.1f)
                },
            )
            .onFocusChanged { focused = it.isFocused }
            .pointerInput(stableKey) {
                detectTapGestures(
                    onTap = { onClick() },
                    onLongPress = { onLongClick() },
                )
            }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (valueMs > 0L) formatSkipMillis(valueMs) else label,
            color = Color.White.copy(alpha = if (valueMs > 0L) 0.95f else 0.8f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

/** 小圆形图标按钮：字幕偏移/字号调整用，紧凑 28dp。 */
@Composable
private fun IconCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier
            .size(28.dp)
            .scale(if (focused) 1.1f else 1f)
            .clip(CircleShape)
            .background(
                if (focused) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.1f),
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun ControlCircularButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDesc: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = Color.White,
    useSkin: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val skin = LocalPlayerSkin.current
    var focused by remember { mutableStateOf(false) }
    val stableKey = remember(contentDesc, onLongClick != null) {
        contentDesc.hashCode() * 31 + (if (onLongClick != null) 1 else 0)
    }
    val idleBg = if (useSkin) skin.surface else Color.White.copy(alpha = 0.1f)
    val focusBg = if (useSkin) skin.surfaceAlt else Color.White.copy(alpha = 0.22f)
    val focusBorder = if (useSkin) skin.accent else Color.White.copy(alpha = 0.9f)
    Box(
        Modifier
            .size(36.dp)
            .scale(if (focused) 1.1f else 1f)
            .clip(CircleShape)
            .background(if (focused) focusBg else idleBg)
            .then(
                if (focused) {
                    Modifier.border(1.2.dp, focusBorder, CircleShape)
                } else {
                    Modifier
                },
            )
            .onFocusChanged { focused = it.isFocused }
            .then(
                if (enabled && onLongClick != null) {
                    Modifier.pointerInput(stableKey) {
                        detectTapGestures(
                            onTap = { onClick() },
                            onLongPress = { onLongClick.invoke() },
                        )
                    }
                } else if (enabled) {
                    Modifier.clickable(
                        enabled = enabled,
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = when {
                !enabled -> if (useSkin) skin.muted.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.35f)
                useSkin -> skin.text
                else -> tint
            },
            modifier = Modifier.size(18.dp),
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

/**
 * 播放设置面板（参考 AVBox PlayerSheets 布局，7 个新功能全在这）。
 * 分 4 组：🎬 画面 / 📝 字幕 / ⚡ 播放 / 🔧 其他。
 */
@Composable
private fun PlaybackSettingsSheet(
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

/** 把弹幕模板里的 {name}/{episode} 替换成 URL 编码后的影片名与集名。 */
private fun fillDanmakuTemplate(template: String, name: String, episode: String): String {
    fun encode(value: String): String = runCatching {
        java.net.URLEncoder.encode(value, "UTF-8")
    }.getOrDefault(value)
    return template
        .replace("{name}", encode(name))
        .replace("{episode}", encode(episode))
}

/** 播放信息 OSD：分辨率 / 解码 / 倍速 / 进度 / 缓冲 / 片源，点击关闭。 */
@Composable
private fun PlaybackInfoOsd(
    width: Int,
    height: Int,
    decoderText: String,
    speed: Float,
    positionMs: Int,
    durationMs: Int,
    bufferedMs: Int,
    sourceName: String,
    accent: Color,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .widthIn(max = 220.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.72f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "播放信息",
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Text(text = "×", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
        }
        Spacer(Modifier.height(8.dp))
        OsdLine("分辨率", if (width > 0 && height > 0) "${width}×${height}" else "未知")
        OsdLine("解码", decoderText)
        OsdLine("倍速", formatSpeed(speed))
        OsdLine(
            "进度",
            if (durationMs > 0) {
                "${formatTime(positionMs)} / ${formatTime(durationMs)}"
            } else {
                formatTime(positionMs)
            },
        )
        if (durationMs > 0) {
            OsdLine("缓冲", formatTime(bufferedMs))
        }
        OsdLine("片源", sourceName.ifBlank { "未知" })
    }
}

@Composable
private fun OsdLine(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp)
        Text(
            text = value,
            color = Color.White.copy(alpha = 0.92f),
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun decoderLabel(kernel: String, strategy: String): String {
    val kernelLabel = when (kernel) {
        "EXO_FFMPEG" -> "Media3+FFmpeg"
        "MEDIA_PLAYER" -> "系统"
        else -> "Media3"
    }
    if (kernel == "MEDIA_PLAYER") return kernelLabel
    val strategyLabel = when (strategy) {
        "HARDWARE" -> "硬解"
        "SOFTWARE" -> "软解"
        else -> "自动"
    }
    return "$kernelLabel·$strategyLabel"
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

/** 换源后在新源里定位同一集：同名 → 同集号 → 名称包含 → 原下标。 */
private fun findEpisodeIndex(episodes: List<Episode>, wanted: String?, fallback: Int): Int {
    if (episodes.isEmpty()) return fallback.coerceAtLeast(0)
    return EpisodeMatcher.indexOfSameEpisode(
        currentName = wanted,
        targetNames = episodes.map { it.name },
        fallbackIndex = fallback,
    )
}

private fun formatSpeed(speed: Float): String =
    if (speed % 1f == 0f) "${speed.toInt()}x" else "${speed}x"

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun Activity.enterPipSafely() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    runCatching {
        enterPictureInPictureMode(
            PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build(),
        )
    }
}

/**
 * 把站点返回的相对播放地址补全为完整 http(s) 地址，方便复制到浏览器打开。
 */
private fun absolutePlayUrl(url: String, siteApi: String?): String {
    if (url.startsWith("http://", true) || url.startsWith("https://", true)) return url
    if (url.startsWith("//")) return "https:$url"
    val origin = siteApi
        ?.trim()
        ?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
        ?.let {
            runCatching {
                val uri = java.net.URI(it)
                val scheme = uri.scheme ?: return@runCatching null
                val authority = uri.authority ?: return@runCatching null
                "$scheme://$authority"
            }.getOrNull()
        }
        .orEmpty()
    return when {
        url.startsWith("/") && origin.isNotBlank() -> origin + url
        origin.isNotBlank() -> "$origin/$url"
        else -> url
    }
}

/**
 * 播放页详情面板：沿用设置面板的弹出方式，只在播放器下方区域内展示。
 */
@Composable
private fun PlaybackDetailSheet(
    modifier: Modifier = Modifier,
    item: MediaItem,
    detail: MediaDetail?,
    episodeCount: Int,
    playUrl: String,
    accent: Color,
    onDismiss: () -> Unit,
) {
    val skin = LocalPlayerSkin.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    // 复制后短暂显示「已复制」
    var copied by remember(playUrl) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }
    val scrimInteraction = remember { MutableInteractionSource() }
    val contentInteraction = remember { MutableInteractionSource() }

    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(interactionSource = scrimInteraction, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(skin.overlaySurface)
                .clickable(interactionSource = contentInteraction, indication = null) {}
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(skin.muted.copy(alpha = 0.3f)),
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    Modifier
                        .width(92.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(skin.surfaceAlt),
                ) {
                    var failed by remember(item.poster) { mutableStateOf(false) }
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
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        color = skin.text,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    val infoRows = buildList {
                        item.year?.takeIf { it.isNotBlank() }?.let { add("年份" to it) }
                        item.area?.takeIf { it.isNotBlank() }?.let { add("地区" to it) }
                        item.typeName?.takeIf { it.isNotBlank() }?.let { add("类型" to it) }
                        item.score?.takeIf { it.isNotBlank() }?.let { add("评分" to "★ $it") }
                        item.remarks?.takeIf { it.isNotBlank() }?.let { add("备注" to it) }
                        detail?.director?.trim()?.takeIf { it.isNotBlank() }?.let { add("导演" to it) }
                        detail?.actors?.trim()?.takeIf { it.isNotBlank() }?.let { add("演员" to it) }
                        if (episodeCount > 0) add("集数" to "$episodeCount 集")
                    }
                    infoRows.forEach { (label, value) ->
                        Text(
                            text = "$label：$value",
                            color = skin.muted,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }
            if (playUrl.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "链接：$playUrl",
                        color = skin.muted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (copied) accent.copy(alpha = 0.18f) else skin.surfaceAlt)
                            .border(1.dp, skin.line, RoundedCornerShape(50))
                            .clickable {
                                clipboard.setText(AnnotatedString(playUrl))
                                // 系统剪贴板兜底，部分 TV 设备上 Compose 剪贴板不生效
                                val sys = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                sys?.setPrimaryClip(ClipData.newPlainText("播放链接", playUrl))
                                copied = true
                            }
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = if (copied) "已复制" else "复制",
                            color = skin.text,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
            val content = detail?.content.orEmpty()
            if (content.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "详情",
                    color = skin.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = content,
                    color = skin.muted,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                )
            }
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier
                    .align(Alignment.End)
                    .clip(RoundedCornerShape(50))
                    .background(skin.surfaceAlt)
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "关闭",
                    color = skin.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun PlayerDetailColumn(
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

@Composable
private fun CastDialog(
    devices: List<DlnaDevice>,
    scanning: Boolean,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onSelect: (DlnaDevice) -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .widthIn(min = 280.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF241D19))
                .padding(20.dp),
        ) {
            Text(
                text = "投屏到设备",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (scanning) "正在搜索同一 WiFi 下的设备…" else "请确保电视与手机在同一 WiFi",
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(14.dp))
            if (devices.isEmpty() && !scanning) {
                Text(
                    text = "未发现可投屏设备",
                    color = Color.White.copy(alpha = 0.45f),
                    fontSize = 13.sp,
                )
            } else {
                Column(
                    Modifier
                        .height(240.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    devices.forEach { device ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelect(device) }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tv,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.8f),
                            )
                            Text(
                                text = device.name,
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 14.sp,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onRefresh, enabled = !scanning) { Text("重新搜索") }
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
        }
    }
}
