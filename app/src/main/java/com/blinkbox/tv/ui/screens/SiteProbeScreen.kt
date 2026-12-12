package com.blinkbox.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blinkbox.tv.model.ConfigSource
import com.blinkbox.tv.model.SiteConfig
import com.blinkbox.tv.model.SiteHealth
import com.blinkbox.tv.ui.ProbeState
import com.blinkbox.tv.ui.theme.BlinkTheme
import java.util.Locale

/**
 * 设置 → 站点检测。
 *
 * 对配置源与站点发起真实请求，展示：请求参数（地址/header/超时）、
 * 请求去向（计划地址 + 重定向后实际地址）、失败阶段与处置建议。
 */
@Composable
fun SiteProbeScreen(
    sources: List<ConfigSource>,
    sites: List<SiteConfig>,
    probe: ProbeState,
    onBack: () -> Unit,
    onProbeSite: (String) -> Unit,
    onProbeAll: () -> Unit,
    onProbeSource: (String) -> Unit,
    onProbeSources: () -> Unit,
    onClearReports: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = BlinkTheme.colors
    Column(
        modifier
            .fillMaxSize()
            .background(colors.ink),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 8.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    tint = colors.text,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = "站点检测",
                    color = colors.text,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "请求参数 · 请求去向 · 失败原因",
                    color = colors.muted,
                    fontSize = 10.sp,
                )
            }
            if (probe.running) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = colors.switchOn,
                )
                Spacer(Modifier.width(10.dp))
            }
        }

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { IntroCard() }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton(text = "检测全部站点") { onProbeAll() }
                    GhostButton(text = "检测配置源") { onProbeSources() }
                }
            }

            if (probe.progress.isNotBlank()) {
                item {
                    Text(
                        text = probe.progress,
                        color = colors.switchOn,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }
            }

            if (sources.isNotEmpty()) {
                item { SectionLabel("配置源 · ${sources.size}") }
                items(sources, key = { "source-${it.id}" }) { source ->
                    ProbeTargetRow(
                        icon = Icons.Rounded.Cloud,
                        tint = Color(0xFF60A5FA),
                        title = source.name.ifBlank { source.url.substringAfterLast('/').ifBlank { "未命名源" } },
                        subtitle = buildString {
                            append(if (source.type == "live") "直播源" else "点播源")
                            if (!source.enabled) append(" · 已停用")
                            append(" · ").append(source.url)
                        },
                        status = "",
                        onClick = { onProbeSource(source.id) },
                    )
                }
            }

            item { SectionLabel("站点 · ${sites.size}") }
            if (sites.isEmpty()) {
                item {
                    Text(
                        text = "还没有可用站点，先在配置管理里添加点播源。",
                        color = colors.muted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 6.dp),
                    )
                }
            } else {
                items(sites, key = { "site-${it.key}" }) { site ->
                    val health = probe.health[site.key]
                    ProbeTargetRow(
                        icon = Icons.Rounded.Language,
                        tint = Color(0xFF4ADE80),
                        title = site.name.ifBlank { site.key },
                        subtitle = buildString {
                            append("type ").append(site.type)
                            if (site.isSpider) append(" · Spider")
                            append(" · ").append(site.api)
                        },
                        status = healthText(health),
                        onClick = { onProbeSite(site.key) },
                    )
                }
            }

            if (probe.reports.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionLabel("检测结果 · ${probe.reports.size}")
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "清空",
                            color = colors.muted,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { onClearReports() }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                items(probe.reports) { report -> ProbeReportCard(report) }
            }
        }
    }
}

@Composable
private fun IntroCard() {
    val colors = BlinkTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.card)
            .border(1.dp, colors.line.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.BugReport,
            contentDescription = null,
            tint = Color(0xFFF87171),
            modifier = Modifier.size(20.dp),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "检测会真实请求接口，按首页 → 分类 → 搜索 → 详情逐级定位",
                color = colors.text,
                fontSize = 11.sp,
            )
            Text(
                text = "每步都会记录完整地址、header、HTTP 码、耗时和响应预览；失败时给出是配置源、DNS、连接、TLS、HTTP 状态、返回内容还是接口字段的问题。报告只保存在内存。",
                color = colors.muted,
                fontSize = 10.sp,
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = BlinkTheme.colors.muted,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 2.dp, top = 4.dp),
    )
}

@Composable
private fun ProbeTargetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    status: String,
    onClick: () -> Unit,
) {
    val colors = BlinkTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.card)
            .border(1.dp, colors.line.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.text,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = colors.muted,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            if (status.isNotBlank()) {
                Text(text = status, color = colors.muted, fontSize = 9.sp)
            }
            Text(
                text = "检测",
                color = colors.switchOn,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.switchOn.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

private fun healthText(health: SiteHealth?): String {
    if (health == null || health.updatedAt <= 0L) return "未记录"
    return "健康 " + "%.1f".format(Locale.US, health.score)
}
