package com.blinkbox.tv.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class M3u8Test {

    @After
    fun resetRules() {
        M3u8.updateAds(emptyList())
    }

    @Test
    fun `isAd matches configured url wildcard and ad domain`() {
        M3u8.updateAds(listOf("example.com/ads/*"))

        assertTrue(M3u8.isAd("https://example.com/master.m3u8", "https://example.com/ads/1.ts"))
        assertTrue(M3u8.isAd("https://example.com/master.m3u8", "https://adservice.example.net/1.ts"))
        assertFalse(M3u8.isAd("https://example.com/master.m3u8", "https://cdn.example.com/movie/1.ts"))
    }

    @Test
    fun `purify keeps playlist without ads`() {
        val content = """
            #EXTM3U
            #EXT-X-VERSION:3
            #EXT-X-TARGETDURATION:10
            #EXTINF:10.0,
            https://cdn.example.com/v/1.ts
            #EXTINF:10.0,
            https://cdn.example.com/v/2.ts
            #EXT-X-ENDLIST
        """.trimIndent() + "\n"

        val result = M3u8.purify(content, "https://cdn.example.com/master.m3u8")

        assertEquals(0, M3u8.currentAdCount)
        assertTrue(result!!.contains("v/1.ts"))
        assertTrue(result.contains("v/2.ts"))
    }

    @Test
    fun `purify removes ad-like segment`() {
        val content = """
            #EXTM3U
            #EXT-X-VERSION:3
            #EXT-X-TARGETDURATION:10
            #EXTINF:10.0,
            https://cdn.example.com/v/1.ts
            #EXTINF:15.0,
            https://cdn.example.com/ad/2.ts
            #EXTINF:10.0,
            https://cdn.example.com/v/3.ts
            #EXTINF:10.0,
            https://cdn.example.com/v/4.ts
            #EXT-X-ENDLIST
        """.trimIndent() + "\n"

        val result = M3u8.purify(content, "https://cdn.example.com/master.m3u8")

        assertEquals(1, M3u8.currentAdCount)
        assertFalse(result!!.contains("ad/2.ts"))
        assertTrue(result.contains("v/1.ts"))
        assertTrue(result.contains("v/3.ts"))
        assertTrue(result.contains("v/4.ts"))
    }

    @Test
    fun `purify falls back to original when too many segments removed`() {
        val content = """
            #EXTM3U
            #EXT-X-VERSION:3
            #EXT-X-TARGETDURATION:10
            #EXTINF:10.0,
            https://cdn.example.com/ad/1.ts
            #EXTINF:10.0,
            https://cdn.example.com/ad/2.ts
            #EXTINF:10.0,
            https://cdn.example.com/v/3.ts
            #EXTINF:10.0,
            https://cdn.example.com/ad/4.ts
            #EXT-X-ENDLIST
        """.trimIndent() + "\n"

        val result = M3u8.purify(content, "https://cdn.example.com/master.m3u8")

        assertEquals(content, result)
        assertEquals(0, M3u8.currentAdCount)
    }

    @Test
    fun `purify rejects invalid input`() {
        assertNull(M3u8.purify(null, "https://example.com/a.m3u8"))
        assertNull(M3u8.purify("", "https://example.com/a.m3u8"))
        assertNull(M3u8.purify("<html></html>", "https://example.com/a.m3u8"))
        assertEquals(0, M3u8.currentAdCount)
    }
}
