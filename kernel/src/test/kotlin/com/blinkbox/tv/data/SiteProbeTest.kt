package com.blinkbox.tv.data

import com.blinkbox.tv.model.SiteConfig
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class SiteProbeTest {

    private fun site(type: Int, api: String = "https://api.example.com/api.php") =
        SiteConfig(key = "k$type", name = "站点$type", type = type, api = api)

    @Test
    fun `type 0 home falls back from ac list to ac home`() {
        assertEquals(
            listOf(
                "https://api.example.com/api.php?ac=list",
                "https://api.example.com/api.php?ac=home",
            ),
            TvBoxRequest.home(site(0)),
        )
        assertEquals(
            listOf("https://api.example.com/api.php?ac=home"),
            TvBoxRequest.home(site(1)),
        )
        assertEquals(
            listOf("https://api.example.com/api.php?token=1&ac=home"),
            TvBoxRequest.home(site(4, "https://api.example.com/api.php?token=1")),
        )
    }

    @Test
    fun `api with query string joins with ampersand`() {
        assertEquals(
            "https://api.example.com/x?token=1&ac=home",
            TvBoxRequest.join("https://api.example.com/x?token=1", "ac=home"),
        )
    }

    @Test
    fun `type 1 category tries category then detail`() {
        val plan = TvBoxRequest.category(site(1), "1", 2, """{"area":"大陆"}""")
        assertEquals(2, plan.size)
        assertTrue(plan[0].startsWith("https://api.example.com/api.php?ac=category&t=1&pg=2&filter=true&f="))
        assertTrue(plan[1].startsWith("https://api.example.com/api.php?ac=detail&t=1&pg=2&filter=true&f="))
    }

    @Test
    fun `type 4 category carries base64 ext and site extend`() {
        val plan = TvBoxRequest.category(site(4), "1", 1, "", "https://api.example.com/ext.json")
        assertTrue(plan.single().contains("ac=detail&filter=true&t=1&pg=1&ext="))
        assertTrue(plan.single().endsWith("&extend=https%3A%2F%2Fapi.example.com%2Fext.json"))
    }

    @Test
    fun `detail uses videolist for type 0 and detail for others`() {
        assertTrue(TvBoxRequest.detail(site(0), "42").single().contains("ac=videolist&ids=42"))
        assertTrue(TvBoxRequest.detail(site(1), "42").single().contains("ac=detail&ids=42"))
        assertTrue(
            TvBoxRequest.detail(site(4), "42", "ext-value").single()
                .endsWith("ac=detail&ids=42&extend=ext-value"),
        )
    }

    @Test
    fun `search plans keep legacy fallbacks`() {
        val type0 = TvBoxRequest.search(site(0), "测试", quick = true)
        assertEquals(3, type0.size)
        assertTrue(type0[0].endsWith("wd=%E6%B5%8B%E8%AF%95"))
        assertTrue(type0[1].contains("ac=detail&quick=true"))
        assertTrue(type0[2].contains("ac=video&wd="))
        assertEquals(2, TvBoxRequest.search(site(1), "ab", quick = false).size)
        assertEquals(1, TvBoxRequest.search(site(4), "ab", quick = false).size)
    }

    @Test
    fun `classify maps network and data failures`() {
        assertEquals(FailKind.DNS, ProbeRules.classify(UnknownHostException("api.example.com")))
        assertEquals(FailKind.CONNECT, ProbeRules.classify(SocketTimeoutException("timeout")))
        assertEquals(FailKind.CONNECT, ProbeRules.classify(ConnectException("refused")))
        assertEquals(FailKind.HTTP, ProbeRules.classify(IOException("HTTP 403")))
        assertEquals(FailKind.HTTP, ProbeRules.classify(null, code = 503))
        assertEquals(FailKind.BODY, ProbeRules.classify(null, code = 200, body = "<html><body>404</body></html>"))
        assertEquals(FailKind.JSON, ProbeRules.classify(SerializationException("bad json")))
        assertEquals(FailKind.SCHEMA, ProbeRules.classify(IllegalStateException("详情为空")))
        assertEquals(FailKind.NONE, ProbeRules.classify(null, code = 200, body = """{"list":[]}"""))
    }

    @Test
    fun `hint explains http status`() {
        assertTrue(ProbeRules.hint(FailKind.HTTP, 403).contains("UA"))
        assertTrue(ProbeRules.hint(FailKind.HTTP, 404).contains("接口地址"))
        assertTrue(ProbeRules.hint(FailKind.DNS).contains("DoH"))
        assertTrue(ProbeRules.hint(FailKind.BODY).contains("网页"))
    }

    @Test
    fun `preview strips bom marks html and truncates`() {
        assertEquals("(空响应)", ProbeRules.preview("  \n "))
        assertEquals("[HTML] <html>err</html>", ProbeRules.preview("\uFEFF<html>err</html>"))
        val long = "a".repeat(300)
        assertEquals(241, ProbeRules.preview(long, max = 240).length)
    }

    @Test
    fun `redact hides credentials`() {
        val redacted = ProbeRules.redact(mapOf("Cookie" to "session=abcdef", "Referer" to "https://a.com"))
        assertEquals("sess***", redacted["Cookie"])
        assertEquals("https://a.com", redacted["Referer"])
    }

    @Test
    fun `report verdict and copy text describe failure stage`() {
        val failed = ProbeReport(
            title = "站点A",
            steps = listOf(
                ProbeStep(ProbeStage.HOME, ProbeStatus.FAIL, failKind = FailKind.HTTP, hint = "补 UA"),
            ),
        )
        assertEquals("失败", failed.verdict)
        assertTrue(failed.failureTitle.contains("首页接口"))
        assertTrue(failed.copyText.contains("站点A"))
        assertTrue(failed.copyText.contains("补 UA"))

        val healthy = ProbeReport(
            title = "站点B",
            steps = listOf(ProbeStep(ProbeStage.HOME, ProbeStatus.OK)),
        )
        assertEquals("正常", healthy.verdict)
        assertFalse(healthy.copyText.contains("失败"))
    }
}
