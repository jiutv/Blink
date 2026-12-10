package com.blinkbox.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class EpgParserTest {

    @Test
    fun `parses xmltv programmes with timezone offset`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <tv>
              <channel id="cctv1"><display-name>CCTV1</display-name></channel>
              <programme start="20260101190000 +0800" stop="20260101200000 +0800" channel="cctv1">
                <title lang="zh">新闻联播</title>
              </programme>
              <programme start="20260101203000 +0800" stop="20260101210000 +0800" channel="cctv1">
                <title>焦点访谈</title>
              </programme>
            </tv>
        """.trimIndent()

        val result = EpgParser.parse(xml)

        val programs = result.getValue("cctv1")
        assertEquals(2, programs.size)
        assertEquals("新闻联播", programs[0].title)
        assertEquals(Instant.parse("2026-01-01T11:00:00Z").toEpochMilli(), programs[0].startMs)
        assertEquals(Instant.parse("2026-01-01T12:00:00Z").toEpochMilli(), programs[0].endMs)
        assertEquals("焦点访谈", programs[1].title)
    }

    @Test
    fun `skips programmes with missing or invalid times`() {
        val xml = """
            <tv>
              <programme channel="c1"><title>无时间</title></programme>
              <programme start="20260101190000 +0800" stop="20260101180000 +0800" channel="c1">
                <title>结束早于开始</title>
              </programme>
              <programme start="20260101200000 +0800" stop="20260101210000 +0800" channel="c1">
                <title>正常节目</title>
              </programme>
            </tv>
        """.trimIndent()

        val programs = EpgParser.parse(xml).getValue("c1")
        assertEquals(1, programs.size)
        assertEquals("正常节目", programs[0].title)
    }

    @Test
    fun `parses channel json schedule`() {
        val json = """
            {
              "channel_name": "CCTV1",
              "date": "2026-01-01",
              "epgs": [
                {"title": "晚间新闻", "start": "19:00", "end": "19:30"},
                {"title": "纪录片", "start": "19:30", "end": "20:30"}
              ]
            }
        """.trimIndent()

        val programs = EpgParser.parseJson(json, "cctv1", "2026-01-01").getValue("CCTV1")

        assertEquals(2, programs.size)
        assertEquals("晚间新闻", programs[0].title)
        assertEquals("纪录片", programs[1].title)
        assertTrue(programs[0].startMs < programs[1].startMs)
    }

    @Test
    fun `returns empty for blank input`() {
        assertTrue(EpgParser.parse(" ").isEmpty())
        assertTrue(EpgParser.parseJson("{", "c1", "2026-01-01").isEmpty())
    }
}
