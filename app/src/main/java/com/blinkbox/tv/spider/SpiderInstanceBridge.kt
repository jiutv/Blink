package com.blinkbox.tv.spider

import com.github.catvod.crawler.Spider

import java.util.concurrent.ConcurrentHashMap

/**
 * 站点 Spider 实例的代理路由表。
 *
 * 壳站（如 HxqAmns）的播放地址指向 `http://127.0.0.1:<port>/proxy?do=...`，
 * 这类请求没有 JAR 内的 `Proxy` 静态入口，需要按 siteKey（或最近使用的实例）
 * 转发给对应 Spider 的 `proxy()/proxyLocal()`。
 *
 * 与 [JarProxyBridge] 互补：先走 JAR 自带 Proxy，未命中再走实例。
 */
object SpiderInstanceBridge {

    private val spiders = ConcurrentHashMap<String, Spider>()

    @Volatile
    private var recent: Spider? = null

    // 防止 Spider 内部又调用宿主 Proxy 造成递归
    private val invoking = ThreadLocal.withInitial { false }

    fun register(siteKey: String, spider: Spider) {
        if (siteKey.isNotBlank()) spiders[siteKey] = spider
        recent = spider
    }

    fun proxyInvoke(params: Map<String, String>?): Array<Any?>? {
        if (invoking.get()) return null
        invoking.set(true)
        try {
            return invokeInternal(params)
        } finally {
            invoking.set(false)
        }
    }

    private fun invokeInternal(params: Map<String, String>?): Array<Any?>? {
        val siteKey = params?.get("siteKey").orEmpty()
        val candidates = buildList {
            spiders[siteKey]?.let(::add)
            recent?.let(::add)
            addAll(spiders.values)
        }.distinct()
        for (spider in candidates) {
            val result = runCatching { spider.proxy(params) }.getOrNull()
            if (result != null) return result
        }
        return null
    }
}
