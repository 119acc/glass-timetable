package com.glass.timetable.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.cos
import kotlin.math.sin
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme

/**
 * iOS 26 风格的动态液态背景：缓慢漂移的彩色光斑 + 渐变底。
 * 玻璃组件（MochiGlassSurface / 滚动边缘毛玻璃）会实时透出这层背景。
 *
 * 性能要点（修复 UI 卡顿）：
 * - 光斑用 [Brush.radialGradient] 绘制柔光，替代原先的 Modifier.blur(90.dp)。
 *   大半径 blur 每帧都要离屏缓冲 + 多次高斯模糊，是卡顿主因；径向渐变一次绘制即可。
 * - 读取 [LocalMochiReduceMotion]：开启「减弱动态效果」后冻结光斑位置，
 *   背景静止 → backdrop 只采集一次 → 所有玻璃表面不再每帧重采样模糊。
 */
@Composable
fun AnimatedBackground(modifier: Modifier = Modifier) {
    val colors = MochiTheme.colorScheme
    val base = colors.background
    val primary = colors.primary
    val secondary = colors.secondary
    val tertiary = colors.tertiary
    val reduceMotion = LocalMochiReduceMotion.current

    val infinite = rememberInfiniteTransition(label = "liquid-bg")
    val animatedT by infinite.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(22000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "t",
    )
    // 减弱动效时取常量，不再读取动画值，避免每帧重组与 backdrop 重采集。
    val t = if (reduceMotion == true) 0.5f else animatedT

    Box(
        modifier
            .fillMaxSize()
            // 全幅微弱渐染：即便光斑暂时飘出可视区，玻璃磨砂面仍能透到色彩，
            // 避免整屏发白、玻璃失去液态质感。
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to primary.copy(alpha = 0.10f),
                        0.5f to base,
                        1f to tertiary.copy(alpha = 0.08f),
                    ),
                )
            )
    ) {
        Blob(
            color = primary.copy(alpha = 0.62f),
            size = 360.dp,
            offset = { w, h ->
                Offset(lerp(-0.2f, 0.5f, t) * w, lerp(-0.1f, 0.3f, t) * h)
            },
            rotation = t * 360f,
            scale = 1f + sin(t * 6.28f) * 0.12f,
        )
        Blob(
            color = tertiary.copy(alpha = 0.52f),
            size = 320.dp,
            offset = { w, h ->
                Offset(lerp(0.6f, 0.1f, t) * w, lerp(0.4f, 0.9f, t) * h)
            },
            rotation = -t * 240f,
            scale = 1f + cos(t * 6.28f) * 0.15f,
        )
        Blob(
            color = secondary.copy(alpha = 0.46f),
            size = 300.dp,
            offset = { w, h ->
                Offset(lerp(0.3f, 0.8f, t) * w, lerp(0.7f, 0.2f, t) * h)
            },
            rotation = t * 180f,
            scale = 1f + sin(t * 6.28f + 1f) * 0.1f,
        )
        Blob(
            color = primary.copy(alpha = 0.34f),
            size = 260.dp,
            offset = { w, h ->
                Offset(lerp(0.8f, 0.4f, t) * w, lerp(0.2f, 0.6f, t) * h)
            },
            rotation = -t * 300f,
            scale = 1f + cos(t * 6.28f + 0.5f) * 0.13f,
        )
    }
}

@Composable
private fun Blob(
    color: Color,
    size: Dp,
    offset: (Float, Float) -> Offset,
    rotation: Float,
    scale: Float,
) {
    // 柔光尺寸略大于光斑，让渐变边缘充分扩散，观感接近被大半径模糊过的圆。
    val glowSize = size * 1.8f
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val o = offset(size.toPx(), size.toPx())
                translationX = o.x
                translationY = o.y
                rotationZ = rotation
                scaleX = scale
                scaleY = scale
            }
    ) {
        Box(
            Modifier
                .size(glowSize)
                .offset(x = -glowSize / 2, y = -glowSize / 2)
                .background(
                    Brush.radialGradient(
                        colors = listOf(color, color.copy(alpha = 0f)),
                    )
                )
        )
    }
}
