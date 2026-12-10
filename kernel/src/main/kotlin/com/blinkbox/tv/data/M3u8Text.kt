package com.blinkbox.tv.data

import java.net.URI
import java.util.regex.Pattern

internal const val TAG_DISCONTINUITY = "#EXT-X-DISCONTINUITY"
internal const val TAG_MEDIA_DURATION = "#EXTINF"
internal const val TAG_ENDLIST = "#EXT-X-ENDLIST"
internal const val TAG_KEY = "#EXT-X-KEY"
internal const val TAG_MAP = "#EXT-X-MAP"
internal const val TAG_CUE_OUT = "#EXT-X-CUE-OUT"
internal const val TAG_CUE_IN = "#EXT-X-CUE-IN"
internal const val TAG_DATERANGE = "#EXT-X-DATERANGE"

private val REGEX_URI = Pattern.compile("URI=\"(.+?)\"")

private val REGEX_AD_SEGMENT_URI = Pattern.compile(
    "(?i)(^|[/?&=_.-])(ads?|adv|advert(ise(ment)?)?|commercial|preroll|pre-roll|midroll|mid-roll|postroll|post-roll|sponsor|scte|vast|vmap|interstitial|bumper)([/?&=_.-]|\$)"
)

private val AD_DOMAIN_KEYWORDS = arrayOf(
    "adservice", "adserver", "adsystem", "doubleclick", "googlesyndication",
    "advertising", "2mdn.net", "moatads", "scorecardresearch", "quantserve"
)

private val ABSOLUTE_URI = Regex("^[A-Za-z][A-Za-z0-9+.\\-]*:")

internal fun hasAdSignal(pending: List<String>): Boolean {
    for (line in pending) {
        val item = line.trim { it <= ' ' }
        if (isAdBreakStart(item) || isAdSignalTag(item)) return true
    }
    return false
}

internal fun isAdBreakStart(line: String): Boolean = line.startsWith(TAG_CUE_OUT)

internal fun isAdSignalTag(line: String): Boolean {
    if (line.startsWith("#EXT-OATCLS-SCTE35")) return true
    if (line.startsWith("#EXT-X-SCTE35")) return true
    if (line.startsWith("#EXT-X-SPLICEPOINT-SCTE35")) return true
    if (line.startsWith("#EXT-X-CUE")) return true
    if (line.startsWith("#EXT-X-ASSET")) return true
    if (line.startsWith("#EXT-X-VMAP-AD-BREAK")) return true
    if (line.startsWith("#EXT-X-AD")) return true
    if (line.startsWith("#EXT-X-DISCONTINUITY-SEQUENCE")) return false
    return false
}

internal fun isSegmentTag(line: String): Boolean {
    if (line.startsWith("#EXT-X-DISCONTINUITY-SEQUENCE")) return false
    return line.startsWith(TAG_MEDIA_DURATION) || line.startsWith("#EXT-X-BYTERANGE") ||
        line.startsWith("#EXT-X-PROGRAM-DATE-TIME") || line.startsWith("#EXT-X-DISCONTINUITY") ||
        line.startsWith("#EXT-X-PART") || line.startsWith("#EXT-X-PRELOAD-HINT")
}

internal fun isStandaloneAdTag(line: String): Boolean {
    if (!line.startsWith(TAG_DATERANGE)) return false
    return isAdLikeText(line) || line.contains("X-ASSET-URI") || line.contains("X-ASSET-LIST")
}

internal fun isAdLikeText(line: String): Boolean {
    val lower = line.lowercase()
    return lower.contains("scte") || lower.contains("cue") || lower.contains("interstitial") ||
        lower.contains("vmap") || lower.contains("vast") || lower.contains("advert") ||
        lower.contains("commercial") || lower.contains("ad-") || lower.contains("ad_") ||
        lower.contains("ad.") || lower.contains("preroll") || lower.contains("midroll") ||
        lower.contains("postroll") || lower.contains("bumper")
}

internal fun isAdSegmentUri(line: String): Boolean {
    return REGEX_AD_SEGMENT_URI.matcher(line).find()
}

internal fun hasAdDomain(url: String): Boolean {
    val lower = url.lowercase()
    for (keyword in AD_DOMAIN_KEYWORDS) {
        if (lower.contains(keyword)) return true
    }
    return false
}

