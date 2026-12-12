package com.blinkbox.tv.data

import kotlinx.serialization.SerializationException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.net.ssl.SSLException

/** 检测链路里的业务阶段：失败时先看是哪一步。 */
enum class ProbeStage(val label: String) {
    CONFIG("配置源"),
    HOME("首页接口"),
    CATEGORY("分类接口"),
    SEARCH("搜索接口"),
    DETAIL("详情接口"),
    SPIDER("蜘蛛自检"),
}

/** 失败原因分类：决定给用户什么建议。 */
enum class FailKind(val label: String) {
    NONE("正常"),
    CONFIG("配置拉取"),
    DNS("域名解析"),
    CONNECT("连接/超时"),
    TLS("证书/TLS"),
    HTTP("HTTP 状态"),
    BODY("响应内容"),
    JSON("JSON 解析"),
    SCHEMA("接口字段"),
    EMPTY("空结果"),
    SPIDER("蜘蛛"),
    PARSE("解析接口"),
    UNKNOWN("未知"),
}

enum class ProbeStatus { OK, WARN, FAIL, SKIP }

/** 一次真实发出的请求（含重定向后的地址）。 */
data class ProbeExchange(
    val method: String = "GET",
    val url: String = "",
    val headers: Map<String, String> = emptyMap(),
    val code: Int = 0,
    val costMs: Long = 0L,
    val bytes: Int = 0,
    val bodyPreview: String = "",
    val errorClass: String = "",
    val errorMessage: String = "",
) {
    val ok: Boolean get() = errorClass.isBlank() && code in 200..299
}

data class ProbeStep(
    val stage: ProbeStage,
    val status: ProbeStatus = ProbeStatus.SKIP,
    val exchanges: List<ProbeExchange> = emptyList(),
    val note: String = "",
    val failKind: FailKind = FailKind.NONE,
    val hint: String = "",
) {
    val title: String get() = stage.label
    val costMs: Long get() = exchanges.sumOf { it.costMs }
    val lastUrl: String get() = exchanges.lastOrNull()?.url.orEmpty()

    companion object {
        fun skip(stage: ProbeStage, note: String) = ProbeStep(stage, ProbeStatus.SKIP, note = note)
    }
}

data class ProbeReport(
    val title: String,
    val subtitle: String = "",
    val siteKey: String = "",
    val siteType: Int = 0,
    val api: String = "",
    val requestHeaders: Map<String, String> = emptyMap(),
    val timeoutSeconds: Int = 0,
    val startedAt: Long = System.currentTimeMillis(),
    val steps: List<ProbeStep> = emptyList(),
) {
    val failedStep: ProbeStep? get() = steps.firstOrNull { it.status == ProbeStatus.FAIL }
    val warnStep: ProbeStep? get() = steps.firstOrNull { it.status == ProbeStatus.WARN }
    val ok: Boolean get() = failedStep == null && steps.any { it.status == ProbeStatus.OK }

    val verdict: String
        get() = when {
            failedStep != null -> "失败"
            warnStep != null -> "可用但有异常"
            steps.any { it.status == ProbeStatus.OK } -> "正常"
            else -> "未检测"
        }

    val failureTitle: String
        get() = failedStep?.let { "在「${it.title}」失败 · ${it.failKind.label}" }.orEmpty()

    val copyText: String get() = buildReportText(this)
}

/** 失败原因归类与文案，供检测页与诊断日志共用。 */
object ProbeRules {

    fun classify(error: Throwable?, code: Int = 0, body: String? = null): FailKind {
        if (error != null) {
            when (error) {
                is UnknownHostException -> return FailKind.DNS
                is SocketTimeoutException -> return FailKind.CONNECT
                is ConnectException -> return FailKind.CONNECT
                is SSLException -> return FailKind.TLS
                is SerializationException, is IllegalArgumentException -> {
                    // parseToJsonElement 抛序列化异常，jsonObject 类型不符抛参数异常
                    if (body.isNullOrBlank()) return FailKind.JSON
                    return if (looksLikeHtml(body)) FailKind.BODY else FailKind.JSON
                }

                is IOException -> {
                    val message = error.message.orEmpty()
                    return when {
                        message.contains("HTTP ") -> FailKind.HTTP
                        message.contains("超时") -> FailKind.CONNECT
                        else -> FailKind.CONNECT
                    }
                }

                else -> return when {
                    schemaMessages.any { error.message.orEmpty().contains(it) } -> FailKind.SCHEMA
                    else -> FailKind.UNKNOWN
                }
            }
        }
        if (code in 400..599) return FailKind.HTTP
        if (!body.isNullOrBlank()) {
            if (looksLikeHtml(body)) return FailKind.BODY
            val text = body.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
            if (text.isNotEmpty() && !text.startsWith("{") && !text.startsWith("[")) return FailKind.JSON
        }
        return FailKind.NONE
    }

