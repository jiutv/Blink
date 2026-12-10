package com.blinkbox.tv.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

enum class PlaybackKind {
    Direct,
    Parsed,
}

/** JAR 播放结果里的 `drm` 字段（对齐 FongMi `Drm`）。 */
data class PlaybackDrm(
    val key: String,
    val type: String,
    val header: Map<String, String> = emptyMap(),
    val forceKey: Boolean = false,
)

/**
 * JAR 播放结果里的 `timeshift` 字段（对齐 FongMi `Timeshift`）。
 *
 * `url` 是包含 `{time}` 占位符的回看地址模板，
 * `start` / `window` 都是毫秒时间戳，`window` 为可回看时长。
 */
data class PlaybackTimeshift(
    val url: String,
    val start: Long,
    val window: Long,
) {

    fun isValid(now: Long): Boolean =
        hasTimePlaceholder() && start > 0L && start < now && window > 0L

    fun startAt(now: Long): Long = maxOf(start, now - window)

    fun urlAt(time: Long): String =
        url.replace("%7Btime%7D", time.toString(), ignoreCase = true)
            .replace("{time}", time.toString(), ignoreCase = true)

    private fun hasTimePlaceholder(): Boolean =
        url.contains("{time}", ignoreCase = true) ||
            url.contains("%7Btime%7D", ignoreCase = true)
}

data class PlaybackSource(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val kind: PlaybackKind = PlaybackKind.Direct,
    val drm: PlaybackDrm? = null,
    val timeshift: PlaybackTimeshift? = null,
    /** JAR 在 playerContent 里返回的弹幕地址，缺省时回落到配置根级的 danmaku 模板。 */
    val danmakuUrl: String? = null,
    /** 播放结果里的 `skips`：片头 / 中段 / 片尾片段（对齐 FongMi SkipSegment）。 */
    val skips: List<PlaybackSkip> = emptyList(),
)

/**
 * 播放结果里的一个可跳过片段。
 *
 * - `type=opening`：片头，通常 `start=0`；
 * - `type=middle`：中段（广告等），命中后直接 seek 到 `end`；
 * - `type=ending`：片尾，`end=null` 表示一直到视频结束。
 */
data class PlaybackSkip(
    val type: String,
    val start: Long,
    val end: Long? = null,
) {

    val isOpening: Boolean get() = type == "opening"

    val isMiddle: Boolean get() = type == "middle"

    val isEnding: Boolean get() = type == "ending"

    fun isToEnd(): Boolean = end == null

    fun isValid(): Boolean {
        if (start < 0L || (!isOpening && !isMiddle && !isEnding)) return false
        return if (isToEnd()) isEnding && start > 0L else (end ?: 0L) > start
    }

    fun contains(positionMs: Long): Boolean =
        isValid() && positionMs >= start && (isToEnd() || positionMs < (end ?: 0L))
}

/** 从 playerContent / 解析接口返回的 `skips` 数组里解析片段，无效项直接丢弃。 */
fun parsePlaybackSkips(element: JsonElement?): List<PlaybackSkip> {
    val array = element as? JsonArray ?: return emptyList()
    return array.mapNotNull { item ->
        val obj = item as? JsonObject ?: return@mapNotNull null
        val type = obj.text("type")?.lowercase() ?: return@mapNotNull null
        val start = obj.long("start") ?: return@mapNotNull null
        PlaybackSkip(type = type, start = start, end = obj.long("end"))
            .takeIf { it.isValid() }
    }
}

/** 从 JAR 返回的播放 JSON 中读取 `drm`，字段缺失或无效时返回 null。 */
fun JsonObject.toPlaybackDrm(): PlaybackDrm? {
    val node = this["drm"] as? JsonObject ?: return null
    val key = node.text("key").orEmpty()
    val type = node.text("type").orEmpty()
    if (key.isBlank() && type.isBlank()) return null
    return PlaybackDrm(
        key = key,
        type = type,
        header = node.headerMap(),
        forceKey = node.text("forceKey")?.toBoolean() ?: false,
    )
}

/** 从 JAR 返回的播放 JSON 中读取 `timeshift`，字段缺失或无效时返回 null。 */
fun JsonObject.toPlaybackTimeshift(): PlaybackTimeshift? {
    val node = this["timeshift"] as? JsonObject ?: return null
    val url = node.text("url")?.trim().orEmpty()
    if (url.isBlank()) return null
    return PlaybackTimeshift(
        url = url,
        start = node.text("start")?.toLongOrNull() ?: 0L,
        window = node.text("window")?.toLongOrNull() ?: 0L,
    )
}

private fun JsonObject.text(key: String): String? =
    (this[key] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }

private fun JsonObject.long(key: String): Long? =
    (this[key] as? JsonPrimitive)?.content?.trim()?.toLongOrNull()

private fun JsonObject.headerMap(): Map<String, String> {
    val value = this["header"] ?: this["headers"] ?: return emptyMap()
    return runCatching {
        when (value) {
            is JsonObject -> value.primitiveMap()
            is JsonPrimitive -> Json.parseToJsonElement(value.content).jsonObject.primitiveMap()
            else -> emptyMap()
        }
    }.getOrDefault(emptyMap())
}

private fun JsonObject.primitiveMap(): Map<String, String> = buildMap {
    // 显式限定外层 JsonObject，否则 forEach 会绑定到 buildMap 的空构造器上
    this@primitiveMap.forEach { (key, element) ->
        val text = (element as? JsonPrimitive)?.content ?: return@forEach
        if (key.isNotBlank() && text.isNotBlank()) put(key, text)
    }
}
