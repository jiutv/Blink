package com.blinkbox.tv.data

import com.blinkbox.tv.model.Category
import com.blinkbox.tv.model.Episode
import com.blinkbox.tv.model.FeedSection
import com.blinkbox.tv.model.FilterGroup
import com.blinkbox.tv.model.FilterValue
import com.blinkbox.tv.model.HomeFeed
import com.blinkbox.tv.model.MediaDetail
import com.blinkbox.tv.model.MediaItem
import com.blinkbox.tv.model.SiteConfig
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/** Spider（type 3）返回 JSON 到 model 的纯映射，与 :spider 传输层解耦。 */
fun spiderRoot(raw: String): JsonObject = tvBoxJson.parseToJsonElement(raw).jsonObject

fun parseSpiderHome(site: SiteConfig, raw: String, vodRaw: String?): HomeFeed {
    val root = spiderRoot(raw)
    val categories = root.spiderArray("class").orEmpty().mapNotNull { element ->
        val obj = element as? JsonObject ?: return@mapNotNull null
        val id = obj.spiderStr("type_id", "typeId") ?: return@mapNotNull null
        Category(id, obj.spiderStr("type_name", "typeName") ?: id, parseSpiderFilters(root, id))
    }
    val homeItems = root.spiderArray("list").orEmpty().mapNotNull { it.toSpiderItem(site) }
    val vodItems = vodRaw?.let { homeRaw ->
        runCatching {
            spiderRoot(homeRaw).spiderArray("list").orEmpty().mapNotNull { it.toSpiderItem(site) }
        }.getOrDefault(emptyList())
    }.orEmpty()
    val items = (homeItems + vodItems).distinctBy { it.id }
    val sections = items.groupBy { it.typeName ?: "推荐" }
        .map { (title, list) -> FeedSection(title, list) }
    return HomeFeed(
        siteKey = site.key,
        siteName = site.name,
        categories = categories,
        sections = sections,
        banner = items.firstOrNull(),
    )
}

internal fun parseSpiderFilters(root: JsonObject, typeId: String): List<FilterGroup> {
    // 标准 TVBox 把 filters 挂在 class[].filters；少数源用根级 filters 映射。
    val element = root["filters"] ?: root.spiderArray("class").orEmpty()
        .filterIsInstance<JsonObject>()
        .firstOrNull { it.spiderStr("type_id") == typeId }
        ?.get("filters")
        ?: return emptyList()
    val groups = when (element) {
        is JsonArray -> element
        is JsonObject -> when (val entry = element[typeId]) {
            is JsonArray -> entry
            is JsonObject -> (entry["value"] as? JsonArray) ?: return emptyList()
            else -> return emptyList()
        }
        else -> return emptyList()
    }
    return groups.mapNotNull { group ->
        val obj = group as? JsonObject ?: return@mapNotNull null
        val key = obj.spiderStr("key") ?: return@mapNotNull null
        val name = obj.spiderStr("name") ?: key
        val values = obj.spiderArray("value").orEmpty().mapNotNull { item ->
            val valueObj = item as? JsonObject ?: return@mapNotNull null
            val valueName = valueObj.spiderStr("n", "name") ?: return@mapNotNull null
            FilterValue(valueName, valueObj.spiderStr("v", "value") ?: "")
        }
        if (values.isEmpty()) null else FilterGroup(key, name, values)
    }
}

fun parseSpiderDetail(site: SiteConfig, raw: String, fallbackId: String): MediaDetail {
    val root = spiderRoot(raw)
    val obj = root.spiderArray("list").orEmpty().firstOrNull() as? JsonObject
        ?: error("Spider 详情为空")
    val item = obj.toSpiderItem(site) ?: MediaItem(
        id = fallbackId,
        name = obj.spiderStr("vod_name", "name") ?: fallbackId,
        siteKey = site.key,
        siteName = site.name,
    )
    val playFrom = obj.spiderStr("vod_play_from")?.split("$$$").orEmpty()
    val playUrl = obj.spiderStr("vod_play_url")?.split("$$$").orEmpty()
    val groups = mutableListOf<String>()
    val episodes = mutableListOf<Episode>()
    playUrl.forEachIndexed { index, block ->
        val group = playFrom.getOrNull(index)?.trim()?.takeIf { it.isNotBlank() }
            ?: "线路${index + 1}"
        groups += group
        block.split("#").forEach { entry ->
            val text = entry.trim()
            if (text.isBlank()) return@forEach
            // 与 FongMi 一致：`名称$地址`，没有 `$` 时整条就是地址；limit=2 避免地址里的 $ 被截断
            val parts = text.split("$", limit = 2)
            val url = if (parts.size > 1) parts[1].trim() else text
            if (url.isBlank()) return@forEach
            val name = if (parts.size > 1) parts[0].trim() else ""
            episodes += Episode(
                name.ifBlank { "第${episodes.size + 1}集" },
                url,
                group,
            )
        }
    }
    return MediaDetail(
        item = item,
        content = obj.spiderStr("vod_content")?.replace(Regex("<[^>]+>"), ""),
        director = obj.spiderStr("vod_director"),
        actors = obj.spiderStr("vod_actor"),
        playGroups = groups.distinct(),
        episodes = episodes,
    )
}

