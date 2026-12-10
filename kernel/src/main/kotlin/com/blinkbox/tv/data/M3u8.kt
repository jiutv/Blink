package com.blinkbox.tv.data

import java.math.BigDecimal
import java.util.concurrent.ConcurrentHashMap
import java.util.logging.Level
import java.util.logging.Logger
import java.util.regex.Pattern

/**
 * M3U8 去广告引擎（移植自 AVBox）。
 *
 * 处理思路：
 * 1. 少数派 URL 过滤：同一播放列表里重复度最高的分片前缀视为正片，其余视为广告；
 * 2. 规则清洗：按配置的 ads 规则、广告域名、广告关键路径、SCTE/CUE 标记剔除分片；
 * 3. 分片组清洗：按 DISCONTINUITY 分组，剔除短小且带广告特征的分组；
 * 4. 精度/帧率特征：广告分片常与正片的时长精度或帧率不一致，按分组剔除；
 * 5. 兜底：删除比例过高或结果不可播放时返回原片。
 *
 * 对外只暴露 [updateAds]、[purify]、[isAd]。[currentAdCount] 记录最近一次净化删除的分片数。
 */
object M3u8 {
    private const val TAG = "M3u8"

    private const val TIMES_NO_AD = 15

    private val REGEX_X_DISCONTINUITY = Pattern.compile("#EXT-X-DISCONTINUITY[\\s\\S]*?(?=#EXT-X-DISCONTINUITY|$)")
    private val REGEX_MEDIA_DURATION = Pattern.compile(TAG_MEDIA_DURATION + ":([\\d\\.]+)\\b")

    private val patternCache = ConcurrentHashMap<String, Pattern>()

    /** 最近一次 [purify] 删除的分片数量。 */
    @JvmField
    var currentAdCount: Int = 0

    private enum class RuleKind { TAG, DURATION, URL }

    private class AdRule(
        val raw: String,
        val kind: RuleKind,
        val pattern: Pattern?,
    )

    @Volatile
    private var adRules: List<AdRule> = emptyList()

    /**
     * 配置 ads 规则。
     *
     * - 含 `#EXT-X-DISCONTINUITY` / `#EXTINF` 的规则按原始正则匹配分片组；
     * - 可解析为数字的规则按首/尾分片时长前缀匹配（以 `-` 开头时匹配最后一段时长）；
     * - 其余规则作为分片 URL 规则：含 `*` / `?` 时按通配符处理，否则按正则处理（不区分大小写）。
     */
    @JvmStatic
    fun updateAds(rules: List<String>) {
        adRules = compileRules(rules)
    }

    /**
     * 判断某个媒体地址是否为广告地址。
     *
     * @param baseUrl 当前播放列表地址，用于把相对地址解析成绝对地址
     * @param url     待判断的地址（可为相对地址）
     */
    @JvmStatic
    fun isAd(baseUrl: String, url: String): Boolean {
        val absolute = resolveUrl(baseUrl, url)
        if (absolute.isEmpty()) return false
        return matchesUrlRule(absolute) || hasAdDomain(absolute) || isAdSegmentUri(absolute)
    }

    /**
     * 净化 m3u8 文本。
     *
     * @param content m3u8 原文
     * @param baseUrl 播放列表地址，用于解析相对分片 / KEY / MAP 地址
     * @return 净化后的完整 m3u8；输入非法或处理异常时返回 null（调用方应回退原片）；
     *         未检测到广告时原样返回 [content]，此时 [currentAdCount] 为 0
     */
    @JvmStatic
    fun purify(content: String?, baseUrl: String): String? {
        currentAdCount = 0
        val start = System.currentTimeMillis()
        var text = content ?: return null
        if (text.isEmpty()) return null
        if (text.startsWith("\ufeff")) text = text.substring(1)
        if (!text.startsWith("#EXTM3U")) return null

        return try {
            val totalSegments = countSegments(text)

            var result: String? = removeMinorityUrl(baseUrl, text)
            result = if (result != null && currentAdCount > 0) get(baseUrl, result) else get(baseUrl, text)
            result = keepVodEndList(text, result)

            if (totalSegments > 0 && currentAdCount > totalSegments * 0.5) {
                M3u8Log.e(TAG, "removed too many segments $currentAdCount/$totalSegments, using original")
                currentAdCount = 0
                result = text
            }
            if (currentAdCount > 0 && !isPlayableMediaPlaylist(result)) {
                M3u8Log.e(TAG, "invalid playlist after ad removal, using original")
                currentAdCount = 0
                result = text
            }

            if (currentAdCount == 0) {
                text
            } else {
                M3u8Log.i(TAG, "cost ${System.currentTimeMillis() - start}ms, removed $currentAdCount segments")
                result
            }
        } catch (th: Throwable) {
            M3u8Log.e(TAG, "purify failed, fallback to original", th)
            currentAdCount = 0
            null
        }
    }