internal fun hostOf(url: String): String {
    if (!url.startsWith("http://") && !url.startsWith("https://")) return ""
    val start = url.indexOf("://") + 3
    val end = url.indexOf('/', start)
    return if (end > start) url.substring(start, end) else url.substring(start)
}

internal fun pathPrefixOf(url: String): String {
    var clean = url
    val query = clean.indexOf('?')
    if (query >= 0) clean = clean.substring(0, query)
    val slash = clean.lastIndexOf('/')
    return if (slash > 0) clean.substring(0, slash + 1) else ""
}

internal fun toAbsoluteUrl(baseUrl: String, url: String?): String {
    if (url == null) return ""
    val line = url.trim { it <= ' ' }.replace("\\/", "/")
    if (line.isEmpty() || line.startsWith("http://") || line.startsWith("https://")) return line
    return resolveUrl(baseUrl, line)
}

internal fun hasUriAttribute(line: String): Boolean =
    line.startsWith(TAG_KEY) || line.startsWith(TAG_MAP)

internal fun resolveUriLine(baseUrl: String, line: String): String {
    val matcher = REGEX_URI.matcher(line)
    val value = if (matcher.find()) matcher.group(1) else null
    return if (value == null) line else line.replace(value, resolveUrl(baseUrl, value))
}

internal fun normalizeMediaPlaylist(content: String): String {
    val sb = StringBuilder()
    var seenMedia = false
    var hasPendingDiscontinuity = false
    var pendingDiscontinuity = ""
    for (raw in content.replace(Regex("\r\n"), "\n").split("\n")) {
        val item = raw.trim { it <= ' ' }
        if (isDiscontinuityTag(item)) {
            if (seenMedia && !hasPendingDiscontinuity) {
                pendingDiscontinuity = raw
                hasPendingDiscontinuity = true
            }
            continue
        }
        if (hasPendingDiscontinuity) {
            if (item.isEmpty()) continue
            if (!item.startsWith(TAG_ENDLIST)) sb.append(pendingDiscontinuity).append("\n")
            hasPendingDiscontinuity = false
        }
        if (item.isEmpty() && sb.length == 0) continue
        sb.append(raw).append("\n")
        if (isMediaUriLine(item)) seenMedia = true
    }
    return sb.toString()
}

internal fun isPlayableMediaPlaylist(content: String?): Boolean {
    if (content == null || !content.startsWith("#EXTM3U")) return false
    var mediaCount = 0
    var pendingExtInf = false
    for (raw in M3u8.split(content.replace(Regex("\r\n"), "\n"), "\n")) {
        val line = raw.trim { it <= ' ' }
        if (line.isEmpty()) continue
        if (line.startsWith(TAG_MEDIA_DURATION)) {
            if (pendingExtInf) return false
            pendingExtInf = true
        } else if (isMediaUriLine(line)) {
            mediaCount += 1
            pendingExtInf = false
        } else if (line.startsWith(TAG_ENDLIST) && pendingExtInf) {
            return false
        }
    }
    return mediaCount > 0 && !pendingExtInf
}

internal fun keepVodEndList(original: String, result: String?): String? {
    if (result == null) return null
    if (!hasEndList(original) || hasEndList(result)) return result
    return result + (if (result.endsWith("\n")) "" else "\n") + TAG_ENDLIST + "\n"
}

internal fun hasEndList(content: String?): Boolean {
    if (content == null) return false
    for (raw in M3u8.split(content.replace(Regex("\r\n"), "\n"), "\n")) {
        if (raw.trim { it <= ' ' }.startsWith(TAG_ENDLIST)) return true
    }
    return false
}

internal fun isMediaUriLine(line: String): Boolean = line.isNotEmpty() && !line.startsWith("#")

internal fun isDiscontinuityTag(line: String): Boolean =
    line.startsWith(TAG_DISCONTINUITY) && !line.startsWith("#EXT-X-DISCONTINUITY-SEQUENCE")

