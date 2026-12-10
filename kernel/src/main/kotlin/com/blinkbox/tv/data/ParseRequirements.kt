package com.blinkbox.tv.data

/**
 * 解析接口返回的地址还需要经过网页时抛出，交给 WebParse 用 WebView 嗅探真实播放地址。
 */
class WebParseRequired(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val userAgent: String? = null,
) : Exception("需要 WebView 解析")

/**
 * JAR 通过 `SpiderApi.webParse()` 返回的 `proxy://go=SuperParse&...` 地址。
 * 主进程在播放解析阶段识别它，交给 WebParse 的 iframe 聚合页处理。
 */
class SuperParseRequired(
    val videoUrl: String,
    val flag: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val userAgent: String? = null,
) : Exception("需要 SuperParse 网页解析")

/**
 * JAR 的 `playerContent()` 声明 `jx=1` 或 `playUrl` 指向解析器时抛出。
 *
 * TVBox 语义：这种情况下不能再拿原始地址去 WebView 嗅探，而要先交给配置里的
 * `parses`（JSON / jsonExt / jsonMix / WebView）解析，否则腾讯、优酷这类
 * 需要解析接口的页面在 WebView 里拿不到 m3u8，表现就是“识别不到播放链接”。
 */
class JarParseRequired(
    val videoUrl: String,
    val flag: String? = null,
    /** true 表示 JAR 指定使用配置里的默认/超级解析。 */
    val useConfigParsers: Boolean = true,
    /** `json:<url>` / `parse:<name>` / 普通网页解析入口。 */
    val playUrl: String = "",
    val headers: Map<String, String> = emptyMap(),
    val userAgent: String? = null,
) : Exception("JAR 要求使用解析接口")
