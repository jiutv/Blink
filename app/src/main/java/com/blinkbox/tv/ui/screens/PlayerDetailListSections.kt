package com.blinkbox.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun PlayerDetailScope.SourceCandidateSection() {
    // 换源候选
    if (sourceSearching || sourceCandidates.isNotEmpty()) {
        Spacer(Modifier.height(18.dp))
        Text(
            text = if (sourceSearching) "搜索源中…" else "可换源",
            color = playerSkin.text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(sourceCandidates, key = { _, c -> "${c.siteKey}-${c.id}" }) { _, cand ->
                var focused by remember { mutableStateOf(false) }
                val shape = RoundedCornerShape(14.dp)
                Box(
                    Modifier
                        .scale(if (focused) 1.05f else 1f)
                        .clip(shape)
                        .background(
                            if (focused) playerSkin.surfaceAlt else playerSkin.surface,
                        )
                        .then(
                            if (focused) {
                                Modifier.border(1.4.dp, accent.primary.copy(alpha = 0.9f), shape)
                            } else {
                                Modifier
                            },
                        )
                        .onFocusChanged { focused = it.isFocused }
                        .clickable {
                            onSwitchSource(
                                cand,
                                currentEpisode?.name,
                                index,
                                player.currentPosition.coerceAtLeast(0L),
                            )
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(accent.primary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = cand.siteName.take(1).ifBlank { "源" },
                                color = accent.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(text = cand.name, color = playerSkin.text, fontSize = 12.sp, maxLines = 1)
                            Text(text = cand.siteName, color = playerSkin.muted, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PlayerDetailScope.LineGroupSection() {
    // 线路切换（放在播放列表上方，即使只有一条线路也显示）
    if (groups.isNotEmpty()) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "线路",
                color = playerSkin.text,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            QuickSwitchLabel()
        }
        Spacer(Modifier.height(8.dp))
        LineGroupChips()
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun PlayerDetailScope.QuickSwitchLabel() {
    if (groups.size > 1) {
        Row(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { jumpToGroup((groupIndex + 1) % groups.size) }
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "快捷换线",
                color = accent.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.SwapHoriz,
                contentDescription = null,
                tint = accent.primary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun PlayerDetailScope.LineGroupChips() {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(groups) { gIdx, name ->
            val selected = gIdx == groupIndex
            var focused by remember { mutableStateOf(false) }
            val shape = RoundedCornerShape(14.dp)
            Box(
                Modifier
                    .scale(if (focused) 1.05f else 1f)
                    .clip(shape)
                    .background(
                        when {
                            selected -> accent.primary.copy(alpha = 0.18f)
                            focused -> playerSkin.surfaceAlt
                            else -> playerSkin.surface
                        },
                    )
                    .then(
                        if (focused || selected) {
                            Modifier.border(1.2.dp, accent.primary.copy(alpha = 0.9f), shape)
                        } else {
                            Modifier.border(1.dp, playerSkin.line, shape)
                        },
                    )
                    .onFocusChanged { focused = it.isFocused }
                    .clickable { jumpToGroup(gIdx) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = name.ifBlank { "线路${gIdx + 1}" },
                    color = if (selected) accent.primary else playerSkin.muted,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
internal fun PlayerDetailScope.PlaylistHeaderSection() {
    // ── 播放列表 ──────────────────────────────────
    Spacer(Modifier.height(22.dp))
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = buildString {
                append("播放列表  ·  共 ${episodes.size} 集")
                if (groups.size > 1) append("  ·  ${groups.size} 线路")
                if (episodes.isNotEmpty()) append("  ·  第 ${index + 1} 集")
            },
            color = playerSkin.text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(playerSkin.surfaceAlt)
                .clickable { onToggleOrder() }
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Text(
                text = if (episodesDescending) "倒序" else "正序",
                color = accent.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
internal fun PlayerDetailScope.EpisodeGridSection() {
    // 剧集（4 列网格，支持正序/倒序）
    val displayOrder = if (episodesDescending) {
        episodes.indices.reversed().toList()
    } else {
        episodes.indices.toList()
    }
    val rows = (displayOrder.size + 3) / 4
    repeat(rows) { rowIdx ->
        EpisodeGridRow(displayOrder, rowIdx)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun PlayerDetailScope.EpisodeGridRow(displayOrder: List<Int>, rowIdx: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(4) { colIdx ->
            val pos = rowIdx * 4 + colIdx
            if (pos < displayOrder.size) {
                EpisodeCell(Modifier.weight(1f), displayOrder[pos])
            } else {
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PlayerDetailScope.EpisodeCell(modifier: Modifier, idx: Int) {
    val ep = episodes[idx]
    val selected = idx == index
    val shape = RoundedCornerShape(12.dp)
    val sessionProgress = sessionPositions[ep.name]
    val resumeFraction = when {
        // 当前集跟着播放进度实时走
        idx == index && playDuration > 0 ->
            (playPosition.toFloat() / playDuration).coerceIn(0f, 1f)
        sessionProgress != null && sessionProgress.second > 0L ->
            (sessionProgress.first.toFloat() / sessionProgress.second).coerceIn(0f, 1f)
        else -> resumeSnapshot?.episodePositions?.get(ep.name)?.progress
            ?: resumeSnapshot
                ?.takeIf { it.episodeName == ep.name && it.durationMs > 0L }
                ?.progress
            ?: 0f
    }
    var focused by remember { mutableStateOf(false) }
    val epBg = when {
        selected -> accent.primary.copy(alpha = 0.18f)
        focused -> playerSkin.surfaceAlt
        else -> playerSkin.surface
    }
    Box(
        modifier
            .scale(if (focused) 1.04f else 1f)
            .clip(shape)
            .background(epBg)
            .then(
                when {
                    selected -> Modifier.border(
                        1.2.dp,
                        accent.primary.copy(alpha = 0.7f),
                        shape,
                    )
                    focused -> Modifier.border(
                        1.4.dp,
                        accent.primary.copy(alpha = 0.9f),
                        shape,
                    )
                    else -> Modifier.border(1.dp, playerSkin.line, shape)
                },
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable { onSelectEpisode(idx) }
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = ep.name,
            color = if (selected) accent.primary else playerSkin.text,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
        )
        if (resumeFraction > 0.01f) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(resumeFraction)
                    .height(2.dp)
                    .background(accent.primary.copy(alpha = 0.85f)),
            )
        }
    }
}
