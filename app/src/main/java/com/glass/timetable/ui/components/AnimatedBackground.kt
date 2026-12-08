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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.cos
import kotlin.math.sin
import ui.feice.mochi.theme.MochiTheme
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draw.blur

/**
 * iOS 26 风格的动态液态背景：缓慢漂移的彩色光斑 + 渐变底。
 * 玻璃组件（MochiGlassSurface / 滚动边缘毛玻璃）会实时透出这层背景。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun AnimatedBackground(modifier: Modifier = Modifier) {
    val colors = MochiTheme.colorScheme
    val base = colors.background
    val primary = colors.primary
    val secondary = colors.tertiary

    val infinite = rememberInfiniteTransition(label = "liquid-bg")
    val t by infinite.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(18000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "t",
    )

    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(base, base)))
    ) {
        Blob(
            color = primary.copy(alpha = 0.45f),
            size = 320.dp,
            offset = { w, h ->
                Offset(lerp(-0.2f, 0.5f, t) * w, lerp(-0.1f, 0.3f, t) * h)
            },
            rotation = t * 360f,
            scale = 1f + sin(t * 6.28f) * 0.12f,
        )
        Blob(
            color = secondary.copy(alpha = 0.38f),
            size = 280.dp,
            offset = { w, h ->
                Offset(lerp(0.6f, 0.1f, t) * w, lerp(0.4f, 0.9f, t) * h)
            },
            rotation = -t * 240f,
            scale = 1f + cos(t * 6.28f) * 0.15f,
        )
        Blob(
            color = primary.copy(alpha = 0.30f),
            size = 240.dp,
            offset = { w, h ->
                Offset(lerp(0.3f, 0.8f, t) * w, lerp(0.7f, 0.2f, t) * h)
            },
            rotation = t * 180f,
            scale = 1f + sin(t * 6.28f + 1f) * 0.1f,
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun Blob(
    color: Color,
    size: androidx.compose.ui.unit.Dp,
    offset: (Float, Float) -> Offset,
    rotation: Float,
    scale: Float,
) {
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
                .size(size)
                .offset(x = (-size / 2), y = (-size / 2))
                .graphicsLayer { shape = androidx.compose.foundation.shape.CircleShape; clip = true }
                .background(color)
                .blur(90.dp)
        )
    }
}