    private fun compileRules(rawRules: List<String>): List<AdRule> {
        val out = ArrayList<AdRule>()
        for (raw in rawRules) {
            val rule = raw.trim()
            if (rule.isEmpty()) continue
            when {
                rule.contains(TAG_DISCONTINUITY) || rule.contains(TAG_MEDIA_DURATION) -> {
                    if (canCompile(rule)) out.add(AdRule(rule, RuleKind.TAG, null))
                }

                isDurationRule(rule) -> out.add(AdRule(rule, RuleKind.DURATION, null))

                else -> {
                    val regex = wildcardToRegex(rule)
                    val pattern = runCatching {
                        Pattern.compile(regex, Pattern.CASE_INSENSITIVE)
                    }.getOrNull() ?: runCatching {
                        Pattern.compile(Pattern.quote(rule), Pattern.CASE_INSENSITIVE)
                    }.getOrNull()
                    if (pattern != null) out.add(AdRule(rule, RuleKind.URL, pattern))
                }
            }
        }
        return out
    }

    private fun canCompile(regex: String): Boolean =
        runCatching { Pattern.compile(regex) }.isSuccess

    private fun isDurationRule(rule: String): Boolean = rule.toDoubleOrNull() != null

    private fun wildcardToRegex(rule: String): String {
        val hasRegexMeta = rule.any {
            it == '(' || it == ')' || it == '[' || it == ']' || it == '{' || it == '}' ||
                it == '\\' || it == '|' || it == '^' || it == '$' || it == '+'
        }
        if (hasRegexMeta || (!rule.contains('*') && !rule.contains('?'))) return rule
        val sb = StringBuilder()
        for (c in rule) {
            when {
                c == '*' -> sb.append(".*")
                c == '?' -> sb.append('.')
                c.isLetterOrDigit() || c == '_' -> sb.append(c)
                else -> sb.append('\\').append(c)
            }
        }
        return sb.toString()
    }

    internal fun matchesUrlRule(url: String): Boolean {
        for (rule in adRules) {
            if (rule.kind == RuleKind.URL && rule.pattern != null && rule.pattern.matcher(url).find()) {
                return true
            }
        }
        return false
    }

    private fun pattern(regex: String, flags: Int = 0): Pattern {
        val key = if (flags == 0) regex else "$flags:$regex"
        return patternCache.getOrPut(key) { Pattern.compile(regex, flags) }
    }

    internal fun split(content: String, delimiterRegex: String): List<String> =
        pattern(delimiterRegex).split(content).toList()

    private fun countSegments(content: String): Int {
        var total = 0
        for (line in split(content, if (content.contains("\r\n")) "\r\n" else "\n")) {
            if (line.isNotEmpty() && line[0] != '#') total += 1
        }
        return total
    }

    private fun maxPercent(preUrlMap: HashMap<String, Int>): Double {
        var maxTimes = 0
        var totalTimes = 0
        for (entry in preUrlMap.entries) {
            if (entry.value > maxTimes) {
                maxTimes = entry.value
            }
            totalTimes += entry.value
        }
        return maxTimes * 1.0 / (totalTimes * 1.0)
    }

