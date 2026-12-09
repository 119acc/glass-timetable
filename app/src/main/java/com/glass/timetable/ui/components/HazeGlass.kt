package com.glass.timetable.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * 液态玻璃面板：Haze 负责「模糊背景」，这里补上 iOS 26 玻璃剩下的三件事——着色膜、亮边、顶部高光。
 *
 * 为什么换成 Haze：Mochi 的玻璃是一块一块的 AGSL 折射着色器，每一块都要把背景整幅重采样一遍；
 * 标签栏这种「一条栏里好几个玻璃单元」的结构，在切页 / 滚动时会同时跑好几遍全分辨率着色器，
 * 主线程不慢（0.5–4ms）但渲染线程 50–180ms，就是切页卡顿的来源。
 * Haze 是「一次录制 + 降采样高斯模糊」，[inputScale] 把采样面缩到 1/3，填充率降到零头，
 * 而且同一帧里所有玻璃面板共用同一份录制。
 *
 * @param inputScale 模糊的采样比例，越小越快。0.35 在手机上肉眼已看不出和全分辨率的差别
 */
@OptIn(ExperimentalHazeApi::class)
@Composable
fun HazeGlassPanel(
    state: HazeState,
    shape: Shape,
    modifier: Modifier = Modifier,
    blurRadius: Dp = 26.dp,
    tint: Color = Color.White.copy(alpha = 0.26f),
    borderColor: Color = Color.White.copy(alpha = 0.55f),
    specularAlpha: Float = 0.14f,
    /**
     * 模糊的采样比例。null = 用 Haze 的 Auto：它按模糊半径自己算一个很小的采样面
     * （半径越大缩得越狠）。手动给 Fixed 通常比 Auto 更大、更慢——这里踩过：
     * 写死 0.32 之后渲染线程从 29ms 回到 89ms。
     */
    inputScale: HazeInputScale? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    Box(
        modifier
            .clip(shape)
            .hazeEffect(state = state) {
                this.blurRadius = blurRadius
                if (inputScale != null) this.inputScale = inputScale
                this.tints = listOf(HazeTint(tint))
                this.backgroundColor = Color.Transparent
                this.noiseFactor = 0f
                this.blurEnabled = true
            }
            // 顶部高光 + 下缘反光：没有这两道，模糊 + 着色只会像一块磨砂塑料，玻璃的「厚度」就没了。
            // 用 background 而不是 drawWithContent：高光必须画在内容（图标、文字）下面，
            // 否则白色高光会盖在图标上，把图标洗淡。
            .background(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = specularAlpha),
                    0.45f to Color.Transparent,
                    0.72f to Color.Transparent,
                    1f to Color.White.copy(alpha = specularAlpha * 0.35f),
                ),
            )
            .border(1.dp, borderColor, shape),
        content = content,
    )
}

/** 玻璃描边：一层很亮的细边是液态玻璃的「标志性厚度」，深色主题下调低，避免夜里发灰 */
@Composable
fun glassBorderColor(dark: Boolean): Color =
    if (dark) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.85f)

/**
 * 玻璃的着色膜：只给一层很淡的白，让底下的背景色彩透上来。
 * 之前这里给到 0.28 + 顶部高光 0.20，两层白叠起来就成了不透明的奶白片，玻璃立刻变塑料。
 */
@Composable
fun glassTintColor(container: Color, dark: Boolean): Color =
    if (dark) container.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f)
