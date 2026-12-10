package com.blinkbox.tv.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AdBlockerTest {

    @Before
    fun reset() {
        AdBlocker.update(emptyList())
    }

    @Test
    fun `无规则时不拦截`() {
        assertFalse(AdBlocker.isAd("https://doubleclick.net/ad.js"))
    }

    @Test
    fun `host 或 URL 子串命中即拦截`() {
        AdBlocker.update(listOf("doubleclick.net"))
        assertTrue(AdBlocker.isAd("https://doubleclick.net/ad.js"))
        assertTrue(AdBlocker.isAd("https://cdn.example.com/px/doubleclick.net.gif"))
    }

    @Test
    fun `通配符规则按正则匹配`() {
        AdBlocker.update(listOf("*.ad.com"))
        assertTrue(AdBlocker.isAd("https://banner.ad.com/x.png"))
        assertFalse(AdBlocker.isAd("https://cdn.example.com/x.png"))
    }

    @Test
    fun `忽略 about data blob 与表头数字行`() {
        AdBlocker.update(listOf("adserver", "#EXTM3U", "1.0"))
        assertFalse(AdBlocker.isAd("about:blank"))
        assertFalse(AdBlocker.isAd("data:image/png;base64,AAAA"))
        assertFalse(AdBlocker.isAd("blob:https://example.com/x"))
        assertFalse(AdBlocker.isAd("https://cdn.example.com/1.0"))
        assertTrue(AdBlocker.isAd("https://adserver.example.com/x.js"))
    }

    @Test
    fun `非法正则不会崩溃`() {
        AdBlocker.update(listOf("([a-z"))
        assertFalse(AdBlocker.isAd("https://cdn.example.com/x.js"))
    }

    @Test
    fun `规则大小写不敏感`() {
        AdBlocker.update(listOf("DoubleClick.NET"))
        assertTrue(AdBlocker.isAd("https://DOUBLECLICK.net/ad.js"))
    }
}
