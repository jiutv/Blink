package com.blinkbox.tv.data

import com.blinkbox.tv.model.LiveGroup
import com.blinkbox.tv.model.PlaybackTimeshift
import com.blinkbox.tv.model.parsePlaybackSkips
import com.blinkbox.tv.model.toPlaybackDrm
import com.blinkbox.tv.model.toPlaybackTimeshift
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 直播解析、集数匹配、UA、广告拦截与播放模型的 golden 用例。 */
class DataHelpersGoldenTest {

    // ---- LiveParser ----

    @Test
    fun `parses m3u channel with attributes`() {
        val text = """
            #EXTM3U x-tvg-url="https://epg.example.com/e.xml"
            #EXTINF:-1 tvg-id="cctv1" tvg-name="CCTV1" tvg-logo="http://l/1.png" group-title="央视",CCTV-1
            http://live.example.com/cctv1.m3u8
        """.trimIndent()

        val channel = LiveParser.parse(text, LiveGroup("默认")).single()

        assertEquals("CCTV-1", channel.name)
        assertEquals("http://live.example.com/cctv1.m3u8", channel.url)
        assertEquals("央视", channel.group)
        assertEquals("cctv1", channel.tvgId)
        assertEquals("http://l/1.png", channel.logo)
    }

    @Test
    fun `extracts epg url from m3u header`() {
        val text = """
            #EXTM3U x-tvg-url="https://epg.example.com/e.xml"
            #EXTINF:-1,CCTV-1
            http://live.example.com/cctv1.m3u8
        """.trimIndent()

        assertEquals("https://epg.example.com/e.xml", LiveParser.epgUrl(text))
        assertNull(LiveParser.epgUrl("央视频道,#genre#\nCCTV-1,http://x/1.m3u8"))
    }

    @Test
    fun `parses txt genre playlist with multiple urls`() {
        val text = """
            央视频道,#genre#
            CCTV-1,http://live.example.com/cctv1.m3u8
            CCTV-2,http://live.example.com/cctv2.m3u8#http://alt.example.com/cctv2.m3u8
            卫视频道,#genre#
            湖南卫视,http://live.example.com/hunan.m3u8
        """.trimIndent()

        val channels = LiveParser.parse(text, LiveGroup("默认"))

        assertEquals(3, channels.size)
        assertEquals("央视频道", channels[0].group)
        assertEquals(2, channels[1].urls.size)
        assertEquals("卫视频道", channels[2].group)
    }

    @Test
    fun `parses pipe table playlist`() {
        val channel = LiveParser.parse("|CCTV-1|http://x.example.com/1.m3u8|", LiveGroup("表")).single()

        assertEquals("CCTV-1", channel.name)
        assertEquals("http://x.example.com/1.m3u8", channel.url)
        assertEquals("表", channel.group)
    }

    @Test
    fun `parses json live payload`() {
        val text = """
            [{"group":"A","channels":[
              {"name":"C1","urls":["http://x/1","http://y/1"],"logo":"l"},
              {"name":"C2","url":"http://x/2"}
            ]}]
        """.trimIndent()

        val channels = LiveParser.parse(text, LiveGroup("默认"))

        assertEquals(2, channels.size)
        assertEquals("A", channels[0].group)
        assertEquals(2, channels[0].urls.size)
        assertEquals("C2", channels[1].name)
    }

    // ---- EpisodeMatcher ----

    @Test
    fun `matches same episode by number`() {
        assertEquals(
            1,
            EpisodeMatcher.findSameEpisodeIndex("第2集", listOf("第1集", "第2集", "第3集")),
        )
        assertEquals(
            2,
            EpisodeMatcher.findSameEpisodeIndex("第3集", listOf("EP01", "EP02", "EP03")),
        )
    }

    @Test
    fun `matches same episode by exact name`() {
        assertEquals(1, EpisodeMatcher.findSameEpisodeIndex("大结局", listOf("第1集", "大结局")))
    }

    @Test
    fun `parses episode numbers`() {
        assertEquals(12, EpisodeMatcher.episodeNumber("第12集"))
        assertEquals(5, EpisodeMatcher.episodeNumber("EP05"))
        assertEquals(100, EpisodeMatcher.episodeNumber("第一百集"))
    }

