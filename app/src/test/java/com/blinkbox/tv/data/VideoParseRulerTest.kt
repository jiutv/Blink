package com.blinkbox.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 嗅探规则依赖 android.net.Uri 与 org.json，用 Robolectric 提供真实实现。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VideoParseRulerTest {

    @Before
    fun reset() {
        VideoParseRuler.update(emptyList())
    }

    @Test
    fun `按扩展名识别视频地址`() {
        assertTrue(VideoParseRuler.checkIsVideoForParse(null, "https://cdn.example.com/a.m3u8?token=1"))
        assertTrue(VideoParseRuler.checkIsVideoForParse(null, "https://cdn.example.com/a.mp4#t=10"))
        assertFalse(VideoParseRuler.checkIsVideoForParse(null, "https://cdn.example.com/a.jpg"))
    }

    @Test
    fun `host 规则要求所有正则同时命中`() {
        VideoParseRuler.update(listOf("""{"host":"v.example.com","rule":["/live/","segment"]}"""))
        val web = "https://v.example.com/play"
        assertTrue(VideoParseRuler.checkIsVideoForParse(web, "https://cdn.example.com/live/segment?id=1"))
        assertFalse(VideoParseRuler.checkIsVideoForParse(web, "https://cdn.example.com/live/other?id=1"))
    }

    @Test
    fun `未命中 host 时回退到星号规则`() {
        VideoParseRuler.update(listOf("""{"host":"*","rule":["/hls/"]}"""))
        assertTrue(
            VideoParseRuler.checkIsVideoForParse(
                "https://unknown.example.com/x",
                "https://cdn.example.com/hls/index",
            ),
        )
        assertFalse(
            VideoParseRuler.checkIsVideoForParse(
                "https://unknown.example.com/x",
                "https://cdn.example.com/other/index",
            ),
        )
    }

    @Test
    fun `exclude 命中时优先判定为非视频`() {
        VideoParseRuler.update(
            listOf("""{"hosts":["v.example.com"],"regex":["/stream/"],"exclude":["blocked"]}"""),
        )
        assertTrue(VideoParseRuler.checkIsVideoForParse("https://v.example.com/p", "https://cdn/stream/a"))
        assertFalse(
            VideoParseRuler.checkIsVideoForParse("https://v.example.com/p", "https://cdn/stream/blocked/a"),
        )
    }

    @Test
    fun `filter 只对页面 host 生效`() {
        VideoParseRuler.update(listOf("""{"host":"v.example.com","filter":["/ad/"]}"""))
        assertTrue(VideoParseRuler.isFilter("https://v.example.com/p", "https://cdn.example.com/ad/x"))
        assertFalse(VideoParseRuler.isFilter("https://v.example.com/p", "https://cdn.example.com/v/x"))
        assertFalse(VideoParseRuler.isFilter(null, "https://cdn.example.com/ad/x"))
    }

    @Test
    fun `点击脚本按 host 匹配`() {
        VideoParseRuler.update(listOf("""{"hosts":["v.example.com"],"script":["click()"]}"""))
        assertEquals("click()", VideoParseRuler.hostScript("https://v.example.com/watch"))
        assertEquals("", VideoParseRuler.hostScript("https://other.example.com/watch"))
    }

    @Test
    fun `非法规则不会崩溃`() {
        VideoParseRuler.update(listOf("", "not json", "{}"))
        assertFalse(
            VideoParseRuler.checkIsVideoForParse("https://v.example.com/p", "https://cdn.example.com/x"),
        )
    }
}
