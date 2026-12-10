package com.blinkbox.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ConfigParser 的 golden 用例：全部使用接近真实 TVBox 配置的样本，
 * 锁定字段容错、相对路径、仓库聚合与警告这几条最容易回归的路径。
 */
class ConfigParserGoldenTest {

    private fun parse(raw: String, sourceUrl: String? = null) = ConfigParser.parse(raw, sourceUrl)

    @Test
    fun `parses standard sites and lives`() {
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

        val config = parse(raw)

        assertEquals(1, config.sites.size)
        assertEquals("a", config.sites.first().key)
        assertEquals("csp_A", config.sites.first().api)
        assertEquals(1, config.lives.size)
        assertEquals(1, config.lives.first().channels.size)
    }

    @Test
    fun `tolerates jsonp bom comments and trailing comma`() {
        val raw = "\uFEFFvar cfg = {/* block */\"sites\":[" +
            "{\"key\":\"k\",\"name\":\"N\",\"type\":3,\"api\":\"csp_K\"},// line\n],};"

        val config = parse(raw)

        assertEquals(1, config.sites.size)
        assertEquals("k", config.sites.first().key)
    }

    @Test
    fun `empty config reports warning instead of crashing`() {
        val config = parse("{}")

        assertTrue(config.sites.isEmpty())
        assertTrue(config.lives.isEmpty())
        assertTrue(config.warnings.any { it.contains("没有解析到") })
    }

    @Test
    fun `throws when config carries msg`() {
        assertThrows(IllegalArgumentException::class.java) {
            parse("""{"msg":"配置已失效"}""")
        }
    }

    @Test
    fun `config depot returns distinct lines`() {
        val raw = """
            {"urls":[
              "https://a.example.com/1.json",
              {"name":"B","url":"https://b.example.com/2.json"},
              {"api":"https://a.example.com/1.json"}
            ]}
        """.trimIndent()

        val config = parse(raw)

        assertEquals(2, config.depotLines.size)
        assertEquals("https://a.example.com/1.json", config.depotLines.first().url)
        assertEquals("B", config.depotLines[1].name)
        assertTrue(config.warnings.any { it.contains("配置仓库") })
    }

    @Test
    fun `sites present keeps config out of depot branch`() {
        val config = parse("""{"urls":["https://a.example.com/1.json"],"sites":[]}""")

        assertTrue(config.depotLines.isEmpty())
        assertTrue(config.warnings.any { it.contains("没有解析到") })
    }

    @Test
    fun `resolves relative api and ext against source url`() {
        val raw = """{"sites":[{"key":"a","name":"A","type":3,"api":"./api.php","ext":"./ext.js"}]}"""

        val site = parse(raw, "https://example.com/config/a.json").sites.single()

        assertEquals("https://example.com/config/api.php", site.api)
        assertEquals("https://example.com/config/ext.js", site.ext)
    }

    @Test
    fun `resolves parent relative api against source url`() {
        val raw = """{"sites":[{"key":"a","name":"A","type":3,"api":"../api.php"}]}"""

        val site = parse(raw, "https://example.com/config/a.json").sites.single()

        assertEquals("https://example.com/api.php", site.api)
    }

    @Test
    fun `normalizes protocol relative jar url`() {
        val raw = """{"sites":[{"api":"csp_A","type":3,"jar":"//cdn.example.com/a.jar"}]}"""

        val site = parse(raw).sites.single()

        assertEquals("https://cdn.example.com/a.jar", site.jar)
    }

    @Test
    fun `keeps clan and rtmp urls untouched`() {
        val raw = """
            {
              "sites":[{"api":"clan://tvbox/api","type":3}],
              "lives":"rtmp://live.example.com/app/stream"
            }
        """.trimIndent()

        val config = parse(raw)

        assertEquals("clan://tvbox/api", config.sites.single().api)
        assertEquals("rtmp://live.example.com/app/stream", config.lives.single().sourceUrl)
    }

    @Test
    fun `maps site types and warns unsupported`() {
        val raw = """
            {"sites":[
              {"api":"a","type":0},
              {"api":"b","type":1},
              {"api":"c","type":3},
              {"api":"d","type":4},
              {"api":"e","type":9}
            ]}
        """.trimIndent()

        val config = parse(raw)

        assertEquals(5, config.sites.size)
        assertTrue(config.sites[0].isWebApi)
        assertTrue(config.sites[1].isWebApi)
        assertTrue(config.sites[2].isSpider)
        assertTrue(config.sites[3].isWebApi)
        assertTrue(config.warnings.any { it.contains("1 个站点类型暂不支持") })
    }

    @Test
    fun `skips sites without api and warns`() {
        val raw = """{"sites":[{"name":"缺接口"},{"api":"csp_B","type":3}]}"""

        val config = parse(raw)

        assertEquals(1, config.sites.size)
        assertTrue(config.warnings.any { it.contains("已跳过 1 个字段不完整") })
    }

    @Test
    fun `dedupes sites by key and api`() {
        val raw = """{"sites":[{"key":"a","api":"csp_A","type":3},{"key":"a","api":"csp_A","type":3}]}"""

        assertEquals(1, parse(raw).sites.size)
    }

    @Test
    fun `defaults key to api hash and name to key`() {
        val site = parse("""{"sites":[{"api":"csp_X","type":3}]}""").sites.single()

        assertTrue(site.key.isNotBlank())
        assertEquals(site.key, site.name)
    }

