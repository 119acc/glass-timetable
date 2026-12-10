package com.glass.timetable.ui.components

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.sin
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme

/**
 * 全屏壁纸：**整个应用只有这一处画背景**。
 *
 * 之前「纯色」模式只是把光斑颜色设成 Color.Transparent，结果 copy(alpha) 把 RGB 留成黑色，
 * 画出来是四个半透明黑斑，纯色自然不纯。现在纯色模式直接一把 drawRect 返回，
 * 不画渐染、不画光斑、也不再跑动画。
 *
 * 其余预设也只保留「一层不透明底 + 两个柔光」，不再叠加全幅渐染 + 四个光斑。
 */
@Composable
fun AnimatedBackground(modifier: Modifier = Modifier, preset: Int = 0) {
    val colors = MochiTheme.colorScheme
    val reduceMotion = LocalMochiReduceMotion.current
    val lifecycle = LocalLifecycleOwner.current
    val flat = preset == 3 || reduceMotion == true

    // 纯色模式用绝对纯的白/黑，不掺主题色的灰；其余预设用主题背景打底
    val base = if (preset == 3) {
        if (colors.isDark) Color(0xFF0C0E12) else Color.White
    } else {
        colors.background
    }

    val primary = when (preset) {
        1 -> Color(0xFFFF9F0A)
        2 -> Color(0xFF0A84FF)
        else -> colors.primary
    }
    val secondary = when (preset) {
        1 -> Color(0xFFFF375F)
        2 -> Color(0xFF64D2FF)
        else -> colors.tertiary
    }

    var t by remember { mutableFloatStateOf(0.5f) }
    LaunchedEffect(flat, lifecycle) {
        if (flat) {
            t = 0.5f
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                val phase = (SystemClock.uptimeMillis() % 22_000L) / 22_000f
                t = if (phase < 0.5f) phase * 2f else (1f - phase) * 2f
                delay(100L)
            }
        }
    }

    Canvas(modifier.fillMaxSize()) {
        drawRect(color = base)
        if (flat) return@Canvas

        val glowScale = if (colors.isDark) 0.42f else 1f
        fun glow(color: Color, sizeDp: Float, nx: Float, ny: Float, scale: Float = 1f) {
            val radius = sizeDp.dp.toPx() * scale
            val center = Offset(nx * size.width, ny * size.height)
            drawCircle(
                brush = Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center, radius),
                radius = radius,
                center = center,
            )
        }
        val turn = t * 6.28f
        val breath = 1f + sin(turn) * 0.05f
        glow(
            primary.copy(alpha = 0.55f * glowScale), 380f,
            lerp(0.12f, 0.58f, t), lerp(0.10f, 0.26f, t), breath,
        )
        glow(
            secondary.copy(alpha = 0.42f * glowScale), 340f,
            lerp(0.82f, 0.28f, t), lerp(0.72f, 0.92f, t), 1f + cos(turn) * 0.05f,
        )
    }
}