    private fun removeMinorityUrl(baseUrl: String, content: String): String? {
        val linesplit = if (content.contains("\r\n")) "\r\n" else "\n"
        val lines = split(content, linesplit)

        var totalSegments = 0
        for (line in lines) {
            if (line.isNotEmpty() && line[0] != '#') {
                totalSegments += 1
            }
        }

        val preUrlMap = HashMap<String, Int>()
        for (line in lines) {
            if (line.isEmpty() || line[0] == '#') {
                continue
            }
            val absoluteUrl = toAbsoluteUrl(baseUrl, line)
            val ilast = absoluteUrl.lastIndexOf('.')
            if (ilast <= 4) {
                continue
            }
            val preUrl = absoluteUrl.substring(0, ilast - 4)
            val cnt = preUrlMap[preUrl]
            if (cnt != null) {
                preUrlMap[preUrl] = cnt + 1
            } else {
                preUrlMap[preUrl] = 1
            }
        }
        if (preUrlMap.size <= 1) return null
        var domainFiltering = false
        if (maxPercent(preUrlMap) < 0.8) {
            preUrlMap.clear()
            for (line in lines) {
                if (line.isEmpty() || line[0] == '#') {
                    continue
                }
                val absoluteUrl = toAbsoluteUrl(baseUrl, line)
                if (!absoluteUrl.startsWith("http://") && !absoluteUrl.startsWith("https://")) {
                    return null
                }
                val ifirst = absoluteUrl.indexOf('/', 9)
                if (ifirst <= 0) {
                    continue
                }
                val preUrl = absoluteUrl.substring(0, ifirst)
                val cnt = preUrlMap[preUrl]
                if (cnt != null) {
                    preUrlMap[preUrl] = cnt + 1
                } else {
                    preUrlMap[preUrl] = 1
                }
            }
            if (preUrlMap.size <= 1) return null
            if (maxPercent(preUrlMap) < 0.8) {
                return null
            }
            var allDomainsExceedThreshold = true
            for (count in preUrlMap.values) {
                if (count <= TIMES_NO_AD) {
                    allDomainsExceedThreshold = false
                    break
                }
            }
            if (allDomainsExceedThreshold) return null
            domainFiltering = true
        }

        var maxTimes = 0
        var maxTimesPreUrl = ""
        for (entry in preUrlMap.entries) {
            if (entry.value > maxTimes) {
                maxTimesPreUrl = entry.key
                maxTimes = entry.value
            }
        }
        if (maxTimes == 0) return null

        M3u8Log.i(TAG, "url pattern count ${preUrlMap.size}, maxTimes $maxTimes, total $totalSegments")

        val filtered = StringBuilder()
        val pendingSegmentTags = ArrayList<String>()
        for (i in lines.indices) {
            val item = lines[i].trim { it <= ' ' }
            if (item.isEmpty()) {
                if (pendingSegmentTags.isEmpty()) appendLine(filtered, lines[i], linesplit)
                else pendingSegmentTags.add(lines[i])
                continue
            }
            if (item[0] == '#') {
                val output = if (hasUriAttribute(item)) resolveUriLine(baseUrl, lines[i]) else lines[i]
                if (isSegmentTag(item)) pendingSegmentTags.add(output)
                else {
                    flush(filtered, pendingSegmentTags, linesplit)
                    appendLine(filtered, output, linesplit)
                }
                continue
            }

            val absoluteUrl = toAbsoluteUrl(baseUrl, lines[i])
            if (shouldKeepMediaUrl(absoluteUrl, domainFiltering, maxTimesPreUrl, preUrlMap)) {
                flush(filtered, pendingSegmentTags, linesplit)
                appendLine(filtered, absoluteUrl, linesplit)
            } else {
                pendingSegmentTags.clear()
                currentAdCount += 1
            }
        }

        if (totalSegments > 0 && currentAdCount > totalSegments * 0.3) {
            M3u8Log.i(TAG, "suspicious ad count $currentAdCount/$totalSegments, skipping url filtering")
            currentAdCount = 0
            return null
        }

        return normalizeMediaPlaylist(filtered.toString())
    }

    private fun shouldKeepMediaUrl(
        absoluteUrl: String,
        domainFiltering: Boolean,
        maxTimesPreUrl: String,
        preUrlMap: HashMap<String, Int>,
    ): Boolean {
        if (!domainFiltering) return absoluteUrl.startsWith(maxTimesPreUrl)
        val ifirst = absoluteUrl.indexOf('/', 9)
        val domain = if (ifirst > 0) absoluteUrl.substring(0, ifirst) else absoluteUrl
        val cnt = preUrlMap[domain]
        return domain == maxTimesPreUrl || (cnt != null && cnt > TIMES_NO_AD)
    }