    @Test
    fun `filter falls back to filterable flag`() {
        val site = parse("""{"sites":[{"api":"a","filterable":true}]}""").sites.single()

        assertTrue(site.filter)
    }

    @Test
    fun `coerces string booleans`() {
        val site = parse(
            """{"sites":[{"api":"a","searchable":"1","quickSearch":"yes","hide":"on"}]}""",
        ).sites.single()

        assertTrue(site.searchable)
        assertTrue(site.quickSearch)
        assertTrue(site.hide)
    }

    @Test
    fun `lives string becomes playlist group`() {
        val config = parse("""{"lives":"https://example.com/live.txt"}""")

        assertEquals("直播", config.lives.single().name)
        assertEquals("https://example.com/live.txt", config.lives.single().sourceUrl)
    }

    @Test
    fun `lives channels array maps fields`() {
        val raw = """
            {"lives":[{"name":"G","channels":[
              {"name":"C","urls":["http://e/1.m3u8","http://e/2.m3u8"],"logo":"http://l.png","tvg-id":"id1"}
            ]}]}
        """.trimIndent()

        val group = parse(raw).lives.single()
        val channel = group.channels.single()

        assertEquals("G", group.name)
        assertEquals("C", channel.name)
        assertEquals("http://e/1.m3u8", channel.url)
        assertEquals("http://l.png", channel.logo)
        assertEquals("G", channel.group)
        assertEquals("id1", channel.tvgId)
    }

    @Test
    fun `lives m3u url becomes group without channels`() {
        val group = parse("""{"lives":[{"name":"列表","url":"http://x/live.m3u"}]}""").lives.single()

        assertEquals("列表", group.name)
        assertTrue(group.channels.isEmpty())
        assertEquals("http://x/live.m3u", group.sourceUrl)
    }

    @Test
    fun `lives single stream url becomes one channel`() {
        val group = parse("""{"lives":[{"name":"单台","url":"http://x/live.flv"}]}""").lives.single()

        assertEquals(1, group.channels.size)
        assertEquals("单台", group.channels.single().name)
        assertEquals("http://x/live.flv", group.channels.single().url)
    }

    @Test
    fun `lives without channels is skipped with warning`() {
        val config = parse("""{"lives":[{"name":"空分组"}]}""")

        assertTrue(config.lives.isEmpty())
        assertTrue(config.warnings.any { it.contains("已跳过 1 个没有频道") })
    }

    @Test
    fun `parses flags from flag and ext`() {
        val raw = """
            {"parses":[
              {"name":"P","type":1,"url":"https://p.example.com/api","flag":["A","B"]},
              {"url":"https://q.example.com/api","ext":{"flag":["C"]}},
              {"url":""}
            ]}
        """.trimIndent()

        val parses = parse(raw).parses

        assertEquals(2, parses.size)
        assertEquals(listOf("A", "B"), parses[0].flags)
        assertEquals("https://q.example.com/api", parses[1].name)
        assertEquals(listOf("C"), parses[1].flags)
    }

    @Test
    fun `doh keeps only http entries and dedupes`() {
        val raw = """
            {"doh":[
              "https://dns.google/dns-query",
              "dns://filtered",
              "https://dns.google/dns-query",
              {"url":"https://cloudflare-dns.com/dns-query"}
            ]}
        """.trimIndent()

        val doh = parse(raw).doh

        assertEquals(2, doh.size)
        assertEquals("https://dns.google/dns-query", doh[0])
        assertEquals("https://cloudflare-dns.com/dns-query", doh[1])
    }

    @Test
    fun `proxy accepts objects and bare urls`() {
        val raw = """
            {"proxy":[
              {"name":"p","hosts":["a.com"],"urls":["http://127.0.0.1:8080"]},
              "socks5://1.2.3.4:1080"
            ]}
        """.trimIndent()

        val proxy = parse(raw).proxy

        assertEquals(2, proxy.size)
        assertEquals("p", proxy[0].name)
        assertEquals(listOf("a.com"), proxy[0].hosts)
        assertEquals(listOf("http://127.0.0.1:8080"), proxy[0].urls)
        assertEquals(listOf("*"), proxy[1].hosts)
        assertEquals(listOf("socks5://1.2.3.4:1080"), proxy[1].urls)
    }

    @Test
    fun `headers drop values containing newlines`() {
        val raw = """{"headers":{"a":"1","b":"x\ny"}}"""

        assertEquals(mapOf("a" to "1"), parse(raw).headers)
    }

    @Test
    fun `wallpaper resolves relative path`() {
        val config = parse("""{"wallpaper":"./bg.jpg"}""", "https://example.com/config/a.json")

        assertEquals("https://example.com/config/bg.jpg", config.wallpaper)
    }

    @Test
    fun `danmaku accepts only http template`() {
        assertNull(parse("""{"danmaku":true}""").danmaku)
        assertEquals("https://x.example.com/d.xml", parse("""{"danmaku":"https://x.example.com/d.xml"}""").danmaku)
    }

    @Test
    fun `playableSites filters and falls back to global spider`() {
        val raw = """
            {
              "spider":"./spider/custom.jar",
              "sites":[
                {"key":"a","api":"csp_A","type":3},
                {"key":"b","api":"csp_B","type":3,"hide":true},
                {"key":"c","api":"https://c.example.com/api","type":2}
              ]
            }
        """.trimIndent()

        val playable = parse(raw, "https://example.com/config/a.json").playableSites()

        assertEquals(1, playable.size)
        assertEquals("a", playable.single().key)
        assertEquals("https://example.com/config/spider/custom.jar", playable.single().jar)
    }
}
