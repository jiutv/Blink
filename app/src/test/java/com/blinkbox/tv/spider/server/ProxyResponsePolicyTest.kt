package com.blinkbox.tv.spider.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProxyResponsePolicyTest {

    @Test
    fun `m3u8 mime 识别不区分大小写`() {
        assertTrue(ProxyResponsePolicy.isM3u8Mime("application/vnd.apple.mpegurl"))
        assertTrue(ProxyResponsePolicy.isM3u8Mime("APPLICATION/X-MPEGURL"))
        assertFalse(ProxyResponsePolicy.isM3u8Mime("video/mp4"))
        assertFalse(ProxyResponsePolicy.isM3u8Mime(null))
    }

    @Test
    fun `空 m3u8 响应降级为 503`() {
        val mime = "application/vnd.apple.mpegurl"
        assertEquals(503, ProxyResponsePolicy.effectiveStatus(200, mime, -1))
        assertEquals(200, ProxyResponsePolicy.effectiveStatus(200, mime, '#'.code))
    }

    @Test
    fun `非 200 或非 m3u8 保持原状态`() {
        assertEquals(206, ProxyResponsePolicy.effectiveStatus(206, "application/vnd.apple.mpegurl", -1))
        assertEquals(404, ProxyResponsePolicy.effectiveStatus(404, "application/vnd.apple.mpegurl", -1))
        assertEquals(200, ProxyResponsePolicy.effectiveStatus(200, "video/mp4", -1))
        assertEquals(200, ProxyResponsePolicy.effectiveStatus(200, null, -1))
    }
}
