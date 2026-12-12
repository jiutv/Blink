package com.blinkbox.tv.data

import com.blinkbox.tv.model.ConfigSource
import com.blinkbox.tv.model.HomeFeed
import com.blinkbox.tv.model.MediaItem
import com.blinkbox.tv.model.SiteConfig
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Collections

/**
 * 「站点检测」执行器：按首页 → 分类 → 搜索 → 详情的真实链路打一遍。
 *
 * 请求经 [TvBoxApi.trace] 回报完整地址（含重定向后）、状态码、耗时与响应预览，
 * 失败时给出阶段与处置建议。使用独立的 TvBoxApi 实例，不影响主流程请求。
 */
class SiteProbeRunner(
    private val configRepository: ConfigRepository,
    private val spiderRepository: SpiderRepository,
) {

    private val api = TvBoxApi({ com.github.catvod.Proxy.normalize(it) })
    private val traces = Collections.synchronizedList(mutableListOf<HttpTrace>())

    init {
        api.trace = { traces.add(it) }
    }

    /** 检测一个配置源：只拉取 + 解析，不写缓存、不改 hosts。 */
    suspend fun probeSource(source: ConfigSource, onProgress: (String) -> Unit = {}): ProbeReport {
        val startedAt = System.currentTimeMillis()
        val label = source.name.ifBlank { source.url.substringAfterLast('/').ifBlank { source.url } }
        onProgress("拉取配置源…")
        val inspection = configRepository.inspect(source.url, isLive = source.type == "live")
        val error = inspection.error
        val content = inspection.siteCount + inspection.liveCount + inspection.parseCount
        val kind = when {
            error != null -> ProbeRules.classify(error, inspection.code)
            content == 0 && inspection.depotLineCount == 0 -> FailKind.EMPTY
            else -> FailKind.NONE
        }
        val status = when {
            error != null -> ProbeStatus.FAIL
            kind == FailKind.EMPTY -> ProbeStatus.WARN
            else -> ProbeStatus.OK
        }
        val note = when {
            error != null -> ProbeRules.readError(error).second
            inspection.depotLineCount > 0 -> "配置仓有 ${inspection.depotLineCount} 条线路，需在配置管理里选线路"
            else -> "站点 ${inspection.siteCount} · 直播 ${inspection.liveCount} · 解析 ${inspection.parseCount}"
        }
        val exchange = ProbeExchange(
            url = inspection.resolvedUrl,
            code = inspection.code,
            costMs = inspection.costMs,
            bytes = inspection.bytes,
            bodyPreview = inspection.preview,
            errorClass = error?.javaClass?.simpleName.orEmpty(),
            errorMessage = ProbeRules.readError(error).second,
        )
        return ProbeReport(
            title = label,
            subtitle = if (source.type == "live") "直播源" else "点播源",
            api = source.url,
            startedAt = startedAt,
            steps = listOf(
                ProbeStep(
                    stage = ProbeStage.CONFIG,
                    status = status,
                    exchanges = listOf(exchange),
                    note = note,
                    failKind = kind,
                    hint = ProbeRules.hint(kind, inspection.code),
                ),
            ),
        )
    }

    /** 检测一个站点：首页 → 分类 → 搜索 → 详情，失败即停并保留已完成步骤。 */
    suspend fun probeSite(site: SiteConfig, onProgress: (String) -> Unit = {}): ProbeReport {
        val startedAt = System.currentTimeMillis()
        val limit = site.timeout.takeIf { it > 0 }?.times(1000L) ?: DEFAULT_TIMEOUT_MS
        val homeStage = if (site.isSpider) ProbeStage.SPIDER else ProbeStage.HOME
        traces.clear()

        onProgress("检测${homeStage.label}…")
        val homeMark = mark()
        val homeCall = withTimeoutOrNull(limit) {
            if (site.isSpider) spiderRepository.home(site) else api.home(site)
        }
        val steps = mutableListOf<ProbeStep>()
        var feed: HomeFeed? = null
        val homeStep = when {
            homeCall == null -> timedOut(homeStage, homeMark, limit)
            homeCall.isFailure -> failed(homeStage, homeMark, homeCall.exceptionOrNull()!!)
            else -> {
                val value = homeCall.getOrThrow()
                feed = value
                val items = value.sections.sumOf { it.items.size }
                if (value.categories.isEmpty() && items == 0) {
                    succeeded(homeStage, homeMark, "接口返回成功，但没有栏目 / 内容", FailKind.EMPTY)
                } else {
                    succeeded(homeStage, homeMark, "${value.categories.size} 个分类 · $items 条内容")
                }
            }
        }
        steps += homeStep
        if (homeStep.status != ProbeStatus.FAIL) {
            probeDetailChain(site, feed, limit, steps, onProgress)
        } else {
            steps += ProbeStep.skip(ProbeStage.CATEGORY, "前置步骤失败，已跳过")
            steps += ProbeStep.skip(ProbeStage.SEARCH, "前置步骤失败，已跳过")
            steps += ProbeStep.skip(ProbeStage.DETAIL, "前置步骤失败，已跳过")
        }

        return ProbeReport(
            title = site.name.ifBlank { site.key },
            subtitle = "type ${site.type}" + if (site.isSpider) " · Spider" else "",
            siteKey = site.key,
            siteType = site.type,
            api = site.api,
            requestHeaders = ProbeRules.redact(ConfigHeaders.merged(site.headers)),
            timeoutSeconds = site.timeout,
            startedAt = startedAt,
            steps = steps,
        )
    }

    private suspend fun probeDetailChain(
        site: SiteConfig,
        feed: HomeFeed?,
        limit: Long,
        steps: MutableList<ProbeStep>,
        onProgress: (String) -> Unit,
    ) {
        var firstItem = feed?.sections?.firstOrNull()?.items?.firstOrNull()
        val (categoryStep, categoryItem) = probeCategory(site, feed, limit, onProgress)
        steps += categoryStep
        firstItem = firstItem ?: categoryItem
        val (searchStep, searchItem) = probeSearch(site, firstItem, limit, onProgress)
        steps += searchStep
        steps += probeDetail(site, searchItem ?: firstItem, limit, onProgress)
    }

    private suspend fun probeCategory(
        site: SiteConfig,
        feed: HomeFeed?,
        limit: Long,
        onProgress: (String) -> Unit,
    ): Pair<ProbeStep, MediaItem?> {
        val category = feed?.categories?.firstOrNull()
            ?: return ProbeStep.skip(ProbeStage.CATEGORY, "首页没有返回分类") to null
        onProgress("检测分类「${category.name}」…")
        val mark = mark()
        val call = withTimeoutOrNull(limit) {
            if (site.isSpider) {
                spiderRepository.category(site, category.id, 1)
            } else {
                api.category(site, category.id, 1).map { it.items }
            }
        }
        val items = call?.getOrNull()
        return when {
            call == null -> timedOut(ProbeStage.CATEGORY, mark, limit) to null
            call.isFailure -> failed(ProbeStage.CATEGORY, mark, call.exceptionOrNull()!!) to null
            items.isNullOrEmpty() -> succeeded(
                ProbeStage.CATEGORY,
                mark,
                "分类「${category.name}」返回 0 条",
                FailKind.EMPTY,
            ) to null

            else -> succeeded(
                ProbeStage.CATEGORY,
                mark,
                "分类「${category.name}」返回 ${items.size} 条",
            ) to items.firstOrNull()
        }
    }

    private suspend fun probeSearch(
        site: SiteConfig,
        seed: MediaItem?,
        limit: Long,
        onProgress: (String) -> Unit,
    ): Pair<ProbeStep, MediaItem?> {
        if (!site.searchable) {
            return ProbeStep.skip(ProbeStage.SEARCH, "站点未开启搜索") to null
        }
        val keyword = seed?.name?.takeIf { it.isNotBlank() } ?: DEFAULT_KEYWORD
        onProgress("检测搜索「$keyword」…")
        val mark = mark()
        val call = withTimeoutOrNull(limit) {
            if (site.isSpider) {
                spiderRepository.search(site, keyword)
            } else {
                api.search(site, keyword, site.quickSearch)
            }
        }
        val items = call?.getOrNull()
        return when {
            call == null -> timedOut(ProbeStage.SEARCH, mark, limit) to null
            call.isFailure -> failed(ProbeStage.SEARCH, mark, call.exceptionOrNull()!!) to null
            items.isNullOrEmpty() -> succeeded(
                ProbeStage.SEARCH,
                mark,
                "关键词「$keyword」返回 0 条",
                FailKind.EMPTY,
            ) to null

            else -> succeeded(
                ProbeStage.SEARCH,
                mark,
                "关键词「$keyword」返回 ${items.size} 条",
            ) to items.firstOrNull()
        }
    }

    private suspend fun probeDetail(
        site: SiteConfig,
        target: MediaItem?,
        limit: Long,
        onProgress: (String) -> Unit,
    ): ProbeStep {
        if (target == null) return ProbeStep.skip(ProbeStage.DETAIL, "没有可用于详情的条目")
        onProgress("检测详情「${target.name}」…")
        val mark = mark()
        val call = withTimeoutOrNull(limit) {
            if (site.isSpider) {
                spiderRepository.detail(site, target.id)
            } else {
                api.detail(site, target.id)
            }
        }
        return when {
            call == null -> timedOut(ProbeStage.DETAIL, mark, limit)
            call.isFailure -> failed(ProbeStage.DETAIL, mark, call.exceptionOrNull()!!)
            else -> {
                val detail = call.getOrThrow()
                if (detail.episodes.isEmpty()) {
                    succeeded(ProbeStage.DETAIL, mark, "详情没有剧集", FailKind.SCHEMA)
                } else {
                    succeeded(
                        ProbeStage.DETAIL,
                        mark,
                        "线路 ${detail.playGroups.size} 个 · 剧集 ${detail.episodes.size} 条",
                    )
                }
            }
        }
    }

    private fun mark(): Int = synchronized(traces) { traces.size }

    private fun exchanges(mark: Int): List<ProbeExchange> = synchronized(traces) {
        traces.drop(mark).map { it.toExchange() }
    }

    private fun failed(stage: ProbeStage, mark: Int, error: Throwable): ProbeStep {
        val list = exchanges(mark)
        val code = list.lastOrNull()?.code ?: 0
        val kind = ProbeRules.classify(error, code)
        return ProbeStep(
            stage = stage,
            status = ProbeStatus.FAIL,
            exchanges = list,
            note = ProbeRules.readError(error).second,
            failKind = kind,
            hint = ProbeRules.hint(kind, code),
        )
    }

    private fun timedOut(stage: ProbeStage, mark: Int, limit: Long): ProbeStep = ProbeStep(
        stage = stage,
        status = ProbeStatus.FAIL,
        exchanges = exchanges(mark),
        note = "请求超时（${limit}ms）",
        failKind = FailKind.CONNECT,
        hint = ProbeRules.hint(FailKind.CONNECT),
    )

    private fun succeeded(
        stage: ProbeStage,
        mark: Int,
        note: String,
        warn: FailKind = FailKind.NONE,
    ): ProbeStep = ProbeStep(
        stage = stage,
        status = if (warn == FailKind.NONE) ProbeStatus.OK else ProbeStatus.WARN,
        exchanges = exchanges(mark),
        note = note,
        failKind = warn,
        hint = ProbeRules.hint(warn),
    )

    private fun HttpTrace.toExchange(): ProbeExchange = ProbeExchange(
        method = method,
        url = url,
        headers = ProbeRules.redact(headers),
        code = code,
        costMs = costMs,
        bytes = bytes,
        bodyPreview = preview,
        errorClass = errorClass,
        errorMessage = errorMessage,
    )

    private companion object {
        const val DEFAULT_TIMEOUT_MS = 12_000L
        const val DEFAULT_KEYWORD = "测试"
    }
}
