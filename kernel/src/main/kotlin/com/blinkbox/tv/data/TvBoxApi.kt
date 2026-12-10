package com.blinkbox.tv.data

import com.blinkbox.tv.model.CategoryPage
import com.blinkbox.tv.model.HomeFeed
import com.blinkbox.tv.model.MediaDetail
import com.blinkbox.tv.model.MediaItem
import com.blinkbox.tv.model.ParseConfig
import com.blinkbox.tv.model.PlaybackKind
import com.blinkbox.tv.model.PlaybackSource
import com.blinkbox.tv.model.SiteConfig
import com.blinkbox.tv.model.TvBoxConfig
import com.blinkbox.tv.model.jsonHeaders
import com.blinkbox.tv.model.jsonStr
import com.blinkbox.tv.model.parsePlaybackSkips
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.io.encoding.Base64
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * 一个精简的 TVBox Web API（type 0/1）客户端。
 *
 * 只做网络请求与 JSON 解析，任何失败都以 Result 返回，不再静默回退演示数据。
 *
 * @param proxyNormalize 把 `proxy://` 播放地址转换为本地代理地址，由 app 侧注入
 */
class TvBoxApi(
    private val proxyNormalize: (String) -> String,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .dns(DohResolver)
        .proxySelector(ProxyRules.selector)
        .proxyAuthenticator(ProxyRules.authenticator)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
) {
    /** type 4 站点的 ext（分类/筛选项 JSON）缓存。 */
    private val extCache = ConcurrentHashMap<String, Pair<Long, String>>()

    data class ConfigFetch(
        val raw: String?,
        val etag: String?,
        val notModified: Boolean,
    )

    suspend fun fetchConfigRaw(url: String, etag: String?): Result<ConfigFetch> = withContext(Dispatchers.IO) {
        runResult {
            require(url.isNotBlank()) { "请先填写配置地址" }
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .apply { if (!etag.isNullOrBlank()) header("If-None-Match", etag) }
                .build()
            client.newCall(request).execute().use { response ->
                if (response.code == 304) {
                    ConfigFetch(raw = null, etag = etag, notModified = true)
                } else {
                    check(response.isSuccessful) { "HTTP ${response.code}" }
                    ConfigFetch(
                        raw = response.body?.string().orEmpty(),
                        etag = response.header("ETag"),
                        notModified = false,
                    )
                }
            }
        }
    }

    suspend fun fetchConfig(url: String): Result<TvBoxConfig> =
        fetchConfigRaw(url, null).mapCatching { fetch ->
            val raw = fetch.raw ?: error("配置内容为空")
            ConfigParser.parse(raw, url)
        }

    suspend fun home(site: SiteConfig): Result<HomeFeed> = runResult {
        if (site.type == 4) {
            val ext = siteExtend(site) ?: error("type 4 站点缺少 ext 配置")
            return@runResult homeFromExt(site, ext)
        }
        // type 0 是 TVBox 的 XML 接口：首页用 ac=list；其余类型仍是 JSON
        val raw = if (site.type == 0) {
            runCatching { getFor(site, apiUrl(site, "ac=list")) }
                .getOrElse { getFor(site, apiUrl(site, "ac=home")) }
        } else {
            getFor(site, apiUrl(site, "ac=home"))
        }
        if (site.type == 0 && !looksLikeJson(raw)) {
            homeFromXml(site, raw)
        } else {
            homeFromJson(site, raw)
        }
    }

    suspend fun category(
        site: SiteConfig,
        typeId: String,
        page: Int = 1,
        extend: Map<String, String> = emptyMap(),
    ): Result<CategoryPage> {
        val extJson = extend.filterValues { it.isNotBlank() }
            .takeIf { it.isNotEmpty() }
            ?.let { values ->
                JsonObject(values.mapValues { (_, value) -> JsonPrimitive(value) }).toString()
            }
            .orEmpty()
        if (site.type == 4) {
            return runResult {
                val query = buildString {
                    append("ac=detail&filter=true&t=").append(URLEncoder.encode(typeId, "UTF-8"))
                    append("&pg=").append(page)
                    append("&ext=")
                        .append(URLEncoder.encode(base64(extJson.ifEmpty { "{}" }), "UTF-8"))
                    siteExtend(site)?.takeIf { it.isNotBlank() }?.let {
                        append("&extend=").append(URLEncoder.encode(it, "UTF-8"))
                    }
                }
                fetchCategoryPage(site, typeId, query)
            }
        }
        if (site.type == 0) {
            return runResult {
                val query = "ac=videolist&t=${URLEncoder.encode(typeId, "UTF-8")}&pg=$page"
                val raw = getFor(site, apiUrl(site, query))
                if (looksLikeJson(raw)) {
                    categoryFromJson(site, raw, typeId)
                } else {
                    categoryFromXml(site, raw)
                }
            }
        }
        val filterQuery = if (extJson.isEmpty()) {
            ""
        } else {
            "&filter=true&f=" + URLEncoder.encode(extJson, "UTF-8")
        }
        val first = runResult {
            fetchCategoryPage(site, typeId, "ac=category&t=$typeId&pg=$page$filterQuery")
        }
        val firstItems = first.getOrNull()?.items
        if (!firstItems.isNullOrEmpty()) return first
        val second = runResult {
            fetchCategoryPage(site, typeId, "ac=detail&t=$typeId&pg=$page$filterQuery")
        }
        val secondItems = second.getOrNull()?.items
        if (!secondItems.isNullOrEmpty()) return second
        return when {
            firstItems != null -> first
            secondItems != null -> second
            else -> first
        }
    }

    private suspend fun fetchCategoryPage(
        site: SiteConfig,
        typeId: String,
        query: String,
    ): CategoryPage {
        val raw = getFor(site, apiUrl(site, query))
        return categoryFromJson(site, raw, typeId)
    }

    suspend fun detail(site: SiteConfig, id: String): Result<MediaDetail> = runResult {
        val query = buildString {
            append(if (site.type == 0) "ac=videolist&ids=" else "ac=detail&ids=")
                .append(URLEncoder.encode(id, "UTF-8"))
            if (site.type == 4) {
                siteExtend(site)?.takeIf { it.isNotBlank() }?.let {
                    append("&extend=").append(URLEncoder.encode(it, "UTF-8"))
                }
            }
        }
        val raw = getFor(site, apiUrl(site, query))
        if (site.type == 0 && !looksLikeJson(raw)) {
            detailFromXml(site, raw)
        } else {
            detailFromJson(site, raw)
        }
    }

    suspend fun search(
        site: SiteConfig,
        keyword: String,
        quick: Boolean = false,
    ): Result<List<MediaItem>> = runResult {
        val encoded = URLEncoder.encode(keyword, "UTF-8")
        if (site.type == 0) {
            val raw = getFor(site, apiUrl(site, "wd=$encoded"))
            if (!looksLikeJson(raw)) {
                return@runResult parseXml(raw).select("list video")
                    .mapNotNull { xmlItem(site, it) }
            }
        }
        val query = if (site.type == 4) {
            buildString {
                append("wd=").append(encoded).append("&ac=detail&quick=").append(quick)
                siteExtend(site)?.takeIf { it.isNotBlank() }?.let {
                    append("&extend=").append(URLEncoder.encode(it, "UTF-8"))
                }
            }
        } else {
            "wd=$encoded&ac=detail&quick=$quick"
        }
        val raw = getFor(site, apiUrl(site, query))
        val items = runCatching { searchFromJson(site, raw) }.getOrDefault(emptyList())
        if (items.isNotEmpty() || site.type == 4) items else {
            // 少数 type 1 站点仍用旧参数 ac=video，失败时兼容一次
            val fallback = runCatching {
                getFor(site, apiUrl(site, "ac=video&wd=$encoded&quick=$quick"))
            }.getOrNull().orEmpty()
            runCatching { searchFromJson(site, fallback) }.getOrDefault(emptyList())
        }
    }

    suspend fun fetchText(url: String, headers: Map<String, String> = emptyMap()): Result<String> =
        runResult { get(url, headers) }

    /** 同时返回重定向后的最终地址，供 m3u8 相对分片解析使用。 */
    suspend fun fetchTextWithUrl(
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): Result<Pair<String, String>> = runResult { getWithFinalUrl(url, headers) }

    /**
     * 调用 type 1/2 的解析接口，返回可直连的播放地址。
     */
    suspend fun resolveParse(parse: ParseConfig, videoUrl: String): Result<PlaybackSource> = runResult {
        require(parse.url.isNotBlank()) { "解析接口为空" }
        val encoded = URLEncoder.encode(videoUrl, "UTF-8")
        // 与 FongMi / AVBox 一致：解析接口地址与视频地址直接拼接，
        // 只有显式写了 {url} 占位符时才替换。
        val endpoint = if (parse.url.contains("{url}")) {
            parse.url.replace("{url}", encoded)
        } else {
            parse.url + encoded
        }
        val body = get(endpoint, parse.headers).trim()
        if (body.isBlank()) error("解析接口返回为空")
        if (body.startsWith("<")) error("解析接口返回网页，需要 WebView 解析")
        if (body.startsWith("http://", true) || body.startsWith("https://", true) || body.startsWith("//")) {
            return@runResult PlaybackSource(
                normalizePlayUrl(body),
                parse.headers,
                PlaybackKind.Parsed,
            )
        }
        val root = parseJsonObject(body)
        val data = root["data"] as? JsonObject
        val needsWeb = intOf(root["parse"]) == 1 || intOf(data?.get("parse")) == 1
        val headers = root.jsonHeaders() + parse.headers +
            root.uaHeader() + root.refererHeader()
        if (needsWeb) {
            val webUrl = root.jsonStr("url") ?: data?.jsonStr("url") ?: error("解析结果缺少网页地址")
            throw WebParseRequired(
                url = normalizePlayUrl(webUrl),
                headers = headers,
                userAgent = root.jsonStr("ua"),
            )
        }
        val url = root.playUrl() ?: data?.playUrl() ?: error("解析结果缺少播放地址")
        PlaybackSource(
            url = normalizePlayUrl(url),
            headers = headers,
            kind = PlaybackKind.Parsed,
            skips = parsePlaybackSkips(root["skips"]),
        )
    }

    private fun intOf(element: JsonElement?): Int =
        (element as? JsonPrimitive)?.content?.trim()?.toIntOrNull() ?: 0

    private fun normalizePlayUrl(url: String): String {
        var text = url.trim()
        if (text.startsWith("video://", true)) text = text.substring(8)
        if (text.startsWith("//")) text = "https:$text"
        return proxyNormalize(text)
    }

    /** 站点级超时（TVBox `timeout` 单位：秒），0 表示用全局超时。 */
    private suspend fun getFor(site: SiteConfig, url: String): String {
        val seconds = site.timeout
        if (seconds <= 0) return get(url, site.headers)
        return try {
            withTimeout(seconds * 1000L) { get(url, site.headers) }
        } catch (error: kotlinx.coroutines.TimeoutCancellationException) {
            throw java.io.IOException("请求超时（${seconds}s）")
        }
    }

    /**
     * type 4 站点的 ext：可能是内联 JSON，也可能是 URL（本地/远程）指向的 JSON。
     * 远程内容做 6 小时内存缓存，避免每次分类/详情都重复拉取。
     */
    private suspend fun siteExtend(site: SiteConfig): String? {
        val raw = site.ext?.trim().orEmpty()
        if (raw.isEmpty() || raw.equals("null", true)) return null
        if (raw.startsWith("{") || raw.startsWith("[")) return raw
        val source = if (raw.startsWith("//")) "https:$raw" else raw
        val now = System.currentTimeMillis()
        extCache[source]?.let { (time, value) ->
            if (now - time < EXT_CACHE_MS) return value
        }
        val text = when {
            source.startsWith("http", ignoreCase = true) -> getFor(site, source)
            source.startsWith("file://") -> withContext(Dispatchers.IO) {
                val path = runCatching { java.net.URI(source).path }.getOrNull()
                    ?: source.removePrefix("file://")
                File(path).readText()
            }

            source.startsWith("/") -> withContext(Dispatchers.IO) { File(source).readText() }
            else -> getFor(site, source)
        }
        if (text.isNotBlank()) extCache[source] = now to text
        return text
    }

    private fun base64(text: String): String =
        Base64.Default.encode(text.toByteArray(Charsets.UTF_8))

    private fun apiUrl(site: SiteConfig, query: String): String {
        val base = site.api
        val joiner = if (base.contains("?")) "&" else "?"
        return "$base$joiner$query"
    }

    private suspend fun get(url: String, headers: Map<String, String> = emptyMap()): String =
        getWithFinalUrl(url, headers).second

    private suspend fun getWithFinalUrl(
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): Pair<String, String> =
        suspendCancellableCoroutine { cont ->
            val host = runCatching { java.net.URI(url).host }.getOrNull() ?: url.take(40)
            Diagnostics.log("http", "GET $host")
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
            // 配置级全局 header 打底，站点/解析器的 header 覆盖同名项
            ConfigHeaders.merged(headers).forEach { (name, value) ->
                val resolved = if (name.equals("User-Agent", ignoreCase = true)) {
                    UserAgents.resolve(value) ?: value
                } else {
                    value
                }
                builder.header(name, resolved)
            }
            val call = client.newCall(builder.build())
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    Diagnostics.log("http", "失败 $host：${e.message ?: e.javaClass.simpleName}")
                    if (cont.isActive) cont.resumeWith(Result.failure<Pair<String, String>>(e))
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        response.use {
                            if (!it.isSuccessful) {
                                Diagnostics.log("http", "HTTP ${it.code} $host")
                                if (cont.isActive) {
                                    cont.resumeWith(
                                        Result.failure<Pair<String, String>>(
                                            IOException("HTTP ${it.code}"),
                                        ),
                                    )
                                }
                            } else {
                                val finalUrl = it.request.url.toString()
                                val body = it.body?.string().orEmpty()
                                if (cont.isActive) {
                                    cont.resumeWith(Result.success(finalUrl to body))
                                }
                            }
                        }
                    } catch (error: Throwable) {
                        if (cont.isActive) {
                            cont.resumeWith(Result.failure<Pair<String, String>>(error))
                        }
                    }
                }
            })
        }

    private suspend fun <T> runResult(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: Throwable) {
        Result.failure(error)
    }

    private fun looksLikeJson(raw: String): Boolean {
        val text = raw.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
        return text.startsWith("{") || text.startsWith("[")
    }

    private companion object {
        const val USER_AGENT = "BlinkBox/1.1 (Android TV)"
        const val EXT_CACHE_MS = 6 * 60 * 60 * 1000L
    }
}
