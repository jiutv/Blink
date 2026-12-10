package com.blinkbox.tv.data

import com.blinkbox.tv.model.Episode
import com.blinkbox.tv.model.PlaybackSource
import com.blinkbox.tv.model.SiteConfig

/**
 * :kernel 的 [PlaybackPlatform] 在 app 侧的实现：
 * Spider 走 :spider 进程，网页解析走 WebView，m3u8 去广告走本地代理槽位。
 */
class AppPlaybackPlatform(
    private val api: TvBoxApi,
    private val spider: SpiderRepository,
) : PlaybackPlatform {

    override suspend fun player(
        site: SiteConfig,
        episode: Episode,
        flags: List<String>,
    ): Result<PlaybackSource> = spider.player(site, episode, flags)

    override suspend fun jsonExt(
        site: SiteConfig,
        key: String,
        jxs: Map<String, String>,
        url: String,
    ): Result<String> = spider.jsonExt(site, key, jxs, url)

    override suspend fun jsonExtMix(
        site: SiteConfig,
        flag: String,
        key: String,
        name: String,
        jxs: Map<String, Map<String, String>>,
        url: String,
    ): Result<String> = spider.jsonExtMix(site, flag, key, name, jxs, url)

    override suspend fun webParse(
        videoUrl: String,
        pages: List<String>,
        headers: Map<String, String>,
        userAgent: String?,
    ): Result<PlaybackSource> = WebParse.resolve(videoUrl, pages, headers, userAgent)

    override fun normalizeUrl(url: String): String = com.github.catvod.Proxy.normalize(url)

    override suspend fun purify(source: PlaybackSource): PlaybackSource =
        M3u8Purify.wrap(api, spider, source) { com.github.catvod.Proxy.getPort() }
}