    fun hint(kind: FailKind, code: Int = 0, raw: String? = null): String = when (kind) {
        FailKind.NONE -> ""
        FailKind.CONFIG -> "配置地址没拉到内容：检查地址是否可访问、是否需要鉴权，或换一条配置线路"
        FailKind.DNS -> "域名解析失败：检查网络与 DNS，可在设置里开启 DoH，或在配置 hosts 里做映射"
        FailKind.CONNECT -> "连接失败或超时：换网络重试；若配置了代理，检查代理是否可用"
        FailKind.TLS -> "TLS 握手失败：检查系统时间、代理中间人证书，或改用 http 地址"
        FailKind.HTTP -> when (code) {
            401, 403 -> "HTTP $code：源站拒绝了请求，多半缺 UA / Referer / Cookie，在站点 header 里补齐"
            404, 410 -> "HTTP $code：接口地址已失效，换源或联系源作者"
            429 -> "HTTP 429：请求过于频繁被限流，稍后再试"
            451 -> "HTTP 451：地区限制，需要代理"
            in 500..599 -> "HTTP $code：源站故障，稍后再试或换源"
            else -> "HTTP $code：请求被拒绝，见响应预览"
        }

        FailKind.BODY -> "返回的是网页而不是接口数据：该源已改成网页/嗅探模式，需要 WebView 解析"
        FailKind.JSON -> "响应不是合法 JSON：看预览里的实际内容，可能是错误页、加密串或空响应"
        FailKind.SCHEMA -> "接口返回但字段不兼容：缺少 list / vod_play_url 等关键字段，建议换源"
        FailKind.EMPTY -> "接口正常但没内容：可能分类 ID 或搜索关键词不匹配，也可能是该源已空"
        FailKind.SPIDER -> "蜘蛛执行失败：先跑「Spider 自检」，确认 JAR 已下载、脚本 action 已实现"
        FailKind.PARSE -> "解析接口失败：检查 parses 配置与解析 header"
        FailKind.UNKNOWN -> raw?.takeIf { it.isNotBlank() }?.let { "未归类错误：$it" }.orEmpty()
    }

    /** 响应预览：去掉 BOM、压缩空行、截断到 [max] 字，HTML 会显式标注。 */
    fun preview(raw: String?, max: Int = 240): String {
        // 先粗截断，避免几十 MB 的响应整份参与 split
        val text = raw.orEmpty().take(4000).trimStart('\uFEFF').trim()
        if (text.isEmpty()) return "(空响应)"
        val collapsed = text.split('\n').joinToString("\n") { it.trim() }
        val head = if (looksLikeHtml(collapsed)) "[HTML] $collapsed" else collapsed
        return if (head.length <= max) head else head.take(max) + "…"
    }

    /** header 脱敏：Cookie / Authorization / token 一类只留前 4 位。 */
    fun redact(headers: Map<String, String>): Map<String, String> = headers.mapValues { (name, value) ->
        if (sensitive.any { name.contains(it, ignoreCase = true) } && value.length > 4) {
            value.take(4) + "***"
        } else {
            value
        }
    }

    fun looksLikeHtml(raw: String): Boolean =
        raw.trimStart('\uFEFF', ' ', '\t', '\r', '\n').startsWith("<")

    fun readError(error: Throwable?): Pair<String, String> {
        if (error == null) return "" to ""
        val message = error.message.orEmpty()
            .lineSequence()
            .firstOrNull()
            ?.trim()
            ?.take(200)
            .orEmpty()
        return error.javaClass.simpleName to message
    }

    private val schemaMessages = listOf("详情为空", "缺少片名", "没有可播放线路", "缺少 ext")
    private val sensitive = listOf("cookie", "authorization", "token", "secret", "password", "key")
}

private fun buildReportText(report: ProbeReport): String = buildString {
    val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(report.startedAt))
    appendLine("BlinkBox 站点检测 · $time")
    appendLine("对象：${report.title}${if (report.subtitle.isBlank()) "" else "（${report.subtitle}）"}")
    if (report.api.isNotBlank()) appendLine("接口：${report.api}")
    appendLine("结论：${report.verdict}${report.failureTitle.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()}")
    if (report.timeoutSeconds > 0) appendLine("站点超时：${report.timeoutSeconds}s")
    if (report.requestHeaders.isNotEmpty()) {
        appendLine("请求头：")
        ProbeRules.redact(report.requestHeaders).forEach { (name, value) ->
            appendLine("  $name: $value")
        }
    }
    report.steps.forEachIndexed { index, step ->
        appendLine()
        appendLine("[${index + 1}] ${step.title} · ${statusLabel(step.status)}${costLabel(step.costMs)}")
        if (step.note.isNotBlank()) appendLine("  说明：${step.note}")
        if (step.hint.isNotBlank()) appendLine("  建议：${step.hint}")
        step.exchanges.forEach { exchange ->
            appendLine("  ${exchange.method} ${exchange.url}")
            val meta = buildString {
                if (exchange.code > 0) append("HTTP ${exchange.code} · ")
                append("${exchange.costMs}ms")
                if (exchange.bytes > 0) append(" · ${exchange.bytes} bytes")
            }
            appendLine("  $meta")
            if (exchange.errorClass.isNotBlank()) {
                appendLine("  错误：${exchange.errorClass}${exchange.errorMessage.takeIf { it.isNotBlank() }?.let { ": $it" }.orEmpty()}")
            }
            if (exchange.bodyPreview.isNotBlank()) appendLine("  预览：${exchange.bodyPreview}")
        }
    }
}

private fun statusLabel(status: ProbeStatus): String = when (status) {
    ProbeStatus.OK -> "通过"
    ProbeStatus.WARN -> "警告"
    ProbeStatus.FAIL -> "失败"
    ProbeStatus.SKIP -> "跳过"
}

private fun costLabel(costMs: Long): String = if (costMs > 0L) " · ${costMs}ms" else ""
