package com.blinkbox.tv.data

import com.github.catvod.net.OkHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.Request

/**
 * 一条弹幕在播放时间轴上的位置与样式。
 *
 * mode 对齐 B 站：1~3 滚动，4 底部，5 顶部，6 逆向滚动。
 */
data class DanmakuItem(
    val timeMs: Long,
    val text: String,
    val mode: Int = 1,
    val color: Int = 0xFFFFFF,
    val size: Float = 25f,
)

/**
 * 拉取并解析弹幕。
 *
 * 兼容三种常见格式：
 * - B 站 JSON：`{"data":[{"progress":1234,"mode":1,"color":16777215,"content":"..."}]}`
 * - 通用 JSON 数组：`[{"time":1.2,"text":"..."}]`
 * - B 站 XML：`<d p="time,mode,size,color,...">text</d>`
 */
object DanmakuLoader {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun load(url: String): Result<List<DanmakuItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Referer", refererOf(url))
                .build()
            OkHttp.client().newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("弹幕接口返回 ${response.code}")
                parse(response.body?.string().orEmpty())
            }
        }
    }

    fun parse(body: String): List<DanmakuItem> {
        val text = body.trim()
        if (text.isEmpty()) return emptyList()
        if (text.startsWith("{") || text.startsWith("[")) {
            runCatching { parseJson(text) }.getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?.let { return it }
        }
        if (text.contains("<d ")) {
            parseXml(text).takeIf { it.isNotEmpty() }?.let { return it }
        }
        return parseLines(text)
    }

    private fun parseJson(text: String): List<DanmakuItem> {
        val root = json.parseToJsonElement(text)
        val array = when (root) {
            is JsonArray -> root
            is JsonObject -> (root["data"] as? JsonArray)
                ?: (root["danmaku"] as? JsonArray)
                ?: (root["comments"] as? JsonArray)
            else -> null
        } ?: return emptyList()
        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val content = obj.text("content", "text", "m") ?: return@mapNotNull null
            // progress / timeMs 是毫秒；time / t 按秒处理（B 站 XML 的 p[0] 也是秒）
            val millis = obj.long("progress") ?: obj.long("timeMs")
            val seconds = obj.double("time", "t")
            val timeMs = millis ?: seconds?.let { (it * 1000).toLong() } ?: return@mapNotNull null
            DanmakuItem(
                timeMs = timeMs,
                text = content,
                mode = obj.int("mode", "type") ?: 1,
                color = obj.int("color") ?: 0xFFFFFF,
                size = obj.double("fontsize", "size")?.toFloat() ?: 25f,
            )
        }
    }

    private val XML = Regex("""<d\s+p="([^"]*)"[^>]*>([\s\S]*?)</d>""")

    private fun parseXml(text: String): List<DanmakuItem> = XML.findAll(text).mapNotNull { match ->
        val params = match.groupValues[1].split(',')
        if (params.size < 4) return@mapNotNull null
        val content = match.groupValues[2]
            .replace("&lt;", "<").replace("&gt;", ">")
            .replace("&amp;", "&").replace("&quot;", "\"")
        if (content.isBlank()) return@mapNotNull null
        DanmakuItem(
            timeMs = (params[0].toDoubleOrNull() ?: return@mapNotNull null).times(1000).toLong(),
            text = content,
            mode = params[1].toIntOrNull() ?: 1,
            color = params[3].toIntOrNull() ?: 0xFFFFFF,
            size = params[2].toFloatOrNull() ?: 25f,
        )
    }.toList()

    private val LINE = Regex("""^\s*([\d.]+)\s*[,，]\s*(.+?)\s*$""")

    private fun parseLines(text: String): List<DanmakuItem> = text.lineSequence().mapNotNull { line ->
        val match = LINE.find(line) ?: return@mapNotNull null
        val seconds = match.groupValues[1].toDoubleOrNull() ?: return@mapNotNull null
        DanmakuItem(timeMs = (seconds * 1000).toLong(), text = match.groupValues[2])
    }.toList()

    private fun JsonObject.text(vararg keys: String): String? = keys.firstNotNullOfOrNull { key ->
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun JsonObject.long(key: String): Long? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.toLongOrNull()

    private fun JsonObject.double(vararg keys: String): Double? = keys.firstNotNullOfOrNull { key ->
        (this[key] as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()
    }

    private fun JsonObject.int(vararg keys: String): Int? = keys.firstNotNullOfOrNull { key ->
        (this[key] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
    }

    private fun refererOf(url: String): String = runCatching {
        val uri = java.net.URI(url)
        "${uri.scheme}://${uri.host}/"
    }.getOrDefault(url)

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 12; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
}
