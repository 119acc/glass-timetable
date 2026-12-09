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
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.sin
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme

/**
 * iOS 26 风格的动态液态背景：缓慢漂移的彩色光斑 + 渐变底。
 * 玻璃组件（MochiGlassSurface / 滚动边缘毛玻璃）会实时透出这层背景。
 *
 * 性能要点（修复页面卡顿）：
 * - 光斑用 [Brush.radialGradient] 在**单个 Canvas** 里直接绘制，替代原先 4 个
 *   `Box + graphicsLayer` 的全屏离屏图层。原来每帧要合成 4 层 1080×2400 半透明纹理，
 *   填充率 + 图层合成把 GPU 压满；现在每帧只有一次画布绘制，没有离屏缓冲。
 * - 背景漂移周期 22 秒，极其缓慢，没必要按 60fps 重绘。这里改为约 20fps 自驱更新，
 *   肉眼完全看不出差别，却让「背景重绘 → backdrop 失效 → 全站玻璃重采样」的频率
 *   降到约 1/3，滚动 / 切页时主线程与 GPU 都有余量。
 * - 读取 [LocalMochiReduceMotion]：开启「减弱动态效果」后光斑冻结，背景静止 →
 *   backdrop 只采集一次 → 所有玻璃表面不再反复重采样。
 */
@Composable
fun AnimatedBackground(modifier: Modifier = Modifier) {
    val colors = MochiTheme.colorScheme
    val base = colors.background
    val primary = colors.primary
    val secondary = colors.secondary
    val tertiary = colors.tertiary
    val reduceMotion = LocalMochiReduceMotion.current

    var t by remember { mutableFloatStateOf(0.5f) }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion == true) {
            t = 0.5f
            return@LaunchedEffect
        }
        while (isActive) {
            // 22s 往返相位，约 20fps 更新（50ms 一步）。
            val phase = (SystemClock.uptimeMillis() % 22_000L) / 22_000f
            t = if (phase < 0.5f) phase * 2f else (1f - phase) * 2f
            delay(50L)
        }
    }

    Canvas(modifier.fillMaxSize()) {
        // 深色模式下主色是浅色调（tone 80 左右），同样的不透明度叠在深底上会把整页照成灰白，
        // 玻璃和文字的对比全没了。按主题压一档光斑强度，深色下只留一点色彩倾向。
        val glowScale = if (colors.isDark) 0.42f else 1f
        // 先铺一层不透明底色。之前只画一条「首尾 alpha 0.05 / 0.04」的渐变，
        // 两头是半透明的，深色主题下就漏出窗口的浅色底，整页变成灰白（白字直接看不见）。
        drawRect(color = base)
        // 再叠全幅微弱渐染：即便光斑暂时飘出可视区，玻璃磨砂面仍能透到色彩。
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to primary.copy(alpha = if (colors.isDark) 0.05f else 0.10f),
                    0.5f to Color.Transparent,
                    1f to tertiary.copy(alpha = if (colors.isDark) 0.04f else 0.08f),
                ),
            ),
        )

        // 单个径向柔光：radius 略大于名义尺寸，边缘渐隐，观感接近被大半径模糊过的圆。
        fun glow(color: Color, sizeDp: Float, nx: Float, ny: Float, scale: Float) {
            val radius = sizeDp.dp.toPx() * 0.9f * scale
            val center = Offset(nx * size.width, ny * size.height)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color, color.copy(alpha = 0f)),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }

        val turn = t * 6.28f
        glow(primary.copy(alpha = 0.62f * glowScale), 360f, lerp(-0.2f, 0.5f, t), lerp(-0.1f, 0.3f, t), 1f + sin(turn) * 0.12f)
        glow(tertiary.copy(alpha = 0.52f * glowScale), 320f, lerp(0.6f, 0.1f, t), lerp(0.4f, 0.9f, t), 1f + cos(turn) * 0.15f)
        glow(secondary.copy(alpha = 0.46f * glowScale), 300f, lerp(0.3f, 0.8f, t), lerp(0.7f, 0.2f, t), 1f + sin(turn + 1f) * 0.1f)
        glow(primary.copy(alpha = 0.34f * glowScale), 260f, lerp(0.8f, 0.4f, t), lerp(0.2f, 0.6f, t), 1f + cos(turn + 0.5f) * 0.13f)
    }
}
