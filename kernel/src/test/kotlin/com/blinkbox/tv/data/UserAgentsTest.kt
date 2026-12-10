package com.blinkbox.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class UserAgentsTest {

    @Test
    fun `占位符替换为真实 UA`() {
        assertEquals(UserAgents.MOBILE, UserAgents.resolve("MOBILE_UA"))
        assertEquals(UserAgents.MOBILE, UserAgents.resolve("android_ua"))
        assertEquals(UserAgents.PC, UserAgents.resolve("PC_UA"))
        assertEquals(UserAgents.PC, UserAgents.resolve(" computer_ua "))
    }

    @Test
    fun `普通 UA 原样返回并去除首尾空白`() {
        assertEquals("Custom/1.0", UserAgents.resolve(" Custom/1.0 "))
        assertNull(UserAgents.resolve(null))
        assertNull(UserAgents.resolve("   "))
    }

    @Test
    fun `只替换 user-agent 且大小写不敏感`() {
        val headers = linkedMapOf("User-Agent" to "MOBILE_UA", "Referer" to "https://example.com")
        val out = UserAgents.resolveHeaders(headers)
        assertEquals(UserAgents.MOBILE, out["User-Agent"])
        assertEquals("https://example.com", out["Referer"])
    }

    @Test
    fun `无需替换时返回原 Map`() {
        val empty = emptyMap<String, String>()
        assertSame(empty, UserAgents.resolveHeaders(empty))

        val plain = mapOf("Accept" to "text/html")
        assertSame(plain, UserAgents.resolveHeaders(plain))
    }
}
