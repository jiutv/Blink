package com.blinkbox.tv.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

/**
 * TvBox / Spider 配置共用的宽松 JSON 读取。
 *
 * 这是全仓唯一实现：新增解析代码请复用，不要再写私有 `str/array/int/headerMap`。
 */

private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    allowTrailingComma = true
}

fun JsonObject.jsonObj(key: String): JsonObject? = this[key] as? JsonObject

fun JsonObject.jsonArray(key: String): JsonArray? = this[key] as? JsonArray

/** 依次取第一个非空、且不是字符串 `"null"` 的值。 */
fun JsonObject.jsonStr(vararg keys: String): String? = keys.firstNotNullOfOrNull { key ->
    val value = this[key] as? JsonPrimitive ?: return@firstNotNullOfOrNull null
    value.content.takeIf { it.isNotBlank() && !it.equals("null", true) }
}

fun JsonObject.jsonInt(vararg keys: String): Int? = keys.firstNotNullOfOrNull { key ->
    val value = this[key] as? JsonPrimitive ?: return@firstNotNullOfOrNull null
    value.intOrNull ?: value.content.toIntOrNull()
}

/**
 * 读取 `header` / `headers`：既支持对象，也支持 JSON 字符串。
 * 空值、含换行的键值会被丢弃，避免把非法 header 透传给播放器。
 */
fun JsonObject.jsonHeaders(
    vararg keys: String = arrayOf("header", "headers"),
): Map<String, String> {
    val value = keys.firstNotNullOfOrNull { key -> this[key]?.takeIf { it != JsonNull } }
        ?: return emptyMap()
    val obj = when (value) {
        is JsonObject -> value
        is JsonPrimitive -> runCatching {
            json.parseToJsonElement(value.content).jsonObject
        }.getOrNull()
        else -> null
    } ?: return emptyMap()
    return obj.jsonStringMap()
}

/** 把 JSON 对象自身的字符串键值转成 map，过滤空值与换行。 */
fun JsonObject.jsonStringMap(): Map<String, String> {
    val out = LinkedHashMap<String, String>(size)
    forEach { (name, element) ->
        val text = (element as? JsonPrimitive)?.content ?: return@forEach
        if (name.isBlank() || text.isBlank()) return@forEach
        if (name.contains('\n') || name.contains('\r')) return@forEach
        if (text.contains('\n') || text.contains('\r')) return@forEach
        out[name] = text
    }
    return out
}
