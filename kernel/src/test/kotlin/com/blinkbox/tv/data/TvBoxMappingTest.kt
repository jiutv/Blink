package com.blinkbox.tv.data

import com.blinkbox.tv.model.SiteConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TvBoxMappingTest {

    private val site = SiteConfig(key = "s1", name = "站点1", type = 1)

    @Test
    fun `builds home feed with categories and filters`() {
        val raw = """
            {
              "class": [{"type_id": "1", "type_name": "电影"}],
              "list": [
                {"vod_id": "a", "vod_name": "片名", "type_name": "电影", "vod_pic": "http://x/p.jpg"}
              ],
              "filters": {
                "1": [{"key": "area", "name": "地区", "value": [{"n": "全部", "v": ""}]}]
              }
            }
        """.trimIndent()

        val home = homeFromJson(site, raw)

        assertEquals(1, home.categories.size)
        assertEquals("电影", home.categories.first().name)
        assertEquals(1, home.categories.first().filters.size)
        assertEquals("片名", home.sections.first().items.first().name)
        assertEquals("http://x/p.jpg", home.sections.first().items.first().poster)
    }

    @Test
    fun `parses category page counts`() {
        val raw = """
            {
              "list": [{"vod_id": "a", "vod_name": "片名"}],
              "pagecount": 3,
              "total": 30
            }
        """.trimIndent()

        val page = categoryFromJson(site, raw, "1")

        assertEquals(1, page.items.size)
        assertEquals(3, page.pageCount)
        assertEquals(30, page.total)
    }

    @Test
    fun `parses json detail episodes`() {
        val raw = """
            {
              "list": [{
                "vod_id": "a",
                "vod_name": "片名",
                "vod_play_from": "线路A${'$'}${'$'}${'$'}线路B",
                "vod_play_url": "第1集${'$'}http://a/1.m3u8${'$'}${'$'}${'$'}第2集${'$'}http://b/1.m3u8"
              }]
            }
        """.trimIndent()

        val detail = detailFromJson(site, raw)

        assertEquals(2, detail.episodes.size)
        assertEquals(listOf("线路A", "线路B"), detail.playGroups)
        assertEquals("http://a/1.m3u8", detail.episodes[0].url)
        assertEquals("线路B", detail.episodes[1].group)
    }

    @Test
    fun `parses xml detail episodes`() {
        val raw = """
            <rss>
              <list pagecount="2" recordcount="20">
                <video>
                  <id>a</id>
                  <title>片名</title>
                  <dl>
                    <dt>线路A</dt>
                    <dd flag="线路A">第1集${'$'}http://a/1.m3u8#第2集${'$'}http://a/2.m3u8</dd>
                  </dl>
                </video>
              </list>
            </rss>
        """.trimIndent()

        val detail = detailFromXml(site, raw)

        assertEquals(2, detail.episodes.size)
        assertEquals("线路A", detail.episodes[0].group)
        assertEquals("http://a/2.m3u8", detail.episodes[1].url)
    }

    @Test
    fun `search drops invalid posters`() {
        val raw = """
            {
              "list": [
                {"vod_id": "a", "vod_name": "A", "vod_pic": "null"},
                {"vod_id": "b", "vod_name": "B", "vod_pic": "http://x/b.jpg"}
              ]
            }
        """.trimIndent()

        val items = searchFromJson(site, raw)

        assertEquals(2, items.size)
        assertNull(items[0].poster)
        assertEquals("http://x/b.jpg", items[1].poster)
        assertTrue(items.all { it.siteKey == "s1" })
    }
}
