package com.blinkbox.tv.data

import com.blinkbox.tv.model.Episode
import com.blinkbox.tv.model.ParseConfig
import com.blinkbox.tv.model.PlaybackKind
import com.blinkbox.tv.model.PlaybackSource
import com.blinkbox.tv.model.SiteConfig
import com.blinkbox.tv.model.parsePlaybackSkips
import com.blinkbox.tv.model.toPlaybackDrm
import com.blinkbox.tv.model.toPlaybackTimeshift
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import android.util.Base64
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * 播放地址决策：Spider 站点交给独立进程，普通站点直链优先，
 * 其余解析接口（JSON / WebView）并发竞速，先成功的先播。
 */
class PlaybackResolver(
    private val api: TvBoxApi,
    private val spider: SpiderRepository,
) {

    private companion object {
        const val TOTAL_TIMEOUT_MS = 30_000L
    }

    suspend fun resolve(
        episode: Episode,
        site: SiteConfig?,
        parses: List<ParseConfig>,
        flags: List<String> = emptyList(),
        filterAds: Boolean = true,
    ): Result<PlaybackSource> {
        val result = resolveSource(episode, site, parses, flags)
        val source = result.getOrNull() ?: return result
        // 站点级 header 只做兜底，JAR / 解析结果里的 header 优先
        val withGlobal = source.copy(
            headers = ConfigHeaders.merged(site?.headers.orEmpty() + source.headers),
        )
        val purified = if (filterAds) {
            try {
                M3u8Purify.wrap(api, spider, withGlobal)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (ignored: Throwable) {
                withGlobal
            }
        } else {
            withGlobal
        }
        return Result.success(purified)
    }

    private suspend fun resolveSource(
        episode: Episode,
        site: SiteConfig?,
        parses: List<ParseConfig>,
        flags: List<String>,
    ): Result<PlaybackSource> {
        var lastError: Throwable? = null
        val jarSite = site?.takeIf { it.isSpider && !it.isJsSource }

        if (site?.isSpider == true) {
            val spiderResult = spider.player(site, episode, flags)
            if (spiderResult.isSuccess) return spiderResult
            val error = spiderResult.exceptionOrNull()
            if (error is WebParseRequired) {
                val headers = ConfigHeaders.merged(error.headers)
                // FongMi isUseParse：线路命中配置级 flags 时，必须先走解析接口，
                // 直接拿原始页面去 WebView 嗅探通常拿不到播放地址。
                if (jarSite != null && flags.any { it.equals(episode.group, true) }) {
                    val viaParse = resolveWithParsers(
                        error.url, parses, jarSite, headers, episode.group,
                    )
                    if (viaParse.isSuccess) return viaParse
                }
                // 普通 parse=1：地址是解析页，用 WebView 嗅探真实播放地址
                val web = WebParse.resolve(
                    error.url,
                    listOf(error.url),
                    headers,
                    error.userAgent,
                )
                if (web.isSuccess) return web
                lastError = web.exceptionOrNull() ?: error
            }
            if (error is JarParseRequired) {
                val headers = ConfigHeaders.merged(error.headers)
                val viaParse = resolveJarParse(error, parses, jarSite, headers)
                if (viaParse.isSuccess) return viaParse
                lastError = viaParse.exceptionOrNull() ?: error
            }
            if (error is SuperParseRequired) {
                val headers = ConfigHeaders.merged(error.headers)
                val channels = parseChannels(
                    error.videoUrl, parses, jarSite, headers, episode.group, filterByFlag = true,
                ).ifEmpty {
                    parseChannels(
                        error.videoUrl, parses, jarSite, headers, episode.group, filterByFlag = false,
                    )
                }
                val web = if (channels.isEmpty()) {
                    Result.failure(IllegalStateException("SuperParse 缺少可用的解析接口"))
                } else {
                    race(channels.map { it.run })
                }
                if (web.isSuccess) return web
                lastError = web.exceptionOrNull() ?: error
            }
        }
        val raw = episode.url.trim()
        val (playUrl, pushHeaders) = extractPush(raw, site?.headers.orEmpty())
        val proxied = playUrl.startsWith("proxy://")
        val direct = com.github.catvod.Proxy.normalize(playUrl)
        if (direct.isBlank()) return Result.failure(IllegalArgumentException("播放地址为空"))
        val baseHeaders = ConfigHeaders.merged(pushHeaders)
        if (proxied || looksDirect(direct)) {
            return Result.success(PlaybackSource(direct, baseHeaders))
        }

        // 并行竞速：JSON 解析、JAR jsonExt/jsonMix、网页解析聚合页同时开跑，谁先拿到播放地址谁赢
        val jsonParsers = parses.filter { it.url.isNotBlank() && it.type == 1 }
        val extParsers = parses.filter { it.url.isNotBlank() && it.type == 2 }
        val mixParsers = parses.filter { it.url.isNotBlank() && it.type == 3 }
        val webParsers = parses.filter { it.url.isNotBlank() && it.type == 0 }
        // type 4：超级解析，自身不直接解析，而是把上面所有通道按 flag 并联
        val superParsers = parses.filter { it.url.isNotBlank() && it.type == 4 }
        if (jsonParsers.isEmpty() && extParsers.isEmpty() &&
            mixParsers.isEmpty() && webParsers.isEmpty() && superParsers.isEmpty()
        ) {
            return Result.failure(
                lastError ?: IllegalStateException(
                    if (parses.isEmpty()) "该配置没有提供解析接口" else "解析接口均不可用",
                ),
            )
        }

        val channels = parseChannels(
            direct, parses, jarSite, baseHeaders, episode.group, filterByFlag = false,
        )

        val attempts = ArrayList<suspend () -> Result<PlaybackSource>>(
            channels.size + superParsers.size,
        )
        if (superParsers.isNotEmpty()) {
            // 超级解析：每个 type 4 入口都扇出到全部通道，按自己的 flag 优先筛选
            for (superParse in superParsers) {
                attempts += {
                    val preferred = channels.filter { channel ->
                        channel.flags.isEmpty() || superParse.flags.isEmpty() ||
                            channel.flags.any { flag ->
                                superParse.flags.any { it.equals(flag, true) }
                            }
                    }
                    val selected = preferred.ifEmpty { channels }
                    if (selected.isNotEmpty()) {
                        race(selected.map { it.run })
                    } else if (superParse.url.isNotBlank()) {
                        // 配置里只给了 type 4，没有其它通道时，把它本身当作 JSON 解析接口
                        httpParse(superParse, direct, baseHeaders)
                    } else {
                        Result.failure(IllegalStateException("SuperParse 缺少可用的解析通道"))
                    }
                }
            }
        } else {
            channels.forEach { channel -> attempts += channel.run }
        }
        return race(attempts)
    }

    /** 把配置里的解析接口组成通道；JAR 的 jx / playUrl 解析复用这套逻辑。 */
    private fun parseChannels(
        videoUrl: String,
        parses: List<ParseConfig>,
        jarSite: SiteConfig?,
        baseHeaders: Map<String, String>,
        group: String,
        filterByFlag: Boolean,
    ): List<ParseChannel> {
        val usable = parses.filter { it.url.isNotBlank() }
        val selected = if (filterByFlag) {
            val hit = usable.filter { matchesFlag(it, group) }
            hit.ifEmpty { usable }
        } else {
            usable
        }
        val jsonParsers = selected.filter { it.type == 1 }
        val extParsers = selected.filter { it.type == 2 }
        val mixParsers = selected.filter { it.type == 3 }
        val webParsers = selected.filter { it.type == 0 }
        val channels = ArrayList<ParseChannel>()
        for (parse in jsonParsers) {
            channels += ParseChannel(parse.flags) { httpParse(parse, videoUrl, baseHeaders) }
        }
        if (jarSite != null && extParsers.isNotEmpty()) {
            // type 2：JAR 内 com.github.catvod.parser.Json<key>
            val jxs = usable.filter { it.type == 1 }.associate { it.name to extUrl(it) }
            for (parse in extParsers) {
                channels += ParseChannel(parse.flags) {
                    spider.jsonExt(jarSite, parse.url, jxs, videoUrl)
                        .mapCatching { parseJarResult(it, baseHeaders) }
                }
            }
        }
        if (jarSite != null && mixParsers.isNotEmpty()) {
            // type 3：JAR 内 com.github.catvod.parser.Mix<key>
            val jxs = usable.associate { it.name to mixMap(it) }
            for (parse in mixParsers) {
                channels += ParseChannel(parse.flags) {
                    spider.jsonExtMix(
                        jarSite,
                        group,
                        parse.url,
                        parse.name,
                        jxs,
                        videoUrl,
                    ).mapCatching { parseJarResult(it, baseHeaders) }
                }
            }
        }
        if (webParsers.isNotEmpty()) {
            // 多个网页接口聚合到同一个隐藏 WebView 的 iframe 里并发加载
            channels += ParseChannel(emptyList()) {
                val target = webParsers.filter { matchesFlag(it, group) }.ifEmpty { webParsers }
                WebParse.resolve(videoUrl, target.map { webParseUrl(it, videoUrl) }, baseHeaders)
            }
        }
        return channels
    }

    private suspend fun httpParse(
        parse: ParseConfig,
        videoUrl: String,
        baseHeaders: Map<String, String>,
    ): Result<PlaybackSource> {
        val merged = parse.copy(headers = baseHeaders + parse.headers)
        val result = api.resolveParse(merged, videoUrl)
        val error = result.exceptionOrNull()
        return if (error is WebParseRequired) {
            // 解析接口返回 {"parse":1,"url":...}，这条线路继续用 WebView 嗅探
            WebParse.resolve(
                videoUrl,
                listOf(error.url),
                baseHeaders + error.headers,
                error.userAgent,
            )
        } else {
            result
        }
    }

    /** JAR 指定 jx=1 或 playUrl 解析入口时的分流。 */
    private suspend fun resolveJarParse(
        error: JarParseRequired,
        parses: List<ParseConfig>,
        jarSite: SiteConfig?,
        baseHeaders: Map<String, String>,
    ): Result<PlaybackSource> {
        val playUrl = error.playUrl.trim()
        if (playUrl.startsWith("json:", true)) {
            val parse = ParseConfig(
                name = "jar-json",
                type = 1,
                url = playUrl.substring(5).trim(),
            )
            val channels = parseChannels(
                error.videoUrl, listOf(parse), jarSite, baseHeaders,
                error.flag.orEmpty(), filterByFlag = false,
            )
            return if (channels.isEmpty()) {
                Result.failure(IllegalStateException("JAR 指定的 JSON 解析入口为空"))
            } else {
                race(channels.map { it.run })
            }
        }
        if (playUrl.startsWith("parse:", true)) {
            val name = playUrl.substring(6).trim()
            val target = parses.firstOrNull { it.name.equals(name, true) }
                ?: return Result.failure(IllegalStateException("找不到名为 $name 的解析接口"))
            val channels = parseChannels(
                error.videoUrl, listOf(target), jarSite, baseHeaders,
                error.flag.orEmpty(), filterByFlag = false,
            )
            return if (channels.isEmpty()) {
                Result.failure(IllegalStateException("解析接口 $name 不可用"))
            } else {
                race(channels.map { it.run })
            }
        }
        if (error.useConfigParsers || playUrl.isBlank()) {
            val parsed = resolveWithParsers(
                error.videoUrl, parses, jarSite, baseHeaders, error.flag.orEmpty(),
            )
            if (parsed.isSuccess) return parsed
            // 配置里没有可用解析接口时，退回 WebView 嗅探原始页面
            val web = WebParse.resolve(
                error.videoUrl, listOf(error.videoUrl), baseHeaders, error.userAgent,
            )
            return if (web.isSuccess) web else parsed
        }
        // playUrl 是自定义网页解析入口：解析入口 + 视频地址
        return WebParse.resolve(
            error.videoUrl,
            listOf(playUrl + error.videoUrl),
            baseHeaders,
            error.userAgent,
        )
    }

    /** 按线路 flag 优先选择配置解析接口，全部跑一遍取最先成功的。 */
    private suspend fun resolveWithParsers(
        videoUrl: String,
        parses: List<ParseConfig>,
        jarSite: SiteConfig?,
        baseHeaders: Map<String, String>,
        group: String,
    ): Result<PlaybackSource> {
        val channels = parseChannels(
            videoUrl, parses, jarSite, baseHeaders, group, filterByFlag = true,
        ).ifEmpty {
            parseChannels(
                videoUrl, parses, jarSite, baseHeaders, group, filterByFlag = false,
            )
        }
        if (channels.isEmpty()) {
            return Result.failure(IllegalStateException("配置没有可用的解析接口"))
        }
        return race(channels.map { it.run })
    }

    /**
     * 多个解析线路并发执行，第一个成功的结果胜出；其余线路（含 WebView）立即取消。
     */
    private suspend fun race(
        attempts: List<suspend () -> Result<PlaybackSource>>,
    ): Result<PlaybackSource> = coroutineScope {
        val winner = CompletableDeferred<Result<PlaybackSource>>()
        val firstFailure = AtomicReference<Throwable?>(null)
        val remaining = AtomicInteger(attempts.size)
        val jobs = attempts.map { attempt ->
            launch {
                val result = try {
                    attempt()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (th: Throwable) {
                    Result.failure(th)
                }
                if (result.isSuccess) {
                    winner.complete(result)
                } else {
                    firstFailure.compareAndSet(null, result.exceptionOrNull())
                    if (remaining.decrementAndGet() == 0) {
                        winner.complete(
                            Result.failure(
                                firstFailure.get() ?: IllegalStateException("解析失败"),
                            ),
                        )
                    }
                }
            }
        }
        val result = withTimeoutOrNull(TOTAL_TIMEOUT_MS) { winner.await() }
            ?: Result.failure(IllegalStateException("解析超时"))
        jobs.forEach { it.cancel() }
        result
    }

    private fun matchesFlag(parse: ParseConfig, flag: String): Boolean =
        parse.flags.isEmpty() || (flag.isNotBlank() && parse.flags.any { it.equals(flag, true) })

    /**
     * TVBox 的推送链接：`push://<真实地址>`；
     * 部分配置还会把请求头编码在 `@Headers=<urlencoded json>@` 里。
     */
    private fun extractPush(
        raw: String,
        base: Map<String, String>,
    ): Pair<String, Map<String, String>> {
        var url = raw
        val headers = LinkedHashMap(base)
        val marker = "@Headers="
        val start = url.indexOf(marker)
        if (start >= 0) {
            val valueStart = start + marker.length
            val end = url.indexOf('@', valueStart)
            if (end > valueStart) {
                val text = runCatching {
                    java.net.URLDecoder.decode(url.substring(valueStart, end), "UTF-8")
                }.getOrNull()
                runCatching {
                    Json.parseToJsonElement(text.orEmpty()).jsonObject
                }.getOrNull()?.forEach { (name, value) ->
                    val content = (value as? JsonPrimitive)?.content
                    if (name.isNotBlank() && !content.isNullOrBlank()) headers[name] = content
                }
                url = url.substring(0, start) + url.substring(end + 1)
            }
        }
        if (url.startsWith("push://", ignoreCase = true)) {
            url = url.substring("push://".length)
        }
        return url to headers
    }

    private fun webParseUrl(parse: ParseConfig, videoUrl: String): String {
        val encoded = java.net.URLEncoder.encode(videoUrl, "UTF-8")
        return if (parse.url.contains("{url}")) {
            parse.url.replace("{url}", encoded)
        } else {
            parse.url + encoded
        }
    }

    /**
     * FongMi Parse.extUrl()：type 1 的 ext 以 `cat_ext=<base64url>` 注入到 query。
     */
    private fun extUrl(parse: ParseConfig): String {
        val ext = parse.ext?.takeIf { it.isNotBlank() && it != "{}" && it != "null" }
            ?: return parse.url
        val index = parse.url.indexOf('?')
        if (index < 0) return parse.url
        val encoded = Base64.encodeToString(
            ext.toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP,
        )
        return parse.url.substring(0, index + 1) + "cat_ext=" + encoded +
            "&" + parse.url.substring(index + 1)
    }

    /** FongMi Parse.mixMap()：解析接口的 type/ext/url 描述。 */
    private fun mixMap(parse: ParseConfig): Map<String, String> = linkedMapOf(
        "type" to parse.type.toString(),
        "ext" to (parse.ext ?: "{}"),
        "url" to parse.url,
    )

    /** 把 JAR jsonExt/jsonMix 返回的 JSON 转成播放源。 */
    private suspend fun parseJarResult(
        raw: String,
        baseHeaders: Map<String, String>,
    ): PlaybackSource {
        if (raw.isBlank()) error("JAR 解析接口返回为空")
        val element = Json.parseToJsonElement(raw)
        val root = (element as? JsonArray)?.firstOrNull() as? JsonObject
            ?: element.jsonObject
        val headers = baseHeaders + root.jarHeaders()
        var url = root.jarUrl() ?: error("JAR 解析接口缺少播放地址")
        var needsParse = false
        if (url.startsWith("video://", true)) {
            url = url.substring("video://".length)
            needsParse = true
        }
        val fixed = if (url.startsWith("//")) "https:$url" else url
        val parse = (root["parse"] as? JsonPrimitive)?.content?.trim()?.toIntOrNull()
            ?: ((root["data"] as? JsonObject)?.get("parse") as? JsonPrimitive)
                ?.content?.trim()?.toIntOrNull()
            ?: 0
        if (parse == 1 || needsParse) {
            return WebParse.resolve(fixed, listOf(fixed), headers).getOrThrow()
        }
        return PlaybackSource(
            url = fixed,
            headers = headers,
            kind = PlaybackKind.Parsed,
            drm = root.toPlaybackDrm(),
            timeshift = root.toPlaybackTimeshift(),
            skips = parsePlaybackSkips(root["skips"]),
        )
    }

    private fun JsonObject.jarUrl(): String? {
        val direct = (this["url"] as? JsonPrimitive)?.content?.trim()
        if (!direct.isNullOrBlank() && direct != "null") return direct
        return ((this["data"] as? JsonObject)?.get("url") as? JsonPrimitive)
            ?.content?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun JsonObject.jarHeaders(): Map<String, String> {
        val obj = (this["header"] ?: this["headers"]) as? JsonObject ?: return emptyMap()
        return buildMap {
            obj.forEach { (name, value) ->
                val text = (value as? JsonPrimitive)?.content ?: return@forEach
                if (name.isBlank() || text.isBlank()) return@forEach
                if (name.contains('\n') || name.contains('\r')) return@forEach
                if (text.contains('\n') || text.contains('\r')) return@forEach
                put(name, text)
            }
        }
    }

    private fun looksDirect(url: String): Boolean {
        val path = url.substringBefore('?').substringBefore('#').lowercase()
        return path.endsWith(".m3u8") ||
            path.endsWith(".mp4") ||
            path.endsWith(".flv") ||
            path.endsWith(".mkv") ||
            path.endsWith(".ts") ||
            path.endsWith(".mpd") ||
            url.startsWith("rtmp://") ||
            url.startsWith("rtsp://") ||
            url.startsWith("udp://") ||
            url.startsWith("rtp://")
    }
}

/** 一条解析通道：flag 用于 SuperParse 按线路筛选，run 是真正执行的解析动作。 */
private class ParseChannel(
    val flags: List<String>,
    val run: suspend () -> Result<PlaybackSource>,
)
