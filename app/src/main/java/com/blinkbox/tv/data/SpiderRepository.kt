package com.blinkbox.tv.data

import android.os.Bundle
import com.blinkbox.tv.ipc.SpiderProtocol
import com.blinkbox.tv.model.Episode
import com.blinkbox.tv.model.HomeFeed
import com.blinkbox.tv.model.LiveGroup
import com.blinkbox.tv.model.MediaDetail
import com.blinkbox.tv.model.MediaItem
import com.blinkbox.tv.model.PlaybackSource
import com.blinkbox.tv.model.SiteConfig
import com.blinkbox.tv.model.jsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import org.json.JSONObject

/**
 * type 3 Spider 站点的数据入口。
 *
 * 该类只负责：下载 JAR、通过 [SpiderTransport] 调用 :spider 进程、把返回 JSON 交给
 * kernel 的映射函数。不直接加载任何 JAR 类，也不依赖 `com.blinkbox.tv.spider` 包。
 */
class SpiderRepository(
    private val transport: SpiderTransport,
    private val jarStore: JarStore,
) {

    suspend fun home(site: SiteConfig): Result<HomeFeed> {
        val raw = call(site, SpiderProtocol.ACTION_HOME) {
            putBoolean(SpiderProtocol.KEY_FILTER, true)
        }.getOrElse { return Result.failure(it) }
        // TVBox/AVBox 的首页推荐列表来自单独的 homeVod()，drpy2 的 home() 只返回分类。
        // 若 homeContent 本身已经带了推荐列表，就不再额外请求一次，省一个来回。
        val hasHomeItems = runCatching {
            spiderRoot(raw).jsonArray("list").orEmpty().isNotEmpty()
        }.getOrDefault(false)
        val vodRaw = if (hasHomeItems) {
            null
        } else {
            call(site, SpiderProtocol.ACTION_HOME_VOD) {}.getOrNull()
        }
        return runCatching { parseSpiderHome(site, raw, vodRaw) }
    }

    suspend fun category(
        site: SiteConfig,
        typeId: String,
        page: Int,
        extend: Map<String, String> = emptyMap(),
    ): Result<List<MediaItem>> {
        val extendMap = extend.filterValues { it.isNotBlank() }
        val extendJson = if (extendMap.isEmpty()) {
            "{}"
        } else {
            kotlinx.serialization.json.JsonObject(
                extendMap.mapValues { (_, value) -> JsonPrimitive(value) },
            ).toString()
        }
        val raw = call(site, SpiderProtocol.ACTION_CATEGORY) {
            putString(SpiderProtocol.KEY_TID, typeId)
            putString(SpiderProtocol.KEY_PAGE, page.toString())
            putBoolean(SpiderProtocol.KEY_FILTER, extendMap.isNotEmpty())
            putString(SpiderProtocol.KEY_EXTEND_MAP, extendJson)
        }.getOrElse { return Result.failure(it) }
        return runCatching {
            spiderRoot(raw).jsonArray("list").orEmpty().mapNotNull { it.toSpiderItem(site) }
        }
    }

    suspend fun detail(site: SiteConfig, id: String): Result<MediaDetail> {
        val ids = buildJsonArray { add(JsonPrimitive(id)) }.toString()
        val raw = call(site, SpiderProtocol.ACTION_DETAIL) {
            putString(SpiderProtocol.KEY_IDS, ids)
        }.getOrElse { return Result.failure(it) }
        return runCatching { parseSpiderDetail(site, raw, id) }
    }

    suspend fun search(
        site: SiteConfig,
        keyword: String,
        quick: Boolean = false,
    ): Result<List<MediaItem>> {
        val raw = call(site, SpiderProtocol.ACTION_SEARCH) {
            putString(SpiderProtocol.KEY_KEYWORD, keyword)
            putBoolean(SpiderProtocol.KEY_QUICK, quick)
        }.getOrElse { return Result.failure(it) }
        return runCatching {
            spiderRoot(raw).jsonArray("list").orEmpty().mapNotNull { it.toSpiderItem(site) }
        }
    }

    suspend fun player(
        site: SiteConfig,
        episode: Episode,
        flags: List<String> = emptyList(),
    ): Result<PlaybackSource> {
        val vip = buildJsonArray { flags.forEach { add(JsonPrimitive(it)) } }.toString()
        val raw = call(site, SpiderProtocol.ACTION_PLAYER) {
            putString(SpiderProtocol.KEY_FLAG, episode.group)
            putString(SpiderProtocol.KEY_URL, episode.url)
            putString(SpiderProtocol.KEY_VIP_FLAGS, vip)
        }.getOrElse { return Result.failure(it) }
        return runCatching {
            mapSpiderPlayback(
                episode = episode,
                raw = raw,
                normalizeUrl = { com.github.catvod.Proxy.normalize(it) },
                isVideo = { url -> spiderSaysVideo(site, url) },
            )
        }
    }

    /** 对齐 AVBox：只有 JAR 声明 manualVideoCheck 时才调用 isVideoFormat 判定直链。 */
    private suspend fun spiderSaysVideo(site: SiteConfig, url: String): Boolean =
        manualVideoCheck(site) && isVideoFormat(site, url)

    /** 把净化后的 m3u8 交给 :spider 进程的 /proxyM3u8 槽位，返回槽位 key。 */
    suspend fun putM3u8(content: String): Result<String> =
        transport.callUtility(SpiderProtocol.ACTION_PUT_M3U8) {
            putString(SpiderProtocol.KEY_M3U8_CONTENT, content)
        }.mapCatching { it.trim().ifBlank { error("m3u8 槽位 key 为空") } }

    /** 直播 spider：调用 liveContent 返回 m3u/txt/JSON 文本。 */
    suspend fun live(group: LiveGroup): Result<String> {
        val api = group.spiderApi?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalArgumentException("直播源缺少 api"))
        val site = SiteConfig(
            key = "live:${group.name}:$api",
            name = group.name,
            type = 3,
            api = api,
            ext = group.spiderExt,
            jar = group.spiderJar,
            headers = group.headers,
        )
        return call(site, SpiderProtocol.ACTION_LIVE) {
            putString(SpiderProtocol.KEY_URL, "")
        }
    }

    /** 站点自定义 action 列表/动作入口。 */
    suspend fun action(site: SiteConfig, actionValue: String): Result<String> =
        call(site, SpiderProtocol.ACTION_ACTION) {
            putString(SpiderProtocol.KEY_ACTION_VALUE, actionValue)
        }

    /** JAR 自带的播放地址嗅探判定。 */
    suspend fun isVideoFormat(site: SiteConfig, url: String): Boolean =
        call(site, SpiderProtocol.ACTION_IS_VIDEO) {
            putString(SpiderProtocol.KEY_URL, url)
        }.mapCatching { it.trim().toBoolean() }.getOrDefault(false)

    suspend fun manualVideoCheck(site: SiteConfig): Boolean =
        call(site, SpiderProtocol.ACTION_MANUAL_VIDEO_CHECK) {}
            .mapCatching { it.trim().toBoolean() }
            .getOrDefault(false)

    /** 配置 jxs 的 JSON 解析器，对应 JAR 内 `com.github.catvod.parser.Json<key>`。 */
    suspend fun jsonExt(
        site: SiteConfig,
        key: String,
        jxs: Map<String, String>,
        url: String,
    ): Result<String> = call(site, SpiderProtocol.ACTION_JSON_EXT) {
        putString(SpiderProtocol.KEY_PARSER_KEY, key)
        putString(SpiderProtocol.KEY_JXS, JSONObject(jxs).toString())
        putString(SpiderProtocol.KEY_URL, url)
    }

    /** 配置 jx 的混合解析器，对应 JAR 内 `com.github.catvod.parser.Mix<key>`。 */
    suspend fun jsonExtMix(
        site: SiteConfig,
        flag: String,
        key: String,
        name: String,
        jxs: Map<String, Map<String, String>>,
        url: String,
    ): Result<String> = call(site, SpiderProtocol.ACTION_JSON_EXT_MIX) {
        putString(SpiderProtocol.KEY_PARSER_KEY, key)
        putString(SpiderProtocol.KEY_MIX_FLAG, flag)
        putString(SpiderProtocol.KEY_NAME, name)
        putString(SpiderProtocol.KEY_JXS, JSONObject(jxs).toString())
        putString(SpiderProtocol.KEY_URL, url)
    }

    private suspend fun call(
        site: SiteConfig,
        action: String,
        configure: Bundle.() -> Unit,
    ): Result<String> {
        if (!site.isSpider) return Result.failure(IllegalStateException("不是 Spider 站点"))
        if (site.isPySource) {
            // Python 源需要 Chaquo + pyramid 运行时；当前版本为 GPL-3.0，
            // 不引入 AGPL 组件，因此只做识别并给出明确提示，不下载/加载任何 JAR。
            val message = "「${site.name}」是 Python 脚本源，当前版本未内置 Python 运行时，暂不可用"
            Diagnostics.log("spider", message)
            return Result.failure(UnsupportedOperationException(message))
        }
        if (site.isJsSource) {
            val result = transport.call(
                jarPath = site.jar.orEmpty(),
                api = site.api,
                extend = site.ext.orEmpty(),
                action = action,
                configure = {
                    putString(SpiderProtocol.KEY_SITE_KEY, site.key)
                    configure()
                },
                timeoutMs = JS_TIMEOUT_MS,
            )
            result.onFailure {
                Diagnostics.log("spider", "${site.name} JS $action 失败：${it.message}")
            }
            if (result.isSuccess && result.getOrNull().orEmpty().isBlank()) {
                Diagnostics.log("spider", "${site.name} JS $action 返回空数据（脚本内部异常或未实现）")
            }
            return result
        }
        val jar = jarStore.ensure(site).getOrElse {
            Diagnostics.log("spider", "${site.name} JAR 失败：${it.message}")
            return Result.failure(it)
        }
        return transport.call(
            jarPath = jar.path,
            sha256 = jar.sha256,
            api = site.api,
            extend = site.ext.orEmpty(),
            action = action,
            configure = {
                // 缺少 siteKey 时 :spider 进程无法建立按站点的缓存目录，JAR 会直接初始化失败
                putString(SpiderProtocol.KEY_SITE_KEY, site.key)
                configure()
            },
        ).onFailure {
            val msg = it.message.orEmpty()
            when {
                SpiderProtocol.isDisabledMessage(msg) -> {
                    Diagnostics.log("spider", "${site.name} JAR 本次不可用，稍后自动重试 $action")
                }
                SpiderProtocol.isIncompatibleMessage(msg) -> {
                    Diagnostics.log(
                        "spider",
                        "${site.name} JAR 本次加载失败（不做永久熔断，会自动重试）：${msg.take(400)}",
                    )
                }
                else -> {
                    Diagnostics.log("spider", "${site.name} $action 失败：$msg")
                }
            }
        }
    }

    private companion object {
        /** JS 源首次初始化需要下载脚本并建 QuickJS 上下文，给足时间。 */
        const val JS_TIMEOUT_MS = 45_000L
    }
}