    private fun get(baseUrl: String, content: String): String {
        var line = resolveContent(baseUrl, content)
        line = clean(line)
        line = cleanCommonAdMarkers(line, baseUrl)
        if (hasEndList(line) && line.contains(TAG_DISCONTINUITY)) {
            line = cleanDecimalPrecisionGroups(line)
            line = cleanFrameRateGroups(line)
        }
        return cleanDiscontinuityGroups(line)
    }

    private fun clean(line: String): String {
        val rules = adRules
        var result = line
        var needScan = false
        for (ad in rules) {
            when (ad.kind) {
                RuleKind.TAG -> if (ad.raw.contains(TAG_DISCONTINUITY) || ad.raw.contains(TAG_MEDIA_DURATION)) {
                    result = scanAd(result, ad.raw)
                }

                RuleKind.DURATION -> needScan = true
                RuleKind.URL -> Unit
            }
        }
        return if (needScan) scan(result) else result
    }

    private fun resolveContent(baseUrl: String, content: String): String {
        val normalized = content.replace(Regex("\r\n"), "\n")
        val sb = StringBuilder()
        for (line in split(normalized, "\n")) {
            sb.append(if (shouldResolve(line)) resolve(baseUrl, line.trim { it <= ' ' }) else line).append("\n")
        }
        return sb.toString()
    }

    private fun scanAd(line: String, tagAd: String): String {
        val adPattern = runCatching { pattern(tagAd) }.getOrNull() ?: return line
        val matcher = adPattern.matcher(line)
        val needRemoveAd = ArrayList<String>()
        while (matcher.find()) {
            val group = matcher.group()
            val groupCleaned = group.replace(TAG_ENDLIST, "")
            val durationMatcher = REGEX_MEDIA_DURATION.matcher(group)
            var count = 0
            while (durationMatcher.find()) {
                count += 1
            }
            needRemoveAd.add(groupCleaned)
            currentAdCount += count
        }
        var result = line
        for (rem in needRemoveAd) {
            result = result.replace(rem, "")
        }
        return result
    }

    private fun scan(line: String): String {
        val durationRules = adRules.filter { it.kind == RuleKind.DURATION }
        if (durationRules.isEmpty()) return line
        val matcher = REGEX_X_DISCONTINUITY.matcher(line)
        val needRemoveAd = ArrayList<String>()
        while (matcher.find()) {
            val group = matcher.group()
            val groupCleaned = group.replace(TAG_ENDLIST, "")
            val durationMatcher = REGEX_MEDIA_DURATION.matcher(group)
            var first = BigDecimal.ZERO
            var last = BigDecimal.ZERO
            var total = BigDecimal.ZERO
            var count = 0
            while (durationMatcher.find()) {
                if (first == BigDecimal.ZERO) first = BigDecimal(durationMatcher.group(1))
                last = BigDecimal(durationMatcher.group(1))
                total = total.add(last)
                count += 1
            }

            val firstStr = first.toString()
            val lastStr = last.toString()
            val totalStr = total.toString()
            for (rule in durationRules) {
                val ad = rule.raw
                if (ad.startsWith("-")) {
                    val adClean = ad.substring(1)
                    if (lastStr.startsWith(adClean)) {
                        needRemoveAd.add(groupCleaned)
                        currentAdCount += count
                        break
                    }
                } else {
                    if (firstStr.startsWith(ad) || totalStr.startsWith(ad)) {
                        needRemoveAd.add(groupCleaned)
                        currentAdCount += count
                        break
                    }
                }
            }
        }
        var result = line
        for (rem in needRemoveAd) {
            result = result.replace(rem, "")
        }
        return result
    }
}

/** :kernel 内的轻量日志；Android 上 java.util.logging 输出会进入 logcat。 */
internal object M3u8Log {
    private val logger: Logger = Logger.getLogger("M3u8")

    fun i(tag: String, message: String) {
        logger.info("$tag: $message")
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            logger.log(Level.SEVERE, "$tag: $message", throwable)
        } else {
            logger.severe("$tag: $message")
        }
    }
}
