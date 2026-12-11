package com.blinkbox.tv.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 守住 type 3 源按 api 后缀区分「JS / Python / JAR」的判定。 */
class SiteConfigTest {

    private fun site(type: Int = 3, api: String) = SiteConfig(key = "k", name = "n", type = type, api = api)

    @Test
    fun `detects python source`() {
        assertTrue(site(api = "https://x.example.com/a.py").isPySource)
        assertTrue(site(api = "https://x.example.com/a.py?raw=1").isPySource)
        assertTrue(site(api = "https://x.example.com/a.PY").isPySource)
        assertFalse(site(api = "https://x.example.com/a.js").isPySource)
        assertFalse(site(api = "csp_AppYsV2").isPySource)
    }

    @Test
    fun `detects js source`() {
        assertTrue(site(api = "https://x.example.com/a.js").isJsSource)
        assertTrue(site(api = "https://x.example.com/a.js?v=1").isJsSource)
        assertFalse(site(api = "https://x.example.com/a.py").isJsSource)
        assertFalse(site(api = "csp_AppYsV2").isJsSource)
    }

    @Test
    fun `non spider sites are neither js nor python`() {
        assertFalse(site(type = 0, api = "https://x.example.com/a.py").isPySource)
        assertFalse(site(type = 0, api = "https://x.example.com/a.js").isJsSource)
    }

    @Test
    fun `playable sites do not attach spider jar to script sources`() {
        val config = TvBoxConfig(
            spider = "https://x.example.com/spider.jar",
            sites = listOf(
                site(api = "csp_AppYsV2"),
                site(api = "https://x.example.com/a.js"),
                site(api = "https://x.example.com/a.py"),
            ),
        )

        val sites = config.playableSites()

        assertTrue(sites.all { it.isSpider })
        assertEquals(
            "https://x.example.com/spider.jar",
            sites.first { it.api == "csp_AppYsV2" }.jar,
        )
        assertNull(sites.first { it.isJsSource }.jar)
        assertNull(sites.first { it.isPySource }.jar)
    }
}
