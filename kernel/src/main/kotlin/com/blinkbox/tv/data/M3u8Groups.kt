package com.blinkbox.tv.data

import java.math.BigDecimal
import java.math.RoundingMode

private const val TAG = "M3u8"
private const val MAX_FRAME_RATE_AD_BLOCK_SIZE = 12

private val FRAME_RATE_FEATURES: Map<Int, Set<BigDecimal>> = prepareFrameRateFeatures()

internal fun cleanDecimalPrecisionGroups(content: String): String {
    val groups = buildDiscontinuityGroups(M3u8.split(content, "\\n"))
    if (groups.size < 2) return content

    val precisionCounts = HashMap<Int, Int>()
    var totalSegments = 0
    for (group in groups) {
        for (raw in group.lines) {
            val precision = decimalPrecision(raw)
            if (precision < 0) continue
            totalSegments += 1
            val count = precisionCounts[precision]
            precisionCounts[precision] = if (count == null) 1 else count + 1
        }
    }
    if (totalSegments < 8 || precisionCounts.size < 2) return content

    var majorPrecision = -1
    var majorCount = 0
    for (entry in precisionCounts.entries) {
        if (entry.value > majorCount) {
            majorPrecision = entry.key
            majorCount = entry.value
        }
    }
    if (majorPrecision < 0 || majorCount * 1.0 / totalSegments < 0.7) return content

    val removeGroups = BooleanArray(groups.size)
    var removableSegments = 0
    for (i in groups.indices) {
        val group = groups[i]
        if (i == groups.size - 1 || group.segmentCount == 0 || group.segmentCount > MAX_FRAME_RATE_AD_BLOCK_SIZE) continue

        val stats = decimalPrecisionStats(group, majorPrecision)
        if (stats.total > 0 && stats.mismatched == stats.total) {
            removeGroups[i] = true
            removableSegments += group.segmentCount
        }
    }

    if (removableSegments == 0 || removableSegments > adSegmentLimit(content) ||
        removableSegments > totalSegments * 0.3
    ) {
        return content
    }

    val sb = StringBuilder()
    var removedBlocks = 0
    for (i in groups.indices) {
        if (removeGroups[i]) {
            M3u8.currentAdCount += groups[i].segmentCount
            removedBlocks += 1
        } else {
            groups[i].appendTo(sb)
        }
    }
    M3u8Log.i(TAG, "decimal precision detected: major=$majorPrecision, blocks=$removedBlocks, removed=$removableSegments")
    return normalizeMediaPlaylist(sb.toString())
}

private fun decimalPrecisionStats(group: Group, majorPrecision: Int): DecimalPrecisionStats {
    val stats = DecimalPrecisionStats()
    for (raw in group.lines) {
        val precision = decimalPrecision(raw)
        if (precision < 0) continue
        stats.total += 1
        if (precision != majorPrecision) stats.mismatched += 1
    }
    return stats
}

private fun decimalPrecision(line: String): Int {
    val start = extInfValueStart(line)
    if (start < 0) return -1
    val end = extInfValueEnd(line, start)
    val dot = line.indexOf('.', start)
    return if (dot < 0 || dot >= end) 0 else end - dot - 1
}

internal fun cleanFrameRateGroups(content: String): String {
    val groups = buildDiscontinuityGroups(M3u8.split(content, "\\n"))
    if (groups.size < 2) return content

    val masterFrameRate = findDominantFrameRate(groups)
    if (masterFrameRate == 0) return content

    var removableSegments = 0
    val removeGroups = BooleanArray(groups.size)
    for (i in groups.indices) {
        val group = groups[i]
        if (i == groups.size - 1 || group.segmentCount == 0 || group.segmentCount > MAX_FRAME_RATE_AD_BLOCK_SIZE) continue

        val stats = frameRateStats(group, masterFrameRate)
        if (stats.mismatched > 0 && stats.mismatched >= stats.matched) {
            removeGroups[i] = true
            removableSegments += group.segmentCount
        }
    }

    val segmentLimit = adSegmentLimit(content)
    if (removableSegments == 0 || removableSegments > segmentLimit) return content

    val sb = StringBuilder()
    var removedBlocks = 0
    for (i in groups.indices) {
        if (removeGroups[i]) {
            M3u8.currentAdCount += groups[i].segmentCount
            removedBlocks += 1
        } else {
            groups[i].appendTo(sb)
        }
    }
    M3u8Log.i(TAG, "frame rate detected: master=$masterFrameRate, blocks=$removedBlocks, removed=$removableSegments")
    return normalizeMediaPlaylist(sb.toString())
}