    @Test
    fun `falls back and clamps when no match`() {
        assertEquals(2, EpisodeMatcher.indexOfSameEpisode("第9集", listOf("A", "B", "C"), 5))
        assertEquals(1, EpisodeMatcher.indexOfSameEpisode(null, listOf("A", "B"), 1))
        assertEquals(-1, EpisodeMatcher.findSameEpisodeIndex(null, listOf("A", "B")))
    }

    @Test
    fun `score prefers exact name over number`() {
        assertEquals(100, EpisodeMatcher.score("第1集", 1, "第1集"))
        assertEquals(80, EpisodeMatcher.score("第2集", 2, "EP02"))
        assertEquals(0, EpisodeMatcher.score(null, null, "EP02"))
    }

    // ---- UserAgents ----

    @Test
    fun `resolves mobile and pc placeholders`() {
        assertEquals(UserAgents.MOBILE, UserAgents.resolve("MOBILE_UA"))
        assertEquals(UserAgents.PC, UserAgents.resolve("pc_ua"))
        assertEquals("Custom/1.0", UserAgents.resolve("Custom/1.0"))
        assertNull(UserAgents.resolve("   "))
        assertNull(UserAgents.resolve(null))
    }

    @Test
    fun `rewrites user agent header`() {
        val headers = UserAgents.resolveHeaders(mapOf("User-Agent" to "MOBILE_UA", "X" to "1"))

        assertEquals(UserAgents.MOBILE, headers["User-Agent"])
        assertEquals("1", headers["X"])
    }

    // ---- AdBlocker ----

    @Test
    fun `blocks by host and regex rule`() {
        AdBlocker.update(listOf("doubleclick.net", "banner\\.png"))

        assertTrue(AdBlocker.isAd("https://doubleclick.net/x.js"))
        assertTrue(AdBlocker.isAd("https://cdn.example.com/banner.png"))
        assertFalse(AdBlocker.isAd("https://cdn.example.com/app.js"))
    }

    @Test
    fun `ignores non network schemes`() {
        AdBlocker.update(listOf("ads"))

        assertFalse(AdBlocker.isAd("about:blank"))
        assertFalse(AdBlocker.isAd("data:text/html,ads"))
        assertFalse(AdBlocker.isAd("blob:https://x/ads"))
    }

    @Test
    fun `wildcard rule matches subdomain`() {
        AdBlocker.update(listOf("*.ad.com"))

        assertTrue(AdBlocker.isAd("https://track.ad.com/pixel.gif"))
        assertFalse(AdBlocker.isAd("https://example.com/pixel.gif"))
    }

    // ---- Playback ----

    @Test
    fun `parses skips and drops invalid segments`() {
        val root = Json.parseToJsonElement(
            """[
              {"type":"opening","start":0,"end":90000},
              {"type":"ending","start":1000},
              {"type":"bad","start":5},
              {"type":"middle","start":10,"end":5}
            ]""",
        )

        val skips = parsePlaybackSkips(root)

        assertEquals(2, skips.size)
        assertTrue(skips[0].isOpening)
        assertTrue(skips[1].isEnding)
        assertTrue(skips[1].isToEnd())
        assertTrue(parsePlaybackSkips(null).isEmpty())
    }

    @Test
    fun `parses drm from jar payload`() {
        val root = Json.parseToJsonElement(
            """{"drm":{"key":"k","type":"widevine","header":{"User-Agent":"UA"},"forceKey":true}}""",
        ).jsonObject

        val drm = root.toPlaybackDrm()

        assertEquals("k", drm?.key)
        assertEquals("widevine", drm?.type)
        assertTrue(drm?.forceKey == true)
        assertEquals("UA", drm?.header?.get("User-Agent"))
    }

    @Test
    fun `parses timeshift and fills url`() {
        val root = Json.parseToJsonElement(
            """{"timeshift":{"url":"https://x/{time}?a=1","start":"1000","window":"500"}}""",
        ).jsonObject

        val timeshift = root.toPlaybackTimeshift()

        assertEquals(1000L, timeshift?.start)
        assertEquals(500L, timeshift?.window)
        assertEquals("https://x/1500?a=1", timeshift?.urlAt(1500))
        assertTrue(timeshift?.isValid(2000) == true)
    }

    @Test
    fun `timeshift without placeholder is invalid`() {
        assertFalse(PlaybackTimeshift("https://x/no", 1000, 500).isValid(2000))
    }
}
