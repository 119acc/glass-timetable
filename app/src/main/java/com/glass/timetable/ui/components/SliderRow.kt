package com.glass.timetable.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import ui.feice.mochi.theme.MochiTheme

/**
 * 设置页滑杆。
 *
 * 命中区整行 44dp，但**只有在拇指附近按下才响应**：按下不改值，拖动按「相对位移」改变，
 * 松手才提交。之前是「按下即定位 + 点哪跳哪」，在设置这种纵向长页里，手指稍微落偏一点
 * 就会把参数一把拽到另一头（比如清晰度、厚度），等于误触；现在落到轨道上是无效操作，值不会跳。
 */
@Composable
fun StyleSliderRow(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val colors = MochiTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val intervals = (steps + 1).coerceAtLeast(1)
    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f

    // 点击/拖动 → 吸附到档位
    val current by rememberUpdatedState(value)
    val onChange by rememberUpdatedState(onValueChange)
    val onFinished by rememberUpdatedState(onValueChangeFinished)
    // steps <= 0 = 连续滑杆（和 Compose Slider 的语义一致）：
    // 之前这里不分情况一律按 intervals 取整，steps 默认 0 时 intervals 是 1，
    // 于是「连续」滑杆其实只有两端两个值，等于一个开关。
    val snap = remember(valueRange, intervals, steps) {
        { raw: Float ->
            if (steps <= 0) {
                raw.coerceIn(valueRange.start, valueRange.endInclusive)
            } else {
                val t = ((raw - valueRange.start) / span).coerceIn(0f, 1f)
                val snapped = (t * intervals).roundToInt() / intervals.toFloat()
                valueRange.start + snapped * span
            }
        }
    }

    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, color = colors.onSurface)
            Text(valueText, color = colors.onSurfaceVariant)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .pointerInput(valueRange, intervals, steps) {
                    val slop = viewConfiguration.touchSlop
                    // 拇指半径 11dp，抓到 26dp 以内都算「抓住了」——比圆点大一圈，
                    // 手指按上去不用对得特别准，但落在轨道其余位置上不会生效。
                    val thumbR = 11.dp.toPx()
                    val grabR = 26.dp.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val trackLeft = thumbR
                        val trackRight = size.width - thumbR
                        val trackW = (trackRight - trackLeft).coerceAtLeast(1f)
                        val startValue = current
                        val startT = ((startValue - valueRange.start) / span).coerceIn(0f, 1f)
                        val thumbX = trackLeft + trackW * startT
                        // 没按在拇指上：原地返回，不消费事件，让页面照常滚动
                        if (abs(down.position.x - thumbX) > grabR) return@awaitEachGesture

                        var lastValue = startValue
                        var dragging = false
                        fun apply(x: Float) {
                            val v = snap(startValue + (x / trackW) * span)
                            if (v != lastValue) {
                                lastValue = v
                                onChange(v)
                                // 只有按档吸附的滑杆才震：连续滑杆每动一点都震，手会麻
                                if (steps > 0) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val dx = change.position.x - down.position.x
                            val dy = change.position.y - down.position.y
                            if (!dragging) {
                                if (abs(dx) > slop && abs(dx) > abs(dy)) {
                                    // 横向为主 → 开始拖滑杆（按相对位移走，不会一步跳到底）
                                    dragging = true
                                    change.consume()
                                    apply(dx)
                                } else if (abs(dy) > slop) {
                                    // 纵向为主 → 交给页面滚动，不抢
                                    break
                                }
                            } else {
                                change.consume()
                                apply(dx)
                            }
                            if (!change.pressed) break
                        }
                        // 抬手后再落地：避免拖动中每一格都触发一次重活（比如重排闹钟）。
                        // 只是按了一下拇指（没拖动）就不提交，值也没变。
                        if (dragging) onFinished?.invoke()
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Canvas(Modifier.fillMaxWidth().height(20.dp)) {
                val t = ((value - valueRange.start) / span).coerceIn(0f, 1f)
                val trackH = 6.dp.toPx()
                val thumbR = 11.dp.toPx()
                val cy = size.height / 2f
                // 轨道留出拇指半径，两端不会顶出去
                val left = thumbR
                val right = size.width - thumbR
                val w = (right - left).coerceAtLeast(1f)

                drawTrack(
                    left = left,
                    right = right,
                    cy = cy,
                    height = trackH,
                    color = colors.onSurface.copy(alpha = 0.14f),
                )
                val thumbX = left + w * t
                drawTrack(
                    left = left,
                    right = thumbX,
                    cy = cy,
                    height = trackH,
                    color = colors.primary,
                )
                // 拇指：白底 + 极淡描边，深色模式下也立得住
                drawCircle(
                    color = Color.White.copy(alpha = 0.96f),
                    radius = thumbR,
                    center = Offset(thumbX, cy),
                )
                drawCircle(
                    color = colors.onSurface.copy(alpha = 0.10f),
                    radius = thumbR,
                    center = Offset(thumbX, cy),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
                )
                drawCircle(
                    color = colors.primary.copy(alpha = 0.85f),
                    radius = thumbR * 0.30f,
                    center = Offset(thumbX, cy),
                )
            }
        }
    }
}

private fun DrawScope.drawTrack(
    left: Float,
    right: Float,
    cy: Float,
    height: Float,
    color: Color,
) {
    if (right <= left) return
    drawRoundRect(
        color = color,
        topLeft = Offset(left, cy - height / 2f),
        size = Size(right - left, height),
        cornerRadius = CornerRadius(height / 2f),
    )
}