private fun findDominantFrameRate(groups: List<Group>): Int {
    var count30 = 0
    var count25 = 0
    var count24 = 0
    for (group in groups) {
        for (raw in group.lines) {
            if (extInfValueStart(raw) < 0) continue
            val frameRate = exclusiveFrameRate(parseExtInfDuration(raw))
            if (frameRate == 30) count30 += 1
            else if (frameRate == 25) count25 += 1
            else if (frameRate == 24) count24 += 1
        }
    }

    val max = Math.max(count30, Math.max(count25, count24))
    if (max < 2) return 0
    if ((if (count30 == max) 1 else 0) + (if (count25 == max) 1 else 0) + (if (count24 == max) 1 else 0) != 1) return 0
    return if (count30 == max) 30 else (if (count25 == max) 25 else 24)
}

private fun frameRateStats(group: Group, masterFrameRate: Int): FrameRateStats {
    val stats = FrameRateStats()
    for (raw in group.lines) {
        if (extInfValueStart(raw) < 0) continue
        val frameRate = exclusiveFrameRate(parseExtInfDuration(raw))
        if (frameRate == masterFrameRate) stats.matched += 1
        else if (frameRate != 0) stats.mismatched += 1
    }
    return stats
}

private fun exclusiveFrameRate(duration: BigDecimal): Int {
    val is30 = isFrameAligned(duration, 30)
    val is25 = isFrameAligned(duration, 25)
    val is24 = isFrameAligned(duration, 24)
    if (is30 && !is25 && !is24) return 30
    if (is25 && !is30 && !is24) return 25
    if (is24 && !is30 && !is25) return 24
    return 0
}

private fun isFrameAligned(duration: BigDecimal?, frameRate: Int): Boolean {
    if (duration == null) return false
    val features = FRAME_RATE_FEATURES[frameRate] ?: return false
    val fraction = duration.remainder(BigDecimal.ONE).abs().stripTrailingZeros()
    return features.contains(fraction)
}

private fun prepareFrameRateFeatures(): Map<Int, Set<BigDecimal>> {
    val features = HashMap<Int, Set<BigDecimal>>()
    features[30] = createFrameRateFeatures(30, true)
    features[25] = createFrameRateFeatures(25, false)
    features[24] = createFrameRateFeatures(24, true)
    return features
}

private fun createFrameRateFeatures(frameRate: Int, includeNtsc: Boolean): Set<BigDecimal> {
    val features = HashSet<BigDecimal>()
    addFrameRateFeatures(features, frameRate.toDouble(), frameRate)
    if (includeNtsc) addFrameRateFeatures(features, frameRate / 1.001, frameRate * 10)
    return features
}

private fun addFrameRateFeatures(features: MutableSet<BigDecimal>, frameRate: Double, maxFrames: Int) {
    val rate = BigDecimal.valueOf(frameRate)
    for (frame in 1..maxFrames) {
        val fraction = BigDecimal.valueOf(frame.toLong())
            .divide(rate, 10, RoundingMode.HALF_UP)
            .remainder(BigDecimal.ONE)
        for (scale in 3..6) {
            val value = fraction.setScale(scale, RoundingMode.HALF_UP).stripTrailingZeros()
            if (value.compareTo(BigDecimal.ZERO) != 0) features.add(value)
        }
    }
}

private fun parseExtInfDuration(line: String): BigDecimal {
    val start = extInfValueStart(line)
    if (start < 0) return BigDecimal.ZERO
    val end = extInfValueEnd(line, start)
    return try {
        BigDecimal(line.substring(start, end)).stripTrailingZeros()
    } catch (ignored: Exception) {
        BigDecimal.ZERO
    }
}

private fun extInfValueStart(line: String?): Int {
    if (line == null) return -1
    val length = line.length
    var start = 0
    while (start < length && line[start] <= ' ') start += 1
    if (!line.startsWith(TAG_MEDIA_DURATION, start)) return -1
    start += TAG_MEDIA_DURATION.length
    if (start >= length || line[start] != ':') return -1
    start += 1
    while (start < length && line[start] <= ' ') start += 1
    return if (start < length) start else -1
}

