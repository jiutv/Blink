package com.blinkbox.tv.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.rounded.ArrowForwardIos
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blinkbox.tv.ui.theme.BlinkTheme
import com.blinkbox.tv.ui.theme.LocalAccent

/**
 * 统一按钮风格：
 * - Primary：强调色实心，带同色柔和投影；
 * - Tonal：强调色浅底 + 描边，用于次重要动作；
 * - Ghost：跟随主题的卡片底 + 细描边，用于「重试 / 取消 / 导入」这类低频动作。
 *
 * 所有背景 / 描边都走主题 token，浅色与深色下都不会出现「白底看不见」的问题。
 */
enum class BlinkButtonStyle { Primary, Tonal, Ghost }

@Composable
fun BlinkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: BlinkButtonStyle = BlinkButtonStyle.Primary,
    enabled: Boolean = true,
) {
    val colors = BlinkTheme.colors
    val accent = LocalAccent.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = tween(durationMillis = 140),
        label = "blinkButtonScale",
    )

    val shape = CircleShape
    val fade = if (enabled) 1f else 0.45f
    val background = when (style) {
        BlinkButtonStyle.Primary -> accent.primary.copy(alpha = if (pressed) 0.88f else 1f)
        BlinkButtonStyle.Tonal -> accent.primary.copy(alpha = if (pressed) 0.18f else 0.12f)
        BlinkButtonStyle.Ghost -> if (pressed) colors.deep else colors.card
    }.let { if (enabled) it else it.copy(alpha = it.alpha * fade) }
    val borderColor = when (style) {
        BlinkButtonStyle.Primary -> Color.Transparent
        BlinkButtonStyle.Tonal -> accent.primary.copy(alpha = 0.32f)
        BlinkButtonStyle.Ghost -> colors.line.copy(alpha = 0.14f)
    }.let { if (enabled) it else it.copy(alpha = it.alpha * fade) }
    val contentColor = when (style) {
        BlinkButtonStyle.Primary -> onAccentColor(accent.primary)
        BlinkButtonStyle.Tonal -> accent.primary
        BlinkButtonStyle.Ghost -> colors.text
    }.let { if (enabled) it else it.copy(alpha = fade) }

    val shadowModifier = if (style == BlinkButtonStyle.Primary && enabled) {
        Modifier.shadow(
            elevation = if (pressed) 3.dp else 6.dp,
            shape = shape,
            ambientColor = accent.primary,
            spotColor = accent.primary,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .scale(scale)
            .then(shadowModifier)
            .clip(shape)
            .background(background)
            .border(1.dp, borderColor, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 22.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/** 筛选 / 分类胶囊：未选中跟随主题卡片色，选中用强调色浅底 + 描边。 */
@Composable
fun BlinkChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingText: String? = null,
) {
    val colors = BlinkTheme.colors
    val accent = LocalAccent.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "blinkChipScale",
    )

    val shape = CircleShape
    val background = when {
        selected -> accent.primary.copy(alpha = 0.12f)
        pressed -> colors.deep
        else -> colors.card
    }
    val borderColor = if (selected) {
        accent.primary.copy(alpha = 0.45f)
    } else {
        colors.line.copy(alpha = 0.10f)
    }
    val contentColor = if (selected) accent.primary else colors.muted

    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(background)
            .border(1.dp, borderColor, shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .height(32.dp)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = text,
                color = contentColor,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!trailingText.isNullOrBlank()) {
                Spacer(Modifier.width(5.dp))
                Text(
                    text = trailingText,
                    color = contentColor.copy(alpha = 0.72f),
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════
//  全局统一开关 / 单选 / 复选 —— 棕底色白对勾开 / 浅灰底灰叉关
// ═══════════════════════════════════════════════════════════════════════

/**
 * 全局统一开关（Switch）：
 * - 开启：棕底色 + 白色对勾
 * - 关闭：浅灰底色 + 灰色叉号
 * - 单行布局：左侧主标题 + 可选小字说明，最右侧放开关本体
 */
@Composable
fun BlinkSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = BlinkTheme.colors
    val accent = LocalAccent.current
    // 轨道尺寸：宽 44dp × 高 26dp，圆角 13dp
    val trackWidth = 44.dp
    val trackHeight = 26.dp
    val thumbSize = 22.dp
    val density = LocalDensity.current

    Box(
        modifier = modifier
            .size(trackWidth, trackHeight)
            .clip(CircleShape)
            .background(
                color = if (checked) {
                    colors.switchOn
                } else {
                    colors.switchOff
                }.let { if (!enabled) it.copy(alpha = it.alpha * 0.55f) else it },
            )
            .border(
                width = 1.dp,
                color = if (checked) {
                    colors.switchOn
                } else {
                    colors.line.copy(alpha = 0.08f)
                }.let { if (!enabled) it.copy(alpha = it.alpha * 0.55f) else it },
                shape = CircleShape,
            )
            .clickable(
                enabled = enabled,
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = { onCheckedChange(!checked) },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(thumbSize)
                    .graphicsLayer {
                        translationX = if (checked) {
                            with(density) { (trackWidth - thumbSize - 4.dp).toPx() }
                        } else 0f
                    }
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(
                        width = 1.dp,
                        color = if (checked) colors.switchOn.copy(alpha = 0.3f) else Color.Transparent,
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (checked) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = colors.switchOn,
                        modifier = Modifier.size(14.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        tint = colors.muted.copy(alpha = 0.55f),
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
    }
}

/**
 * 开关 + 左侧文字说明 的标准单行布局。
 * 主标题 + 可选小字副说明 + 右侧 BlinkSwitch。
 */
@Composable
fun BlinkSwitchRow(
    checked: Boolean,
    title: String,
    subtitle: String? = null,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = BlinkTheme.colors.text.let { if (!enabled) it.copy(alpha = 0.5f) else it },
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = BlinkTheme.colors.muted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        BlinkSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

// ── 单选（Radio Button） ──────────────────────────────────────
@Composable
fun BlinkRadio(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: String? = null,
) {
    val colors = BlinkTheme.colors
    Row(
        modifier = modifier.clickable(
            enabled = enabled,
            onClick = onClick,
            indication = null,
            interactionSource = remember { MutableInteractionSource() },
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val strokeWidth = 1.5.dp.toPx()
            val radius = 8.dp.toPx()
            val center = Offset(size.width / 2, size.height / 2)
            val outerColor = if (selected) colors.switchOn else colors.muted.copy(alpha = 0.6f)
            drawCircle(
                color = outerColor.copy(alpha = if (enabled) 1f else 0.5f),
                radius = radius,
                center = center,
                style = Stroke(width = strokeWidth),
            )
            if (selected) {
                drawCircle(
                    color = colors.switchOn.let { if (enabled) it else it.copy(alpha = 0.5f) },
                    radius = 4.5.dp.toPx(),
                    center = center,
                )
            }
        }
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                color = colors.text.let { if (!enabled) it.copy(alpha = 0.5f) else it },
                fontSize = 13.sp,
            )
        }
    }
}

// ── 复选（Checkbox） ──────────────────────────────────────
@Composable
fun BlinkCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: String? = null,
) {
    val colors = BlinkTheme.colors
    Row(
        modifier = modifier.clickable(
            enabled = enabled,
            onClick = { onCheckedChange(!checked) },
            indication = null,
            interactionSource = remember { MutableInteractionSource() },
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(
                    if (checked) colors.switchOn else Color.Transparent,
                )
                .border(
                    width = 1.5.dp,
                    color = if (checked) colors.switchOn else colors.muted.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(4.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                color = colors.text.let { if (!enabled) it.copy(alpha = 0.5f) else it },
                fontSize = 13.sp,
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════
//  全局统一加载 / 空状态 / 错误状态 —— 暖棕环形 + 图标 + 文案
// ═══════════════════════════════════════════════════════════════════════

/** 暖棕环形加载动画，统一全局 loading。 */
@Composable
fun BlinkLoading(
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    val colors = BlinkTheme.colors
    val accent = LocalAccent.current
    val infiniteTransition = rememberInfiniteTransition(label = "blinkLoading")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Restart,
        ),
        label = "blinkLoadingRot",
    )
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(
            modifier = Modifier.size(36.dp),
        ) {
            val stroke = 3.dp.toPx()
            val radius = (size.minDimension - stroke) / 2
            val center = Offset(size.width / 2, size.height / 2)
            drawCircle(
                color = colors.line.copy(alpha = 0.1f),
                radius = radius,
                center = center,
                style = Stroke(width = stroke),
            )
            // 只画四分之一圆弧，制造旋转感
            val sweep = 270f
            drawArc(
                color = accent.primary,
                startAngle = rotation,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(
                    size.width - stroke,
                    size.height - stroke,
                ),
                style = Stroke(width = stroke),
            )
        }
        if (!label.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = label,
                color = colors.muted,
                fontSize = 12.sp,
            )
        }
    }
}

/** 全局统一空状态：图标 + 文案 + 可选重试按钮。 */
@Composable
fun BlinkEmptyState(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    retryLabel: String = "重试",
) {
    val colors = BlinkTheme.colors
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.SearchOff,
            contentDescription = null,
            tint = colors.muted.copy(alpha = 0.5f),
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = message,
            color = colors.muted,
            fontSize = 13.sp,
        )
        if (onRetry != null) {
            Spacer(Modifier.height(16.dp))
            BlinkButton(text = retryLabel, onClick = onRetry, style = BlinkButtonStyle.Ghost)
        }
    }
}

/** 全局统一错误状态：图标 + 文案 + 可选重试按钮。 */
@Composable
fun BlinkErrorState(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    retryLabel: String = "重试",
) {
    val colors = BlinkTheme.colors
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = colors.muted.copy(alpha = 0.5f),
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = message,
            color = colors.muted,
            fontSize = 13.sp,
        )
        if (onRetry != null) {
            Spacer(Modifier.height(16.dp))
            BlinkButton(text = retryLabel, onClick = onRetry, style = BlinkButtonStyle.Primary)
        }
    }
}

/**
 * 设置页"行内开关卡片"——
 * 图标（36dp 圆角方块 + tint 色）+ 标题 + 可选小字副说明 + 右侧 BlinkSwitch。
 * 点击整行或拨动开关均可切换。
 */
@Composable
fun SettingSwitchCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccent.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = tween(140),
        label = "settSwitchCard",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .background(if (pressed) BlinkTheme.colors.deep else BlinkTheme.colors.card)
            .border(
                1.dp,
                if (pressed) accent.primary.copy(alpha = 0.45f) else BlinkTheme.colors.line.copy(alpha = 0.08f),
                RoundedCornerShape(16.dp),
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = { onCheckedChange(!checked) },
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(iconTint.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = BlinkTheme.colors.text,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                color = BlinkTheme.colors.muted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BlinkSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

/** 根据背景亮度自动选择深色或白色前景，保证任意强调色下文字都可读。 */
private fun onAccentColor(background: Color): Color {
    val dark = Color(0xFF1B0E05)
    fun contrast(a: Color, b: Color): Float {
        val la = a.luminance() + 0.05f
        val lb = b.luminance() + 0.05f
        return if (la > lb) la / lb else lb / la
    }
    return if (contrast(background, dark) >= contrast(background, Color.White)) dark else Color.White
}
