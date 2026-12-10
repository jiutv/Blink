package com.blinkbox.tv.data

import com.blinkbox.tv.model.Episode
import com.blinkbox.tv.model.PlaybackSource
import com.blinkbox.tv.model.SiteConfig

/**
 * PlaybackResolver 需要、但依赖 Android 或独立 :spider 进程的能力。
 *
 * 由 app 侧实现：Spider 走 SpiderRepository，网页解析走 WebView，
 * `proxy://` 归一化和 m3u8 去广告也由 app 提供。
 */
interface PlaybackPlatform {

    suspend fun player(
        site: SiteConfig,
        episode: Episode,
        flags: List<String> = emptyList(),
    ): Result<PlaybackSource>

    suspend fun jsonExt(
        site: SiteConfig,
        key: String,
        jxs: Map<String, String>,
        url: String,
    ): Result<String>

    suspend fun jsonExtMix(
        site: SiteConfig,
        flag: String,
        key: String,
        name: String,
        jxs: Map<String, Map<String, String>>,
        url: String,
    ): Result<String>

    suspend fun webParse(
        videoUrl: String,
        pages: List<String>,
        headers: Map<String, String> = emptyMap(),
        userAgent: String? = null,
    ): Result<PlaybackSource>

    /** 把 `proxy://` 播放地址转换成 app 可播放的地址。 */
    fun normalizeUrl(url: String): String

    /** 点播 m3u8 去广告；实现方失败时应原样返回。 */
    suspend fun purify(source: PlaybackSource): PlaybackSource
}