fun JsonElement.toSpiderItem(site: SiteConfig): MediaItem? {
    val obj = this as? JsonObject ?: return null
    val id = obj.spiderStr("vod_id", "id", "vodId") ?: return null
    val name = obj.spiderStr("vod_name", "name") ?: return null
    return MediaItem(
        id = id,
        name = name,
        siteKey = site.key,
        siteName = site.name,
        poster = obj.spiderStr(
            "vod_pic", "pic", "vodPic",
            "vod_pic_url", "vodPicUrl",
            "vod_image", "vodImg",
            "vod_pic_thumb", "vodPicThumb",
            "vod_pic_m", "vodPicM",
        )?.normalizeSpiderImage(site.api),
        remarks = obj.spiderStr("vod_remarks", "remarks"),
        year = obj.spiderStr("vod_year", "year"),
        area = obj.spiderStr("vod_area", "area"),
        typeName = obj.spiderStr("type_name", "typeName"),
        score = obj.spiderStr("vod_score", "score"),
        artSeed = (name.hashCode() and 0x7fffffff) % 97,
    )
}

/** 图片 URL 规范化：补全协议相对/站内相对地址，过滤占位与非法 data: MIME。 */
private fun String.normalizeSpiderImage(api: String = ""): String? {
    val raw = trim()
    if (raw.isBlank()) return null
    val lowered = raw.lowercase()
    if (lowered in INVALID_PIC_PLACEHOLDERS) return null
    if (lowered.startsWith("data:")) {
        if (lowered.startsWith("data:image/")) return raw
        return null
    }
    // 协议相对地址（//img.example.com/a.jpg）补成 https
    if (raw.startsWith("//")) return "https:$raw"
    if (!lowered.startsWith("http://") && !lowered.startsWith("https://") && !lowered.startsWith("file://")) {
        // 站内相对路径：按接口域名补全；补不了才留空让 UI 显示 PosterArt
        if (raw.startsWith("/")) {
            spiderApiOrigin(api)?.let { return it + raw }
        }
        return null
    }
    return raw
}

private fun spiderApiOrigin(api: String): String? = runCatching {
    val uri = java.net.URI(api)
    val scheme = uri.scheme ?: return@runCatching null
    val host = uri.host ?: return@runCatching null
    "$scheme://$host"
}.getOrNull()

private val INVALID_PIC_PLACEHOLDERS = setOf(
    "null", "none", "无", "暂无", "/", "http://", "https://",
    "http://null", "https://null",
)

fun JsonObject.spiderArray(key: String): JsonArray? = this[key] as? JsonArray

internal fun JsonObject.spiderObj(key: String): JsonObject? = this[key] as? JsonObject

internal fun JsonObject.spiderStr(vararg keys: String): String? = keys.firstNotNullOfOrNull { key ->
    val value = this[key] as? JsonPrimitive ?: return@firstNotNullOfOrNull null
    value.content.takeIf { it.isNotBlank() && !it.equals("null", true) }
}

internal fun JsonObject.spiderInt(key: String): Int =
    (this[key] as? JsonPrimitive)?.content?.trim()?.toIntOrNull() ?: 0

internal fun JsonObject.spiderHeaders(): Map<String, String> {
    val out = LinkedHashMap<String, String>(size)
    forEach { (key, value) ->
        val text = (value as? JsonPrimitive)?.content ?: return@forEach
        if (key.isNotBlank() && text.isNotBlank()) out[key] = text
    }
    return out
}
