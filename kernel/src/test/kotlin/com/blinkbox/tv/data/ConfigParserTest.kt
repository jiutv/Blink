package com.blinkbox.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ConfigParser 是纯 JVM 逻辑（不依赖 Android API），用最小用例守住
 * 「标准配置 / JSONP 包裹 / 空配置」三条最容易回归的路径。
 */
class ConfigParserTest {

    @Test
    fun `parses standard tvbox config`() {
        val raw = """
            {
              "sites": [
                {"key": "a", "name": "A", "type": 3, "api": "csp_A"}
              ],
              "lives": [
                {"name": "G", "channels": [{"name": "C", "urls": ["http://example.com/1.m3u8"]}]}
              ]
            }
        """.trimIndent()

        val config = ConfigParser.parse(raw)

        assertEquals(1, config.sites.size)
        assertEquals("a", config.sites.first().key)
        assertEquals(1, config.lives.size)
        assertEquals(1, config.lives.first().channels.size)
    }

    @Test
    fun `tolerates jsonp wrapper and bom`() {
        val raw = "\uFEFFvar cfg = {\"sites\":[{\"key\":\"k\",\"name\":\"N\",\"type\":3,\"api\":\"csp_K\"}]};"

        val config = ConfigParser.parse(raw)

        assertEquals(1, config.sites.size)
        assertEquals("k", config.sites.first().key)
    }

    @Test
    fun `empty config reports warning instead of crashing`() {
        val config = ConfigParser.parse("{}")

        assertTrue(config.sites.isEmpty())
        assertTrue(config.lives.isEmpty())
        assertTrue(config.warnings.any { it.contains("没有解析到") })
    }
}
