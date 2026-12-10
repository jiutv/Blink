package com.blinkbox.tv.data

import android.os.Bundle

/**
 * :spider 进程调用端口。
 *
 * data 层只依赖此接口，实现位于 `com.blinkbox.tv.spider.SpiderClient`，
 * 由 app 入口注入，避免 data 反向依赖 spider 包。
 */
interface SpiderTransport {

    suspend fun call(
        jarPath: String,
        sha256: String? = null,
        api: String,
        extend: String,
        action: String,
        configure: Bundle.() -> Unit = {},
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
    ): Result<String>

    /** 无需加载 JAR/JS 的进程内工具调用（如把 m3u8 内容存入代理服务）。 */
    suspend fun callUtility(
        action: String,
        timeoutMs: Long = DEFAULT_UTILITY_TIMEOUT_MS,
        configure: Bundle.() -> Unit = {},
    ): Result<String>

    companion object {
        const val DEFAULT_TIMEOUT_MS = 25_000L
        const val DEFAULT_UTILITY_TIMEOUT_MS = 8_000L
    }
}
