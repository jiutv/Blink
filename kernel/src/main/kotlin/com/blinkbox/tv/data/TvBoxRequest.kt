package com.blinkbox.tv.data

import com.blinkbox.tv.model.SiteConfig
import java.net.URLEncoder
import kotlin.io.encoding.Base64

/**
 * TVBox 站点接口的请求地址构造。
 *
 * 真实请求（[TvBoxApi]）与设置页「站点检测」共用这里的实现，
 * 保证检测页展示的计划地址与实际发出的请求完全一致。
 */
object TvBoxRequest {

    fun join(base: String, query: String): String {
        if (base.isBlank()) return ""
        val joiner = if (base.contains("?")) "&" else "?"
        return "$base$joiner$query"
    }

    /** 首页候选地址：type 0 先 ac=list，失败再 ac=home；其余类型只有 ac=home。 */
    fun home(site: SiteConfig): List<String> =
        if (site.type == 0) {
            listOf(join(site.api, "ac=list"), join(site.api, "ac=home"))
        } else {
            listOf(join(site.api, "ac=home"))
        }

    /**
     * 分类地址：type 0/1 用 [filterExtJson] 走 `f` 参数，type 4 走 base64 后的 `ext`；
     * type 1 先 ac=category，失败再 ac=detail，两条都返回。
     */
    fun category(
        site: SiteConfig,
        typeId: String,
        page: Int,
        filterExtJson: String = "",
        extend: String? = null,
    ): List<String> = when (site.type) {
        4 -> listOf(
            join(
                site.api,
                "ac=detail&filter=true&t=${encode(typeId)}&pg=$page" +
                    "&ext=${encode(base64(filterExtJson.ifEmpty { "{}" }))}" +
                    extendQuery(extend),
            ),
        )

        0 -> listOf(join(site.api, "ac=videolist&t=${encode(typeId)}&pg=$page"))

        else -> {
            val filter = if (filterExtJson.isEmpty()) {
                ""
            } else {
                "&filter=true&f=${encode(filterExtJson)}"
            }
            listOf(
                join(site.api, "ac=category&t=$typeId&pg=$page$filter"),
                join(site.api, "ac=detail&t=$typeId&pg=$page$filter"),
            )
        }
    }

    fun detail(site: SiteConfig, id: String, extend: String? = null): List<String> {
        val action = if (site.type == 0) "ac=videolist&ids=" else "ac=detail&ids="
        val ext = if (site.type == 4) extendQuery(extend) else ""
        return listOf(join(site.api, action + encode(id) + ext))
    }

    /**
     * 搜索地址：type 0 先只有 wd，再 ac=detail，最后 ac=video 兜底；
     * type 1 同上但没有第一步；type 4 只有一条。
     */
    fun search(site: SiteConfig, keyword: String, quick: Boolean, extend: String? = null): List<String> {
        val wd = encode(keyword)
        if (site.type == 0) {
            return listOf(
                join(site.api, "wd=$wd"),
                join(site.api, "wd=$wd&ac=detail&quick=$quick"),
                join(site.api, "ac=video&wd=$wd&quick=$quick"),
            )
        }
        if (site.type == 4) {
            return listOf(
                join(site.api, "wd=$wd&ac=detail&quick=$quick" + extendQuery(extend)),
            )
        }
        return listOf(
            join(site.api, "wd=$wd&ac=detail&quick=$quick"),
            join(site.api, "ac=video&wd=$wd&quick=$quick"),
        )
    }

    private fun extendQuery(extend: String?): String {
        val value = extend?.trim().orEmpty()
        return if (value.isEmpty()) "" else "&extend=" + encode(value)
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun base64(text: String): String =
        Base64.Default.encode(text.toByteArray(Charsets.UTF_8))
}
