package com.blinkbox.tv.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal fun formatSubtitleOffset(ms: Int): String = when {
    ms == 0 -> "同步"
    ms > 0 -> "+${ms / 1000f}s".trimEnd('0').trimEnd('.') + "s"
    else -> "-${-ms / 1000f}s".trimEnd('0').trimEnd('.') + "s"
}

@Composable
internal fun GroupHeader(text: String) {
    val skin = LocalPlayerSkin.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = skin.muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .weight(1f)
                .height(0.5.dp)
                .background(skin.line),
        )
    }
}

@Composable
internal fun FieldLabel(text: String) {
    Text(text = text, color = LocalPlayerSkin.current.muted, fontSize = 11.sp)
}

/** AVBox 风格互斥选项行：每个是圆角胶囊，选中态 = 主题色底 + 主题色描边。 */
@Composable
internal fun SheetChipRow(
    labels: List<String>,
    selected: Int,
    accent: Color,
    onSelect: (Int) -> Unit,
) {
    val skin = LocalPlayerSkin.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        labels.forEachIndexed { idx, label ->
            val isSelected = idx == selected
            val shape = RoundedCornerShape(10.dp)
            var focused by remember { mutableStateOf(false) }
            val chipScale by animateFloatAsState(
                targetValue = if (isSelected) 1.06f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "chipScale",
            )
            Box(
                Modifier
                    .scale(chipScale)
                    .clip(shape)
                    .background(
                        when {
                            isSelected -> accent.copy(alpha = 0.18f)
                            focused -> skin.surfaceAlt
                            else -> skin.surface
                        },
                    )
                    .then(
                        if (isSelected) Modifier.border(1.2.dp, accent.copy(alpha = 0.8f), shape)
                        else if (focused) Modifier.border(1.dp, skin.line, shape)
                        else Modifier,
                    )
                    .onFocusChanged { focused = it.isFocused }
                    .clickable { onSelect(idx) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = label,
                    color = if (isSelected) accent else skin.text,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }
}

@Composable
internal fun SettingRow(
    label: String,
    value: String,
    accent: Color,
    onClick: () -> Unit,
) {
    val skin = LocalPlayerSkin.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (focused) skin.surfaceAlt else Color.Transparent)
            .then(if (focused) Modifier.border(1.dp, accent.copy(alpha = 0.6f), shape) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, color = skin.text, fontSize = 14.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = value, color = accent, fontSize = 12.sp)
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = accent.copy(alpha = 0.6f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
