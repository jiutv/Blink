package com.blinkbox.tv.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.blinkbox.tv.data.DanmakuItem
import kotlinx.coroutines.isActive
import kotlin.math.max

/** 滚动弹幕走完一屏的基准时长，实际时长按用户速度缩放。 */
private const val SCROLL_DURATION_MS = 8000f

/** 顶部/底部弹幕的停留时长。 */
private const val STATIC_DURATION_MS = 4000L

/**
 * 叠在播放器画面上的弹幕层。
 *
 * 每帧读取 [player] 的播放位置驱动弹幕，不依赖 250ms 的 UI 轮询。
 * 只绘制当前位置附近的弹幕，弹幕量大时也不会每帧遍历全量。
 */
@Composable
fun DanmakuOverlay(
    player: Player,
    items: List<DanmakuItem>,
    enabled: Boolean,
    fontSizeSp: Float,
    alpha: Float,
    speed: Float,
    modifier: Modifier = Modifier,
) {
    if (!enabled || items.isEmpty()) return
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val fontPx = with(density) { fontSizeSp.sp.toPx() }
    val laneHeight = fontPx * 1.6f
    val baseStyle = remember(fontSizeSp) {
        TextStyle(
            fontSize = fontSizeSp.sp,
            fontWeight = FontWeight.Medium,
            shadow = Shadow(Color.Black, Offset(1.5f, 1.5f), 3f),
        )
    }
    val sorted = remember(items) { items.sortedBy { it.timeMs } }
    var framePosition by remember { mutableLongStateOf(0L) }

    // 只在播放中滚动：暂停时保持画面，不推进弹幕
    LaunchedEffect(player, enabled) {
        while (isActive) {
            withFrameNanos { }
            // 播放器释放后 currentPosition 可能抛异常，兜底避免崩溃
            framePosition = runCatching { player.currentPosition }
                .getOrDefault(framePosition)
                .coerceAtLeast(0L)
        }
    }

    Canvas(modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas
        val laneCount = max(1, (height / laneHeight).toInt())
        val duration = (SCROLL_DURATION_MS / speed.coerceIn(0.25f, 4f)).toLong().coerceAtLeast(500L)
        val position = framePosition
        val windowStart = position - max(STATIC_DURATION_MS, duration) - 1
        val windowEnd = position + duration

        var index = lowerBound(sorted, windowStart)
        // 固定弹幕（顶部/底部）最多占屏幕 1/3 高度，避免盖满画面
        val staticLanes = max(1, laneCount / 3)
        while (index < sorted.size && sorted[index].timeMs <= windowEnd) {
            val absoluteIndex = index
            val item = sorted[index]
            index++
            val elapsed = position - item.timeMs
            if (elapsed < 0) continue
            val scale = (item.size / 25f).coerceIn(0.7f, 1.6f)
            val layout = textMeasurer.measure(
                text = item.text,
                style = baseStyle.copy(fontSize = (fontSizeSp * scale).sp),
            )
            val textWidth = layout.size.width.toFloat()
            val textHeight = layout.size.height.toFloat()
            val color = Color(item.color or 0xFF000000.toInt())
            when (item.mode) {
                5 -> {
                    // 顶部固定
                    if (elapsed > STATIC_DURATION_MS) continue
                    val fade = alpha * (1f - elapsed.toFloat() / STATIC_DURATION_MS)
                    val lane = absoluteIndex % staticLanes
                    drawText(
                        textLayoutResult = layout,
                        color = color,
                        topLeft = Offset((width - textWidth) / 2f, 10f + lane * laneHeight),
                        alpha = fade,
                    )
                }

                4 -> {
                    // 底部固定
                    if (elapsed > STATIC_DURATION_MS) continue
                    val fade = alpha * (1f - elapsed.toFloat() / STATIC_DURATION_MS)
                    val lane = absoluteIndex % staticLanes
                    drawText(
                        textLayoutResult = layout,
                        color = color,
                        topLeft = Offset(
                            (width - textWidth) / 2f,
                            height - textHeight - 14f - lane * laneHeight,
                        ),
                        alpha = fade,
                    )
                }

                6 -> {
                    // 逆向滚动：从左往右
                    if (elapsed > duration) continue
                    val progress = elapsed.toFloat() / duration
                    val x = -textWidth + progress * (width + textWidth)
                    val lane = absoluteIndex % laneCount
                    drawText(
                        textLayoutResult = layout,
                        color = color,
                        topLeft = Offset(x, 10f + lane * laneHeight),
                        alpha = alpha,
                    )
                }

                else -> {
                    if (elapsed > duration) continue
                    val progress = elapsed.toFloat() / duration
                    val x = width - progress * (width + textWidth)
                    if (x + textWidth < 0f) continue
                    // 按弹幕在列表中的固定下标分轨：同一条弹幕每帧都不会跳轨
                    val lane = absoluteIndex % laneCount
                    val y = 10f + lane * laneHeight
                    drawText(
                        textLayoutResult = layout,
                        color = color,
                        topLeft = Offset(x, y),
                        alpha = alpha,
                    )
                }
            }
        }
    }
}

/** 找到第一条 timeMs >= [timeMs] 的弹幕下标。 */
private fun lowerBound(items: List<DanmakuItem>, timeMs: Long): Int {
    var low = 0
    var high = items.size
    while (low < high) {
        val mid = (low + high) ushr 1
        if (items[mid].timeMs < timeMs) low = mid + 1 else high = mid
    }
    return low
}