internal fun cleanCommonAdMarkers(line: String, baseUrl: String): String {
    val sb = StringBuilder()
    val pending = ArrayList<String>()
    var inAdBreak = false
    var changed = false

    for (raw in line.split("\n")) {
        val item = raw.trim { it <= ' ' }
        if (item.isEmpty()) {
            if (pending.isEmpty()) sb.append(raw).append("\n")
            else pending.add(raw)
            continue
        }
        if (item.startsWith("#")) {
            if (item.startsWith(TAG_CUE_IN)) {
                if (inAdBreak || hasAdSignal(pending)) {
                    inAdBreak = false
                    pending.clear()
                    changed = true
                    continue
                }
            }
            if (isAdBreakStart(item)) {
                flush(sb, pending)
                inAdBreak = true
                pending.add(raw)
                changed = true
                continue
            }
            if (inAdBreak) {
                pending.add(raw)
                changed = true
                continue
            }
            if (isStandaloneAdTag(item)) {
                flush(sb, pending)
                M3u8.currentAdCount += 1
                changed = true
                continue
            }
            if (isSegmentTag(item) || isAdSignalTag(item)) {
                pending.add(raw)
            } else {
                flush(sb, pending)
                sb.append(raw).append("\n")
            }
            continue
        }

        val absolute = resolveUrl(baseUrl, item)
        if (inAdBreak || hasAdSignal(pending) || isAdSegmentUri(absolute) ||
            hasAdDomain(absolute) || M3u8.matchesUrlRule(absolute)
        ) {
            pending.clear()
            M3u8.currentAdCount += 1
            changed = true
            continue
        }
        flush(sb, pending)
        sb.append(raw).append("\n")
    }

    if (!inAdBreak) flush(sb, pending)
    return if (changed) sb.toString() else line
}

internal fun flush(sb: StringBuilder, pending: MutableList<String>) {
    for (line in pending) sb.append(line).append("\n")
    pending.clear()
}

internal fun flush(sb: StringBuilder, pending: MutableList<String>, linesplit: String) {
    for (line in pending) appendLine(sb, line, linesplit)
    pending.clear()
}

internal fun appendLine(sb: StringBuilder, line: String, linesplit: String) {
    sb.append(line).append(linesplit)
}

internal fun shouldResolve(line: String): Boolean {
    val item = line.trim { it <= ' ' }
    if (item.isEmpty()) return false
    return (!item.startsWith("#") && !item.startsWith("http")) || hasUriAttribute(item)
}

internal fun resolve(baseUrl: String, line: String): String {
    return if (hasUriAttribute(line)) resolveUriLine(baseUrl, line) else resolveUrl(baseUrl, line)
}

/**
 * 把相对地址解析为基于 [baseUrl] 的绝对地址；已是绝对地址时原样返回。
 */
internal fun resolveUrl(baseUrl: String, url: String?): String {
    if (url == null) return ""
    // 部分爬虫 / JSON 序列化器会把 URI 里的 / 写成 \/（JSON 字符串转义），
    // 这里统一还原，否则 java.net.URI 会把反斜杠当作路径字符，最终拼出
    // https:\/\/host\/path 这种播放器无法识别的地址。
    val ref = url.trim { it <= ' ' }.replace("\\/", "/")
    if (ref.isEmpty()) return ref
    if (ABSOLUTE_URI.containsMatchIn(ref)) return ref
    val base = baseUrl.trim { it <= ' ' }
    if (base.isEmpty()) return ref
    if (ref.startsWith("//")) {
        val scheme = if (base.startsWith("http://")) "http" else "https"
        return "$scheme:$ref"
    }
    return try {
        URI(base).resolve(ref).toString()
    } catch (ignored: Exception) {
        fallbackResolve(base, ref)
    }
}

private fun fallbackResolve(base: String, ref: String): String {
    if (ref.startsWith("/")) {
        val schemeEnd = base.indexOf("://")
        if (schemeEnd > 0) {
            val hostEnd = base.indexOf('/', schemeEnd + 3)
            val origin = if (hostEnd > 0) base.substring(0, hostEnd) else base
            return origin + ref
        }
        return ref
    }
    var cut = base.length
    val query = base.indexOf('?')
    if (query >= 0) cut = minOf(cut, query)
    val hash = base.indexOf('#')
    if (hash >= 0) cut = minOf(cut, hash)
    val clean = base.substring(0, cut)
    val schemeEnd = clean.indexOf("://")
    val hostEnd = if (schemeEnd >= 0) clean.indexOf('/', schemeEnd + 3) else -1
    val slash = clean.lastIndexOf('/')
    val prefix = when {
        hostEnd < 0 -> if (clean.endsWith("/")) clean else "$clean/"
        slash > hostEnd -> clean.substring(0, slash + 1)
        else -> clean.substring(0, hostEnd + 1)
    }
    return prefix + ref
}
