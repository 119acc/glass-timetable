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
 * 不用 MochiListSliderRow 的原因：它只能拖动那个小拇指，且要求按在拇指上才开始，
 * 目标只有 20dp 左右，手指稍微偏一点就变成滚动页面 —— 实际用起来「很难拖」。
 * 这里整行 44dp 都是命中区：**按下即定位到该位置**，随后跟手拖动，
 * 每跳一格给一次触感，参数手感是「点哪跳哪」。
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
    val snap = remember(valueRange, intervals) {
        { raw: Float ->
            val t = ((raw - valueRange.start) / span).coerceIn(0f, 1f)
            val snapped = (t * intervals).roundToInt() / intervals.toFloat()
            valueRange.start + snapped * span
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
                .pointerInput(valueRange, intervals) {
                    val slop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var lastValue = current
                        var dragging = false
                        fun apply(x: Float) {
                            val v = snap(valueRange.start + (x.coerceIn(0f, size.width.toFloat()) / size.width) * span)
                            if (v != lastValue) {
                                lastValue = v
                                onChange(v)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val dx = change.position.x - down.position.x
                            val dy = change.position.y - down.position.y
                            if (!dragging) {
                                if (abs(dx) > slop && abs(dx) > abs(dy)) {
                                    // 横向为主 → 开始拖滑杆
                                    dragging = true
                                    change.consume()
                                    apply(change.position.x)
                                } else if (abs(dy) > slop) {
                                    // 纵向为主 → 交给页面滚动，不抢
                                    break
                                }
                            } else {
                                change.consume()
                                apply(change.position.x)
                            }
                            if (!change.pressed) {
                                // 没移动过就是一次点击：抬手时跳过去（点哪跳哪）
                                if (!dragging) apply(change.position.x)
                                break
                            }
                        }
                        if (dragging) {
                            // 抬手后再落地：避免拖动中每一格都触发一次重活（比如重排闹钟）
                            onFinished?.invoke()
                        }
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
