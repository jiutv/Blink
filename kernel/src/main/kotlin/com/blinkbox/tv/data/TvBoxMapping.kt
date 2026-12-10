package com.blinkbox.tv.data

import com.blinkbox.tv.model.Category
import com.blinkbox.tv.model.CategoryPage
import com.blinkbox.tv.model.Episode
import com.blinkbox.tv.model.FeedSection
import com.blinkbox.tv.model.FilterGroup
import com.blinkbox.tv.model.FilterValue
import com.blinkbox.tv.model.HomeFeed
import com.blinkbox.tv.model.MediaDetail
import com.blinkbox.tv.model.MediaItem
import com.blinkbox.tv.model.SiteConfig
import com.blinkbox.tv.model.jsonArray
import com.blinkbox.tv.model.jsonStr
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser

/** TvBox 接口共用的一份宽松 JSON 解析器。 */
internal val tvBoxJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    allowTrailingComma = true
}

internal fun parseJsonObject(raw: String): JsonObject =
    tvBoxJson.parseToJsonElement(raw).jsonObject

/** TVBox type 0 的 XML 接口。 */
internal fun parseXml(raw: String): Document =
    Jsoup.parse(raw, "", Parser.xmlParser())

internal fun homeFromXml(site: SiteConfig, raw: String): HomeFeed {
    val doc = parseXml(raw)
    val categories = doc.select("class ty").mapNotNull { element ->
        val id = element.attr("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
        Category(id, element.text().ifBlank { id })
    }
    val items = doc.select("list video").mapNotNull { xmlItem(site, it) }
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

internal fun homeFromExt(site: SiteConfig, ext: String): HomeFeed =
    buildHome(site, parseJsonObject(ext))

internal fun homeFromJson(site: SiteConfig, raw: String): HomeFeed =
    buildHome(site, parseJsonObject(raw))

internal fun buildHome(site: SiteConfig, root: JsonObject): HomeFeed {
    val categories = root.jsonArray("class").orEmpty().mapNotNull { element ->
        val obj = element as? JsonObject ?: return@mapNotNull null
        val id = obj.jsonStr("type_id", "typeId") ?: return@mapNotNull null
        val name = obj.jsonStr("type_name", "typeName") ?: id
        Category(id, name, parseFilters(root, id))
    }
    val items = root.jsonArray("list").orEmpty().mapNotNull { it.toItem(site) }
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

internal fun parseFilters(root: JsonObject, typeId: String): List<FilterGroup> {
    val element = root["filters"] ?: return emptyList()
    val groups = when (element) {
        is JsonArray -> element
        is JsonObject -> when (val entry = element[typeId]) {
            is JsonArray -> entry
            is JsonObject -> (entry["value"] as? JsonArray) ?: return emptyList()
            else -> return emptyList()
        }
        else -> return emptyList()
    }
    return groups.mapNotNull { element ->
        val obj = element as? JsonObject ?: return@mapNotNull null
        val key = obj.jsonStr("key") ?: return@mapNotNull null
        val name = obj.jsonStr("name") ?: key
        val values = obj.jsonArray("value").orEmpty().mapNotNull { item ->
            val valueObj = item as? JsonObject ?: return@mapNotNull null
            val valueName = valueObj.jsonStr("n", "name") ?: return@mapNotNull null
            FilterValue(valueName, valueObj.jsonStr("v", "value") ?: "")
        }
        if (values.isEmpty()) null else FilterGroup(key, name, values)
    }
}

internal fun categoryFromJson(site: SiteConfig, raw: String, typeId: String): CategoryPage {
    val root = parseJsonObject(raw)
    val items = root.jsonArray("list").orEmpty().mapNotNull { it.toItem(site) }
    // TVBox 接口通常返回 pagecount / total，用于判断是否还有下一页
    val pageCount = root.jsonStr("pagecount")?.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val total = root.jsonStr("total")?.toIntOrNull()?.coerceAtLeast(0) ?: 0
    return CategoryPage(items, parseFilters(root, typeId), pageCount, total)
}

internal fun categoryFromXml(site: SiteConfig, raw: String): CategoryPage {
    val doc = parseXml(raw)
    val items = doc.select("list video").mapNotNull { xmlItem(site, it) }
    val list = doc.selectFirst("list")
    val pageCount = list?.attr("pagecount")?.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val total = list?.attr("recordcount")?.toIntOrNull()?.coerceAtLeast(0) ?: 0
    return CategoryPage(items, emptyList(), pageCount, total)
}

internal fun detailFromJson(site: SiteConfig, raw: String): MediaDetail {
    val root = parseJsonObject(raw)
    val obj = root.jsonArray("list").orEmpty().firstOrNull() as? JsonObject
        ?: error("详情为空")
    val item = obj.toItem(site) ?: error("详情缺少片名或 ID")
    val playFrom = obj.jsonStr("vod_play_from")?.split("$$$").orEmpty()
    val playUrl = obj.jsonStr("vod_play_url")?.split("$$$").orEmpty()
    val groups = mutableListOf<String>()
    val episodes = mutableListOf<Episode>()
    playUrl.forEachIndexed { index, block ->
        val group = playFrom.getOrNull(index)?.trim()?.takeIf { it.isNotBlank() }
            ?: "线路${index + 1}"
        groups += group
        block.split("#").forEach { entry ->
            val text = entry.trim()
            if (text.isBlank()) return@forEach
            // `名称$地址`；没有 $ 时整条就是地址（FongMi Flag.setEpisodes）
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
    if (episodes.isEmpty()) error("该内容没有可播放线路")
    return MediaDetail(
        item = item,
        content = obj.jsonStr("vod_content")?.replace(Regex("<[^>]+>"), ""),
        director = obj.jsonStr("vod_director"),
        actors = obj.jsonStr("vod_actor"),
        playGroups = groups.distinct(),
        episodes = episodes,
    )
}

internal fun detailFromXml(site: SiteConfig, raw: String): MediaDetail {
    val doc = parseXml(raw)
    val video = doc.selectFirst("list video") ?: doc.selectFirst("video")
        ?: error("详情为空")
    val item = xmlItem(site, video) ?: error("详情缺少片名或 ID")
    val groups = mutableListOf<String>()
    val episodes = mutableListOf<Episode>()
    video.select("dl dd").forEachIndexed { index, dd ->
        // 与 TVBox 保持一致：线路名取 dd 的 flag（JSON 源则是 vod_play_from），
        // flag 缺失时才退到 dt 文本，最后才用序号兜底
        val group = dd.attr("flag").trim().takeIf { it.isNotBlank() }
            ?: dd.lineNameOrNull()
            ?: "线路${index + 1}"
        groups += group
        dd.text().split("#").forEach { entry ->
            val text = entry.trim()
            if (text.isBlank()) return@forEach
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
    if (episodes.isEmpty()) error("该内容没有可播放线路")
    return MediaDetail(
        item = item,
        content = video.selectFirst("des")?.text()?.replace(Regex("<[^>]+>"), ""),
        director = video.selectFirst("director")?.text()?.takeIf { it.isNotBlank() },
        actors = video.selectFirst("actor")?.text()?.takeIf { it.isNotBlank() },
        playGroups = groups.distinct(),
        episodes = episodes,
    )
}

internal fun searchFromJson(site: SiteConfig, raw: String): List<MediaItem> =
    parseJsonObject(raw).jsonArray("list").orEmpty().mapNotNull { it.toItem(site) }

internal fun xmlItem(site: SiteConfig, element: Element): MediaItem? {
    val id = element.selectFirst("id")?.text()?.trim().orEmpty()
    if (id.isBlank()) return null
    val name = element.selectFirst("title")?.text()?.trim().orEmpty().ifBlank { id }
    return MediaItem(
        id = id,
        name = name,
        siteKey = site.key,
        siteName = site.name,
        poster = element.selectFirst("pic")?.text()?.trim()?.takeIf { it.isNotBlank() },
        remarks = element.selectFirst("note")?.text()?.trim()?.takeIf { it.isNotBlank() }
            ?: element.selectFirst("state")?.text()?.trim()?.takeIf { it.isNotBlank() },
        year = element.selectFirst("year")?.text()?.trim()?.takeIf { it.isNotBlank() },
        area = element.selectFirst("area")?.text()?.trim()?.takeIf { it.isNotBlank() },
        typeName = element.selectFirst("type")?.text()?.trim()?.takeIf { it.isNotBlank() },
        score = element.selectFirst("score")?.text()?.trim()?.takeIf { it.isNotBlank() }
            ?: element.selectFirst("rating")?.text()?.trim()?.takeIf { it.isNotBlank() },
        artSeed = name.hashCode().and(0x7fffffff) % 97,
    )
}

internal fun JsonElement.toItem(site: SiteConfig): MediaItem? {
    val obj = this as? JsonObject ?: return null
    val id = obj.jsonStr("vod_id", "id", "vodId") ?: return null
    val name = obj.jsonStr("vod_name", "name") ?: return null
    val typeName = obj.jsonStr("type_name", "typeName")
    return MediaItem(
        id = id,
        name = name,
        siteKey = site.key,
        siteName = site.name,
        poster = obj.jsonStr(
            "vod_pic", "pic", "vodPic",
            "vod_pic_url", "vodPicUrl",
            "vod_image", "vodImg",
            "vod_pic_thumb", "vodPicThumb",
            "vod_pic_m", "vodPicM",
        )?.normalizeImage(),
        remarks = obj.jsonStr("vod_remarks", "remarks"),
        year = obj.jsonStr("vod_year", "year"),
        area = obj.jsonStr("vod_area", "area"),
        typeName = typeName,
        score = obj.jsonStr("vod_score", "score"),
        artSeed = (name.hashCode() and 0x7fffffff) % 97,
    )
}

private fun String.normalizeImage(): String? {
    val raw = trim()
    if (raw.isBlank()) return null
    val lowered = raw.lowercase()
    if (lowered in INVALID_PIC_PLACEHOLDERS) return null
    if (lowered.startsWith("data:")) {
        if (lowered.startsWith("data:image/")) return raw
        return null
    }
    if (!lowered.startsWith("http://") && !lowered.startsWith("https://") && !lowered.startsWith("file://")) {
        return null
    }
    return raw
}

private val INVALID_PIC_PLACEHOLDERS = setOf(
    "null", "none", "无", "暂无", "/", "http://", "https://",
    "http://null", "https://null",
)

internal fun JsonObject.uaHeader(): Map<String, String> =
    jsonStr("user-agent", "userAgent", "ua")
        ?.takeIf { it.isNotBlank() }
        ?.let { mapOf("User-Agent" to it) }
        .orEmpty()

internal fun JsonObject.refererHeader(): Map<String, String> =
    jsonStr("referer", "referrer")
        ?.takeIf { it.isNotBlank() }
        ?.let { mapOf("Referer" to it) }
        .orEmpty()

internal fun JsonObject.playUrl(): String? {
    val keys = listOf("url", "video", "src", "playUrl")
    for (key in keys) {
        when (val value = this[key]) {
            is JsonPrimitive -> value.content.takeIf { it.startsWith("http", true) || it.startsWith("//") }
                ?.let { return it }
            is JsonArray -> value.firstNotNullOfOrNull { item ->
                (item as? JsonPrimitive)?.content?.takeIf {
                    it.startsWith("http", true) || it.startsWith("//")
                }
            }?.let { return it }
            else -> Unit
        }
    }
    return (this["data"] as? JsonObject)?.playUrl()
}

/**
 * 解析 XML 详情里的线路名：
 * 1. 同一 dl 内、当前 dd 前面最近的 dt；
 * 2. dl 外面紧邻的 dt（部分源的结构）；
 * 3. 父级只有一个 dt 时才用它，避免多线路被第一个 dt 覆盖。
 */
private fun Element.lineNameOrNull(): String? {
    var node = previousElementSibling()
    while (node != null) {
        if (node.tagName().equals("dt", true)) {
            node.text().trim().takeIf { it.isNotBlank() }?.let { return it }
        }
        node = node.previousElementSibling()
    }
    parent()?.previousElementSibling()
        ?.takeIf { it.tagName().equals("dt", true) }
        ?.text()?.trim()?.takeIf { it.isNotBlank() }
        ?.let { return it }
    val siblings = parent()?.select("dt").orEmpty()
    return siblings.singleOrNull()?.text()?.trim()?.takeIf { it.isNotBlank() }
}
