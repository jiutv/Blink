package com.blinkbox.tv.ipc

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpiderProtocolTest {

    @Test
    fun `disabled message is recognised`() {
        assertTrue(SpiderProtocol.isDisabledMessage("${SpiderProtocol.ERR_DISABLED_PREFIX}JAR 已停用"))
        assertFalse(SpiderProtocol.isDisabledMessage("架构不兼容"))
        assertFalse(SpiderProtocol.isDisabledMessage(""))
        assertFalse(SpiderProtocol.isDisabledMessage(null))
    }

    @Test
    fun `incompatible message is recognised`() {
        assertTrue(SpiderProtocol.isIncompatibleMessage("JAR 架构不兼容"))
        assertTrue(SpiderProtocol.isIncompatibleMessage("ZIP/Dex 文件损坏"))
        assertTrue(SpiderProtocol.isIncompatibleMessage("UnsatisfiedLinkError: libquickjs"))
        assertFalse(SpiderProtocol.isIncompatibleMessage("网络超时"))
        assertFalse(SpiderProtocol.isIncompatibleMessage(null))
    }
}
