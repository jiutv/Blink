package com.github.catvod.spider

import com.blinkbox.tv.spider.SpiderInstanceBridge

/**
 * 宿主侧 `com.github.catvod.spider.Proxy` 兼容入口。
 *
 * 部分壳站会把 `com.github.catvod.spider.Proxy` 从自身 dex 排除，改由宿主提供：
 * 它需要用真实代理端口拼地址，并把 `/proxy?do=...` 转发回当前站点 Spider。
 */
object Proxy {

    @JvmStatic
    fun set(port: Int) {
        com.github.catvod.Proxy.set(port)
    }

    @JvmStatic
    fun getPort(): Int = com.github.catvod.Proxy.getPort()

    @JvmStatic
    fun getUrl(): String = com.github.catvod.Proxy.getUrl(true)

    @JvmStatic
    fun getUrl(local: Boolean): String = com.github.catvod.Proxy.getUrl(local)

    @JvmStatic
    fun getProxyUrl(): String = getUrl(true)

    @JvmStatic
    fun getProxyUrl(local: Boolean): String = getUrl(local)

    /** 壳站常用入口：拼出带 do 参数的本地代理地址。 */
    @JvmStatic
    fun getProxyUrlDo(doValue: String): String =
        getUrl(true) + "?" + if (doValue.startsWith("do=")) doValue else "do=$doValue"

    @JvmStatic
    fun proxy(params: Map<String, String>?): Array<Any?>? =
        SpiderInstanceBridge.proxyInvoke(params)
}
