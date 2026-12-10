package com.blinkbox.tv.data

import com.blinkbox.tv.model.Episode
import com.blinkbox.tv.model.ParseConfig
import com.blinkbox.tv.model.PlaybackSource
import com.blinkbox.tv.model.SiteConfig
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackResolverTest {

    @After
    fun resetHeaders() {
        ConfigHeaders.update(emptyMap())
    }

    private fun resolver(platform: FakePlatform): PlaybackResolver =
        PlaybackResolver(TvBoxApi({ it }), platform)

    private fun episode(url: String, group: String = "线路A") =
        Episode(name = "第1集", url = url, group = group)

    @Test
    fun `direct media url is returned`() = runBlocking {
        val result = resolver(FakePlatform()).resolve(
            episode("https://cdn.example.com/a.m3u8"),
            null,
            emptyList(),
        )

        assertEquals("https://cdn.example.com/a.m3u8", result.getOrThrow().url)
    }

    @Test
    fun `proxy url goes through platform normalizer`() = runBlocking {
        val platform = FakePlatform()
        platform.normalizer = { "http://127.0.0.1:9978/proxy?u=1" }

        val result = resolver(platform).resolve(episode("proxy://u=1"), null, emptyList())

        assertEquals("http://127.0.0.1:9978/proxy?u=1", result.getOrThrow().url)
    }

    @Test
    fun `spider player success is returned`() = runBlocking {
        val platform = FakePlatform()
        platform.playerHandler = { _, _, _ ->
            Result.success(PlaybackSource("https://cdn.example.com/spider.m3u8"))
        }
        val site = SiteConfig(key = "s", name = "S", type = 3, api = "csp_S")

        val result = resolver(platform).resolve(episode("https://page"), site, emptyList())

        assertEquals("https://cdn.example.com/spider.m3u8", result.getOrThrow().url)
    }

    @Test
    fun `purify failure falls back to original source`() = runBlocking {
        val platform = FakePlatform()
        platform.purifyHandler = { throw IllegalStateException("boom") }

        val result = resolver(platform).resolve(
            episode("https://cdn.example.com/a.mp4"),
            null,
            emptyList(),
        )

        assertEquals("https://cdn.example.com/a.mp4", result.getOrThrow().url)
    }

    @Test
    fun `fails when no parser is configured`() = runBlocking {
        val result = resolver(FakePlatform()).resolve(
            episode("https://cdn.example.com/page.html"),
            null,
            emptyList(),
        )

        assertTrue(result.isFailure)
        assertEquals(
            "该配置没有提供解析接口",
            result.exceptionOrNull()?.message,
        )
    }

    @Test
    fun `extractPush splits encoded headers`() {
        val (url, headers) = extractPush(
            "push://https://cdn.example.com/a.mp4@Headers=%7B%22Referer%22%3A%22r%22%7D@",
            emptyMap(),
        )

        assertEquals("https://cdn.example.com/a.mp4", url)
        assertEquals("r", headers["Referer"])
    }

    @Test
    fun `extUrl injects url safe base64 ext`() {
        val parse = ParseConfig(
            name = "jx",
            type = 1,
            url = "https://parser.example.com/?a=1",
            ext = """{"k":1}""",
        )

        val url = extUrl(parse)

        assertTrue(url.startsWith("https://parser.example.com/?cat_ext="))
        assertTrue(url.endsWith("&a=1"))
    }

    @Test
    fun `looksDirect accepts media extensions and protocols`() {
        assertTrue(looksDirect("https://cdn.example.com/a.M3U8?token=1"))
        assertTrue(looksDirect("rtsp://example.com/live"))
        assertFalse(looksDirect("https://cdn.example.com/page.html"))
    }

    private class FakePlatform : PlaybackPlatform {
        var playerHandler: suspend (SiteConfig, Episode, List<String>) -> Result<PlaybackSource> =
            { _, _, _ -> Result.failure(IllegalStateException("no spider")) }
        var webResult: Result<PlaybackSource> =
            Result.failure(IllegalStateException("no web"))
        var normalizer: (String) -> String = { it }
        var purifyHandler: suspend (PlaybackSource) -> PlaybackSource = { it }

        override suspend fun player(
            site: SiteConfig,
            episode: Episode,
            flags: List<String>,
        ): Result<PlaybackSource> = playerHandler(site, episode, flags)

        override suspend fun jsonExt(
            site: SiteConfig,
            key: String,
            jxs: Map<String, String>,
            url: String,
        ): Result<String> = Result.failure(IllegalStateException("no jsonExt"))

        override suspend fun jsonExtMix(
            site: SiteConfig,
            flag: String,
            key: String,
            name: String,
            jxs: Map<String, Map<String, String>>,
            url: String,
        ): Result<String> = Result.failure(IllegalStateException("no jsonExtMix"))

        override suspend fun webParse(
            videoUrl: String,
            pages: List<String>,
            headers: Map<String, String>,
            userAgent: String?,
        ): Result<PlaybackSource> = webResult

        override fun normalizeUrl(url: String): String = normalizer(url)

        override suspend fun purify(source: PlaybackSource): PlaybackSource =
            purifyHandler(source)
    }
}
