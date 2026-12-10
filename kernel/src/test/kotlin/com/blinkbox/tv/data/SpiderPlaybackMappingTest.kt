package com.blinkbox.tv.data

import com.blinkbox.tv.model.Episode
import com.blinkbox.tv.model.PlaybackKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import kotlin.io.encoding.Base64

class SpiderPlaybackMappingTest {

    private val episode = Episode(name = "第1集", url = "https://site.example.com/ep1", group = "线路A")

    private fun map(
        raw: String,
        normalize: (String) -> String = { it },
        isVideo: suspend (String) -> Boolean = { false },
    ) = runBlocking { mapSpiderPlayback(episode, raw, normalize, isVideo) }

    @Test
    fun `direct url keeps jar headers and user agent`() {
        val source = map(
            """
            {
              "url": "https://cdn.example.com/a.m3u8",
              "header": {"Referer": "https://site.example.com"},
              "ua": "CustomUA"
            }
            """.trimIndent(),
        )

        assertEquals("https://cdn.example.com/a.m3u8", source.url)
        assertEquals(PlaybackKind.Direct, source.kind)
        assertEquals("https://site.example.com", source.headers["Referer"])
        assertEquals("CustomUA", source.headers["User-Agent"])
    }

    @Test
    fun `normalized url is used as playback url`() {
        val source = map("""{"url": "https://cdn.example.com/a.m3u8"}""", normalize = { url ->
            "http://127.0.0.1:9978/proxy?u=$url"
        })

        assertEquals("http://127.0.0.1:9978/proxy?u=https://cdn.example.com/a.m3u8", source.url)
    }

    @Test
    fun `parse flag requires web view parsing`() {
        try {
            map("""{"url": "https://site.example.com/page", "parse": 1}""")
            fail("应当抛出 WebParseRequired")
        } catch (expected: WebParseRequired) {
            assertEquals("https://site.example.com/page", expected.url)
        }
    }

    @Test
    fun `jx uses configured parsers`() {
        try {
            map(
                """
                {"url": "https://site.example.com/page", "jx": 1, "playUrl": "https://parse.example.com/jx"}
                """.trimIndent(),
            )
            fail("应当抛出 JarParseRequired")
        } catch (expected: JarParseRequired) {
            assertEquals("https://site.example.com/page", expected.videoUrl)
            assertEquals(true, expected.useConfigParsers)
            assertEquals("https://parse.example.com/jx", expected.playUrl)
        }
    }

    @Test
    fun `super parse directive is decoded`() {
        val target = "https://video.example.com/v.m3u8"
        val encoded = Base64.UrlSafe.encode(target.toByteArray(Charsets.UTF_8))
        val raw = """{"url": "proxy://go=SuperParse&flag=FLAG_A&url=$encoded"}"""

        try {
            map(raw)
            fail("应当抛出 SuperParseRequired")
        } catch (expected: SuperParseRequired) {
            assertEquals(target, expected.videoUrl)
            assertEquals("FLAG_A", expected.flag)
        }
    }

    @Test
    fun `empty url falls back to episode url`() {
        val source = map("{}")

        assertEquals(episode.url, source.url)
        assertEquals(PlaybackKind.Parsed, source.kind)
    }

    @Test
    fun `jar video check marks unknown url direct`() {
        val source = map("""{"url": "https://cdn.example.com/stream"}""", isVideo = { true })

        assertEquals(PlaybackKind.Direct, source.kind)
    }

    @Test
    fun `array url picks first media url`() {
        val source = map(
            """{"url": ["高清", "https://cdn.example.com/1.m3u8", "超清", "https://cdn.example.com/2.m3u8"]}""",
        )

        assertEquals("https://cdn.example.com/1.m3u8", source.url)
    }

    @Test
    fun `video scheme forces web parse`() {
        try {
            map("""{"url": "video://https://site.example.com/page"}""")
            fail("应当抛出 WebParseRequired")
        } catch (expected: WebParseRequired) {
            assertEquals("https://site.example.com/page", expected.url)
        }
    }

    @Test
    fun `protocol relative url is completed`() {
        val source = map("""{"url": "//cdn.example.com/a.m3u8"}""")

        assertEquals("https://cdn.example.com/a.m3u8", source.url)
    }

    @Test
    fun `m3u8 detection ignores query and fragment`() {
        assertEquals(true, isM3u8Url("https://a.example.com/b.m3u8?x=1"))
        assertEquals(true, isM3u8Url("https://a.example.com/b.m3u#t=1"))
        assertEquals(true, isM3u8Url("https://a.example.com/b.m3u"))
        assertEquals(false, isM3u8Url("https://a.example.com/b.mp4"))
        assertEquals(false, isM3u8Url(null))
    }

    @Test
    fun `danmaku and skips are mapped`() {
        val source = map(
            """
            {
              "url": "https://cdn.example.com/a.m3u8",
              "danmaku": [{"name": "弹幕", "url": "https://danmaku.example.com/a.xml"}],
              "skips": [{"type": "opening", "start": 0, "end": 90}]
            }
            """.trimIndent(),
        )

        assertEquals("https://danmaku.example.com/a.xml", source.danmakuUrl)
        assertEquals(1, source.skips.size)
        assertEquals("opening", source.skips[0].type)
        assertEquals(90L, source.skips[0].end)
    }
}
