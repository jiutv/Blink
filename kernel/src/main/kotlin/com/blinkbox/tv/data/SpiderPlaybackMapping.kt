package com.blinkbox.tv.data

import com.blinkbox.tv.model.Episode
import com.blinkbox.tv.model.PlaybackKind
import com.blinkbox.tv.model.PlaybackSource
import com.blinkbox.tv.model.parsePlaybackSkips
import com.blinkbox.tv.model.toPlaybackDrm
import com.blinkbox.tv.model.toPlaybackTimeshift
import com.blinkbox.tv.model.jsonHeaders
import com.blinkbox.tv.model.jsonInt
import com.blinkbox.tv.model.jsonObj
import com.blinkbox.tv.model.jsonStr
import com.blinkbox.tv.model.jsonStringMap
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.net.URLDecoder
import kotlin.io.encoding.Base64

/**
 * JAR `playerContent` 返回 JSON 到 [PlaybackSource] 的映射。
 *
 * - [normalizeUrl]：把 `proxy://` 等地址转成本地代理地址，由 app 侧注入；
 * - [isVideo]：JAR 自带的直链嗅探，未启用时应返回 false。
 */
suspend fun mapSpiderPlayback(
    episode: Episode,
    raw: String,
    normalizeUrl: (String) -> String,
    isVideo: suspend (String) -> Boolean,
): PlaybackSource {
    // 部分 JAR 的 playerContent 未实现时返回空串，按空对象处理
    val root = spiderRoot(raw.ifBlank { "{}" })
    val data = root.jsonObj("data")
    val headerObj = root.jsonObj("header") ?: root.jsonObj("headers")
        ?: data?.jsonObj("header") ?: data?.jsonObj("headers")
    val jarHeaders = headerObj?.jsonStringMap().orEmpty()
    val urlElement = root["url"] ?: data?.get("url")
    val rawUrl = when (urlElement) {
        is JsonArray -> firstUrl(urlElement.toString())
        is JsonObject -> urlElement.jsonStr("url", "v", "playUrl")
        is JsonPrimitive -> urlElement.content.trim()
            .takeIf { it.isNotBlank() && !it.equals("null", true) }
        else -> null
    } ?: root.jsonStr("vod_url") ?: data?.jsonStr("vod_url") ?: ""
    val parse = root.jsonInt("parse")?.takeIf { it != 0 } ?: data?.jsonInt("parse") ?: 0
    val jx = root.jsonInt("jx")?.takeIf { it != 0 } ?: data?.jsonInt("jx") ?: 0
    val playUrl = root.jsonStr("playUrl") ?: data?.jsonStr("playUrl") ?: ""
    val userAgent = root.jsonStr("ua", "userAgent") ?: data?.jsonStr("ua", "userAgent")
    val headers = UserAgents.resolveHeaders(jarHeaders).let { map ->
        if (userAgent.isNullOrBlank() ||
            map.keys.any { it.equals("User-Agent", true) }
        ) {
            map
        } else {
            map + ("User-Agent" to userAgent)
        }
    }
    val danmaku = root["danmaku"] ?: data?.get("danmaku")
    val skips = root["skips"] ?: data?.get("skips")

    // 多地址返回（`["url1","url2"]`）：先播第一条
    var url = firstUrl(rawUrl)
    // 老 JAR 用 proxy:// 返回本地代理地址，必须先转成 127.0.0.1:port
    parseSuperParse(url)?.let { (videoUrl, flag) ->
        throw SuperParseRequired(
            videoUrl = videoUrl,
            flag = flag,
            headers = headers,
            userAgent = userAgent,
        )
    }
    // video:// 表示“地址还需要解析”，与 FongMi / AVBox 一致（等价 parse=1）
    val (normalizedUrl, forceParse) = normalizeJarVideoUrl(url)
    url = normalizedUrl
    // jx=1 / playUrl 指向解析器：必须交给配置里的 parses，不能直接 WebView 嗅探
    val directive = url.startsWith("json:", true) || url.startsWith("parse:", true)
    if (jx == 1) {
        throw JarParseRequired(
            videoUrl = url.ifBlank { episode.url.trim() },
            flag = episode.group,
            useConfigParsers = true,
            playUrl = playUrl,
            headers = headers,
            userAgent = userAgent,
        )
    }
    if (directive) {
        throw JarParseRequired(
            // url 是解析入口而不是视频页，视频地址用剧集原始地址
            videoUrl = episode.url.trim(),
            flag = episode.group,
            useConfigParsers = false,
            playUrl = url,
            headers = headers,
            userAgent = userAgent,
        )
    }
    if (parse == 1 || forceParse) {
        val page = url.ifBlank { episode.url.trim() }
        if (playUrl.isNotBlank()) {
            throw JarParseRequired(
                videoUrl = page,
                flag = episode.group,
                useConfigParsers = false,
                playUrl = playUrl,
                headers = headers,
                userAgent = userAgent,
            )
        }
        throw WebParseRequired(page, headers, userAgent)
    }
    if (url.isBlank()) url = playUrl
    if (url.isBlank()) {
        // JAR 对部分站点只返回空对象，剧集地址本身就是可播地址
        val fallback = episode.url.trim()
        if (fallback.startsWith("http://", true) || fallback.startsWith("https://", true)) {
            return PlaybackSource(
                url = normalizeUrl(fallback),
                headers = headers,
                kind = if (looksDirect(fallback)) PlaybackKind.Direct else PlaybackKind.Parsed,
                drm = root.toPlaybackDrm(),
                timeshift = root.toPlaybackTimeshift(),
                danmakuUrl = parseDanmakuUrl(danmaku),
                skips = parsePlaybackSkips(skips),
            )
        }
        error("Spider 没有返回播放地址")
    }
    val direct = normalizeUrl(url)
    return PlaybackSource(
        url = direct,
        headers = headers,
        kind = if (looksDirect(direct) || isVideo(direct)) {
            PlaybackKind.Direct
        } else {
            PlaybackKind.Parsed
        },
        drm = root.toPlaybackDrm(),
        timeshift = root.toPlaybackTimeshift(),
        danmakuUrl = parseDanmakuUrl(danmaku),
        skips = parsePlaybackSkips(skips),
    )
}

