package com.blinkbox.tv.spider.server

import com.github.catvod.Proxy

import okhttp3.HttpUrl.Companion.toHttpUrl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

import java.net.URLEncoder

class StreamProxyTest {

    private val base = "https://cdn.example.com/live/index.m3u8"

    @Before
    fun setUp() {
        Proxy.set(9978)
    }

    private fun proxyPrefix(type: String) = "http://127.0.0.1:9978/proxy?go=live&type=$type&url="

    private fun encode(value: String) = URLEncoder.encode(value, "UTF-8")

    @Test
    fun `绝对地址改写为代理地址`() {
        assertEquals(
            proxyPrefix("media") + encode("https://x.example.com/y.ts"),
            StreamProxy.joinUrl(base, "https://x.example.com/y.ts", "media", emptyMap()),
        )
    }

    @Test
    fun `相对地址按 m3u8 地址解析`() {
        assertEquals(
            proxyPrefix("media") + encode("https://cdn.example.com/live/seg1.ts"),
            StreamProxy.joinUrl(base, "seg1.ts", "media", emptyMap()),
        )
    }

    @Test
    fun `协议相对与省略协议地址补齐 scheme`() {
        assertEquals(
            proxyPrefix("m3u8") + encode("https://x.example.com/y.m3u8"),
            StreamProxy.joinUrl(base, "//x.example.com/y.m3u8", "m3u8", emptyMap()),
        )
        assertEquals(
            proxyPrefix("media") + encode("https://x.example.com/y.ts"),
            StreamProxy.joinUrl(base, "://x.example.com/y.ts", "media", emptyMap()),
        )
    }

    @Test
    fun `data 与 blob 地址原样返回`() {
        assertEquals("data:text/plain;base64,AAAA", StreamProxy.joinUrl(base, "data:text/plain;base64,AAAA", "media", emptyMap()))
        assertEquals("blob:https://example.com/x", StreamProxy.joinUrl(base, "blob:https://example.com/x", "media", emptyMap()))
    }

    @Test
    fun `请求头按约定带入查询参数`() {
        val out = StreamProxy.joinUrl(
            base,
            "https://x.example.com/y.ts",
            "media",
            mapOf("User-Agent" to "MOBILE_UA", "Referer" to "https://a.example.com/"),
        )
        assertTrue(out.contains("&ua=MOBILE_UA"))
        assertTrue(out.contains("&referer=" + encode("https://a.example.com/")))
    }

    @Test
    fun `重定向地址按请求地址解析`() {
        val request = "https://a.example.com/path/index.m3u8".toHttpUrl()
        assertEquals("https://a.example.com/next.m3u8", StreamProxy.resolveRedirectLocation(request, "/next.m3u8"))
        assertEquals("https://b.example.com/x", StreamProxy.resolveRedirectLocation(request, "https://b.example.com/x"))
        assertNull(StreamProxy.resolveRedirectLocation(request, null))
        assertNull(StreamProxy.resolveRedirectLocation(null, "/next"))
    }
}
