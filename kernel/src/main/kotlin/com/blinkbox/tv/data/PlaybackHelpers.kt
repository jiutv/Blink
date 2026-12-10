package com.blinkbox.tv.data

import com.blinkbox.tv.model.ParseConfig
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.io.encoding.Base64

/**
 * TVBox 的推送链接：`push://<真实地址>`；
 * 部分配置还会把请求头编码在 `@Headers=<urlencoded json>@` 里。
 */
internal fun extractPush(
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

internal fun webParseUrl(parse: ParseConfig, videoUrl: String): String {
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
internal fun extUrl(parse: ParseConfig): String {
    val ext = parse.ext?.takeIf { it.isNotBlank() && it != "{}" && it != "null" }
        ?: return parse.url
    val index = parse.url.indexOf('?')
    if (index < 0) return parse.url
    val encoded = Base64.UrlSafe.encode(ext.toByteArray(Charsets.UTF_8))
    return parse.url.substring(0, index + 1) + "cat_ext=" + encoded +
        "&" + parse.url.substring(index + 1)
}

/** FongMi Parse.mixMap()：解析接口的 type/ext/url 描述。 */
internal fun mixMap(parse: ParseConfig): Map<String, String> = linkedMapOf(
    "type" to parse.type.toString(),
    "ext" to (parse.ext ?: "{}"),
    "url" to parse.url,
)

internal fun JsonObject.jarUrl(): String? {
    val direct = (this["url"] as? JsonPrimitive)?.content?.trim()
    if (!direct.isNullOrBlank() && direct != "null") return direct
    return ((this["data"] as? JsonObject)?.get("url") as? JsonPrimitive)
        ?.content?.trim()?.takeIf { it.isNotBlank() }
}

/** HLS 播放列表（.m3u8/.m3u），忽略 query 与 fragment。 */
fun isM3u8Url(url: String?): Boolean {
    if (url == null) return false
    val path = url.substringBefore('?').substringBefore('#').lowercase()
    return path.endsWith(".m3u8") || path.endsWith(".m3u")
}

/**
 * JAR 返回地址的通用归一化：剥离 `video://` 并补全协议相对地址。
 * @return 归一化后的地址，以及是否要求走解析（`video://`）
 */
internal fun normalizeJarVideoUrl(raw: String): Pair<String, Boolean> {
    var url = raw.trim()
    var needsParse = false
    if (url.startsWith("video://", ignoreCase = true)) {
        url = url.substring("video://".length)
        needsParse = true
    }
    if (url.startsWith("//")) url = "https:$url"
    return url to needsParse
}


internal fun looksDirect(url: String): Boolean {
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