/**
 * 播放地址可能是数组（`["a","b"]` 或 FongMi 的 `["高清","url1","超清","url2"]`），
 * 取第一条真正的地址，兼容两种格式。
 */
private fun firstUrl(raw: String): String {
    val text = raw.trim()
    if (!text.startsWith("[")) return text
    return runCatching {
        val items = (tvBoxJson.parseToJsonElement(text) as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content?.trim()?.takeIf { text -> text.isNotBlank() } }
            .orEmpty()
        items.firstOrNull { item -> item.looksLikeUrl() }
            ?: items.getOrNull(1)
            ?: items.firstOrNull()
            ?: ""
    }.getOrDefault("")
}

private fun String.looksLikeUrl(): Boolean =
    startsWith("http://", true) || startsWith("https://", true) ||
        startsWith("//") || startsWith("proxy://", true) ||
        startsWith("video://", true) || startsWith("json:", true) ||
        startsWith("parse:", true)

/** JAR 的 danmaku 字段可能是字符串 URL，也可能是 `[{name,url}]` 数组，取第一个可用地址。 */
private fun parseDanmakuUrl(element: JsonElement?): String? = when (element) {
    is JsonPrimitive -> element.contentOrNull?.trim()
        ?.takeIf {
            it.isNotBlank() &&
                !it.equals("true", ignoreCase = true) &&
                !it.equals("false", ignoreCase = true)
        }
    is JsonArray -> element.mapNotNull { item ->
        when (item) {
            is JsonObject -> item.jsonStr("url")
            is JsonPrimitive -> item.contentOrNull
            else -> null
        }
    }.firstOrNull { it.isNotBlank() }
    else -> null
}

/** 解析 JAR 返回的 `proxy://go=SuperParse&flag=..&url=<base64>`。 */
private fun parseSuperParse(raw: String): Pair<String, String?>? {
    if (!raw.startsWith("proxy://", ignoreCase = true)) return null
    val params = raw.removePrefix("proxy://").split('&').mapNotNull { part ->
        val index = part.indexOf('=')
        if (index <= 0) null else part.substring(0, index) to part.substring(index + 1)
    }.toMap()
    val isSuper = "SuperParse".equals(params["go"], ignoreCase = true) ||
        "SuperParse".equals(params["do"], ignoreCase = true)
    if (!isSuper) return null
    val encoded = params["url"]?.takeIf { it.isNotBlank() } ?: return null
    val text = runCatching { URLDecoder.decode(encoded, "UTF-8") }.getOrDefault(encoded)
    val videoUrl = runCatching { String(URL_SAFE_BASE64.decode(text), Charsets.UTF_8) }
        .recoverCatching { String(STANDARD_BASE64.decode(text), Charsets.UTF_8) }
        .getOrNull()?.takeIf { it.isNotBlank() } ?: return null
    return videoUrl to params["flag"]
}

private val URL_SAFE_BASE64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)

private val STANDARD_BASE64 = Base64.Default.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)