private fun extInfValueEnd(line: String, start: Int): Int {
    var end = line.indexOf(',', start)
    if (end < 0) end = line.length
    while (end > start && line[end - 1] <= ' ') end -= 1
    return end
}

private fun adSegmentLimit(content: String): Int {
    var totalDuration = BigDecimal.ZERO
    for (raw in M3u8.split(content, "\\n")) totalDuration = totalDuration.add(parseExtInfDuration(raw))
    val totalMinutes = totalDuration.toDouble() / 60
    if (totalMinutes <= 30) return 18
    if (totalMinutes <= 60) return 24
    if (totalMinutes <= 90) return 30
    return 36
}

private class FrameRateStats {
    var matched = 0
    var mismatched = 0
}

private class DecimalPrecisionStats {
    var total = 0
    var mismatched = 0
}

internal fun cleanDiscontinuityGroups(content: String): String {
    val lines = M3u8.split(content, "\n")
    val groups = buildDiscontinuityGroups(lines)
    if (groups.size < 3) return content
    val main = findMainGroup(groups)
    if (main == null || main.segmentCount < 3) return content

    val sb = StringBuilder()
    var changed = false
    for (group in groups) {
        if (shouldDropGroup(group, main)) {
            M3u8.currentAdCount += group.segmentCount
            changed = true
            continue
        }
        group.appendTo(sb)
    }
    return if (changed) sb.toString() else content
}

private fun buildDiscontinuityGroups(lines: List<String>): List<Group> {
    val groups = ArrayList<Group>()
    var group = Group()
    for (raw in lines) {
        val line = raw.trim { it <= ' ' }
        if (line.startsWith(TAG_DISCONTINUITY) && group.hasMedia()) {
            groups.add(group)
            group = Group()
        }
        group.add(raw)
    }
    if (group.hasMedia() || group.lines.isNotEmpty()) groups.add(group)
    return groups
}

private fun findMainGroup(groups: List<Group>): Group? {
    var main: Group? = null
    for (group in groups) {
        if (group.segmentCount == 0) continue
        if (main == null || group.score() > main.score()) main = group
    }
    return main
}

private fun shouldDropGroup(group: Group, main: Group): Boolean {
    if (group === main || group.segmentCount == 0) return false

    val shortGroup = group.segmentCount <= 2 ||
        (main.totalDuration > 0 && group.totalDuration > 0 &&
            group.totalDuration < main.totalDuration * 0.18)

    val differentHost = main.host.isNotEmpty() && group.host.isNotEmpty() &&
        main.host != group.host

    val differentPath = main.pathPrefix.isNotEmpty() && group.pathPrefix.isNotEmpty() &&
        main.pathPrefix != group.pathPrefix

    val hasAdFeature = group.adLikeCount > 0 || hasAdDomain(group.host) ||
        isAdSegmentUri(group.pathPrefix)

    val adLike = hasAdFeature || differentHost || (group.segmentCount <= 2 && differentPath)

    return shortGroup && adLike
}

private class Group {
    val lines = ArrayList<String>()
    var segmentCount = 0
    var adLikeCount = 0
    var totalDuration = 0.0
    var host = ""
    var pathPrefix = ""

    fun add(raw: String) {
        lines.add(raw)
        val line = raw.trim { it <= ' ' }
        val durationStart = extInfValueStart(line)
        if (durationStart >= 0) {
            val durationEnd = extInfValueEnd(line, durationStart)
            try {
                totalDuration += line.substring(durationStart, durationEnd).toDouble()
            } catch (ignored: Exception) {
                // 忽略无法解析的时长
            }
        }
        if (line.isEmpty() || line.startsWith("#")) {
            if (isAdSignalTag(line) || isStandaloneAdTag(line)) adLikeCount += 1
            return
        }
        segmentCount += 1
        if (isAdSegmentUri(line) || hasAdDomain(line) || M3u8.matchesUrlRule(line)) adLikeCount += 1
        if (host.isEmpty()) host = hostOf(line)
        if (pathPrefix.isEmpty()) pathPrefix = pathPrefixOf(line)
    }

    fun hasMedia(): Boolean = segmentCount > 0

    fun appendTo(sb: StringBuilder) {
        for (line in lines) sb.append(line).append("\n")
    }

    fun score(): Double = if (totalDuration > 0) totalDuration else segmentCount.toDouble()
}
