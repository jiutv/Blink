package com.blinkbox.tv.data

import com.blinkbox.tv.model.SiteConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpiderMappingTest {

    private val site = SiteConfig(
        key = "s1",
        name = "测试站",
        type = 3,
        api = "https://api.example.com",
    )

    @Test
    fun `home maps classes filters and sections`() {
        val raw = """
            {
              "class": [
                {
                  "type_id": "1",
                  "type_name": "电影",
                  "filters": [
                    {
                      "key": "area",
                      "name": "地区",
                      "value": [
                        {"n": "全部", "v": ""},
                        {"n": "国产", "v": "cn"}
                      ]
                    }
                  ]
                }
              ],
              "list": [
                {"vod_id": "m1", "vod_name": "片名", "type_name": "电影", "vod_pic": "/img/a.jpg"}
              ]
            }
        """.trimIndent()

        val feed = parseSpiderHome(site, raw, null)

        assertEquals("s1", feed.siteKey)
        assertEquals(1, feed.categories.size)
        assertEquals("电影", feed.categories[0].name)
        assertEquals(1, feed.categories[0].filters.size)
        assertEquals(2, feed.categories[0].filters[0].values.size)
        assertEquals(1, feed.sections.size)
        assertEquals("片名", feed.sections[0].items[0].name)
        assertEquals(
            "https://api.example.com/img/a.jpg",
            feed.sections[0].items[0].poster,
        )
        assertEquals("m1", feed.banner?.id)
    }

    @Test
    fun `home merges homeVod items without duplicates`() {
        val raw = """{"list": [{"vod_id": "m1", "vod_name": "片名"}]}"""
        val vod = """{"list": [{"vod_id": "m1", "vod_name": "片名"}, {"vod_id": "m2", "vod_name": "新片"}]}"""

        val feed = parseSpiderHome(site, raw, vod)

        val items = feed.sections.flatMap { it.items }
        assertEquals(listOf("m1", "m2"), items.map { it.id })
    }

    @Test
    fun `detail maps play groups and episodes`() {
        val raw = """
            {
              "list": [
                {
                  "vod_id": "m1",
                  "vod_name": "片名",
                  "vod_play_from": "线路1${'$'}${'$'}${'$'}线路2",
                  "vod_play_url": "第1集${'$'}http://a/1.m3u8#第2集${'$'}http://a/2.m3u8${'$'}${'$'}${'$'}第1集${'$'}http://b/1.m3u8"
                }
              ]
            }
        """.trimIndent()

        val detail = parseSpiderDetail(site, raw, "fallback")

        assertEquals(listOf("线路1", "线路2"), detail.playGroups)
        assertEquals(3, detail.episodes.size)
        assertEquals("第1集", detail.episodes[0].name)
        assertEquals("http://a/1.m3u8", detail.episodes[0].url)
        assertEquals("线路2", detail.episodes[2].group)
    }

    @Test
    fun `detail without poster keeps null`() {
        val raw = """{"list": [{"vod_id": "m1", "vod_name": "片名"}]}"""

        val detail = parseSpiderDetail(site, raw, "fallback")

        assertNotNull(detail.item)
        assertEquals(null, detail.item.poster)
        assertTrue(detail.episodes.isEmpty())
    }
}
