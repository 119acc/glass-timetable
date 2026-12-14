package com.glass.timetable.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.util.lerp
import ui.feice.mochi.theme.MochiColorScheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * 无图背景的形态预设。
 *
 * **只换形状，不换配色**：所有颜色都从主题色推出来（primary / tertiary / background），
 * 换主题色七套一起变。这一点是踩过坑的 —— 上一版「氛围预设」是四套写死的配色
 * （橙/蓝/紫/青），选暖霞 + 翠绿主题就成了一坨脏橙绿，最后整套被删掉。
 *
 * 分三组：
 * - **柔和的**（[Solid] / [Glow]）：安静耐看，玻璃透出来只是同一片色的深浅变化。
 * - **有图案的**（[Ripple] / [Prism] / [Dots] / [Waves] / [Rays]）：圆环、直线、点、波纹、放射线。
 *   液态玻璃真正好看的时刻，是背景里有「能被折弯、能被放大」的东西 —— 纯渐变是折不出东西的。
 * - **有图案的**（[Ripple] / [Prism] / [Dots] / [Waves] / [Rays]）：圆环、直线、点阵、波纹、放射线。
 *   液态玻璃真正好看的时刻，是背景里有「能被折弯、能被放大」的东西 —— 纯渐变是折不出东西的。
 *
 * 都是**静态**的：这层是玻璃的采样源，它一动就要整窗重录（见 AnimatedBackground）。
 */
enum class BackgroundPreset(val label: String, val subtitle: String) {
    Solid("纯色", "只有一层主题底色，最安静也最省电"),
    Glow("柔光", "大范围柔光缓慢呼吸，玻璃上是同一片色的深浅变化"),
    Ripple("波纹", "同心圆环从左上荡开，折射在环上最明显"),
    Prism("格栅", "斜向等距细线，直线被折弯时最像液体"),
    Dots("点阵", "交错排列的圆点，玻璃压上去像一块放大镜"),
    Waves("水波", "十几条横向正弦细线，折射把线拗成水纹"),
    Rays("星芒", "从左上角发散的细线，折射会把它拧成一把扇"),
    ;

    companion object {
        fun of(index: Int): BackgroundPreset = entries.getOrElse(index) { Glow }

        fun indexOf(preset: BackgroundPreset): Int = entries.indexOf(preset)
    }
}

/**
 * 把预设画进当前画布。
 *
 * 尺寸全部按画布的比例算（不用 dp），所以同一段代码既能画全屏背景，
 * 也能直接画设置页里那个几十 dp 的预览块 —— 预览就是真身的缩略图，不会「看着不一样」。
 *
 * [phase] 只有 [BackgroundPreset.Glow] 用（光斑缓慢呼吸）；其余几套刻意不动，
 * 免得开着玻璃时整窗每帧重录。
 */
fun DrawScope.drawBackgroundPreset(
    preset: BackgroundPreset,
    colors: MochiColorScheme,
    phase: Float = 0.5f,
) {
    drawRect(colors.background)
    if (preset == BackgroundPreset.Solid) return

    val w = size.width
    val h = size.height
    val unit = max(w, h)
    val dark = colors.isDark
    val primary = colors.primary
    val tertiary = colors.tertiary

    when (preset) {
        BackgroundPreset.Glow -> drawGlow(w, h, unit, dark, primary, tertiary, phase)
        BackgroundPreset.Dots -> drawDots(w, h, unit, dark, colors, primary, tertiary)
        BackgroundPreset.Waves -> drawWaves(w, h, unit, dark, colors, primary, tertiary)
        BackgroundPreset.Rays -> drawRays(w, h, unit, dark, colors, primary, tertiary)
        BackgroundPreset.Ripple -> drawRipple(w, h, unit, dark, colors, primary, tertiary)
        BackgroundPreset.Prism -> drawPrism(w, h, unit, dark, colors, primary, tertiary)
        BackgroundPreset.Solid -> Unit
    }
}

/**
 * 一团柔光。
 *
 * 四段落色而不是「实色 → 全透明」两段：两段出来是极平滑的渐变，
 * 玻璃采到的还是同一片色，看起来跟没开玻璃一样。0–50% 保持近乎实色、
 * 之后才柔化，玻璃里才有「一块有边界的东西」可折。
 */
private fun DrawScope.blob(color: Color, center: Offset, radius: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to color,
                0.50f to color.copy(alpha = color.alpha * 0.88f),
                0.78f to color.copy(alpha = color.alpha * 0.36f),
                1f to color.copy(alpha = 0f),
            ),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}

private fun DrawScope.drawGlow(
    w: Float,
    h: Float,
    unit: Float,
    dark: Boolean,
    primary: Color,
    tertiary: Color,
    phase: Float,
) {
    val scale = if (dark) 0.46f else 1f
    val turn = phase * 6.28f
    blob(
        primary.copy(alpha = 0.58f * scale),
        Offset(lerp(0.12f, 0.58f, phase) * w, lerp(0.10f, 0.26f, phase) * h),
        unit * (0.72f + sin(turn) * 0.02f),
    )
    blob(
        tertiary.copy(alpha = 0.46f * scale),
        Offset(lerp(0.82f, 0.28f, phase) * w, lerp(0.72f, 0.92f, phase) * h),
        unit * 0.66f,
    )
    // 第三处小亮斑：边界比前两团更陡。整页只有两团超大柔光时，
    // 玻璃采到的是近乎纯色的一块，什么折射都看不出来。
    blob(
        primary.copy(alpha = if (dark) 0.26f else 0.40f),
        Offset(lerp(0.86f, 0.58f, phase) * w, lerp(0.24f, 0.62f, phase) * h),
        unit * (0.44f + sin(turn * 0.8f) * 0.03f),
    )
}

/**
 * 波纹：从左上荡开的同心圆环。
 *
 * 圆环是玻璃最喜欢的图案 —— 折射会把环掰出两三段错位，环越锐利、错位越明显。
 * 所以用「细描边 + 中等透明」而不是大色块，环距也做得比较密，玻璃才折得动。
 */
private fun DrawScope.drawRipple(
    w: Float,
    h: Float,
    unit: Float,
    dark: Boolean,
    colors: MochiColorScheme,
    primary: Color,
    tertiary: Color,
) {
    val center = Offset(w * 0.22f, h * 0.18f)
    // 中心先给一团亮，环才有「从这儿荡出来」的源头
    blob(primary.copy(alpha = if (dark) 0.34f else 0.30f), center, unit * 0.62f)

    val ring = lerpColor(primary, colors.background, if (dark) 0.25f else 0.12f)
    val ringAlt = lerpColor(tertiary, colors.background, if (dark) 0.35f else 0.20f)
    // 环距按画布长边定：全屏约 30dp 一圈，缩略图里就是 2~3 像素，同一个比例
    val step = unit * 0.075f
    val stroke = step * 0.34f
    var i = 0
    var r = step * 0.9f
    while (r < unit * 1.45f) {
        val c = if (i % 2 == 0) ring else ringAlt
        drawCircle(
            color = c.copy(alpha = if (dark) 0.22f else 0.26f),
            radius = r,
            center = center,
            style = Stroke(width = stroke),
        )
        i++
        r += step
    }
}

/**
 * 格栅：斜向等距细线 + 两团柔光。
 *
 * 线比上一版更实一点（0.05 → 0.09）：太淡的话玻璃折出来的弯折根本看不见，
 * 这一套的价值全在「直线被折弯」那一下。
 */
private fun DrawScope.drawPrism(
    w: Float,
    h: Float,
    unit: Float,
    dark: Boolean,
    colors: MochiColorScheme,
    primary: Color,
    tertiary: Color,
) {
    blob(primary.copy(alpha = if (dark) 0.30f else 0.34f), Offset(w * 0.18f, h * 0.16f), unit * 0.80f)
    blob(tertiary.copy(alpha = if (dark) 0.24f else 0.26f), Offset(w * 0.88f, h * 0.82f), unit * 0.72f)

    // 线距按画布短边定：全屏是 20 来 dp，预览块里就是 2~3 个像素，缩略图也是同一个比例
    val gap = max(size.minDimension * 0.075f, 2f)
    val lineWidth = max(gap * 0.14f, 0.9f)
    val line = if (dark) {
        Color.White.copy(alpha = 0.09f)
    } else {
        lerpColor(colors.onSurface, primary, 0.35f).copy(alpha = 0.09f)
    }
    rotate(-24f) {
        var x = -unit
        while (x < unit * 2f) {
            drawRect(
                color = line,
                topLeft = Offset(x, -unit),
                size = Size(lineWidth, unit * 3f),
            )
            x += gap
        }
    }
}

/**
 * 点阵：交错排列的圆点。
 *
 * 和 [Prism] 是同一种思路的两面 —— 那边是直线被折弯，这边是**点被放大**：
 * 玻璃的折射本质是个放大率不为 1 的位移场，圆点压在下面会变成一颗颗小凸起，
 * 像贴了一块放大镜。点距取短边的 10%，一屏十几行，够密又不会碎成噪点。
 */
private fun DrawScope.drawDots(
    w: Float,
    h: Float,
    unit: Float,
    dark: Boolean,
    colors: MochiColorScheme,
    primary: Color,
    tertiary: Color,
) {
    // 底色给一点色相，否则整页是纯灰，玻璃透出来无色可折
    blob(primary.copy(alpha = if (dark) 0.26f else 0.30f), Offset(w * 0.20f, h * 0.18f), unit * 0.80f)
    blob(tertiary.copy(alpha = if (dark) 0.20f else 0.22f), Offset(w * 0.85f, h * 0.80f), unit * 0.70f)

    val gap = size.minDimension * 0.105f
    val radius = gap * 0.17f
    val dot = if (dark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        lerpColor(colors.onSurface, primary, 0.40f).copy(alpha = 0.13f)
    }
    // 密排：隔行错半格、纵向间距压到 0.86 格，斜着看不会出现「竖沟」
    var y = gap * 0.5f
    var row = 0
    while (y < h + gap) {
        var x = if (row % 2 == 0) gap * 0.5f else gap
        while (x < w + gap) {
            drawCircle(color = dot, radius = radius, center = Offset(x, y))
            x += gap
        }
        y += gap * 0.86f
        row++
    }
}

/**
 * 水波：十几条横向的正弦细线。
 *
 * 和 [Ripple] 是同一种「水」的两面：圆环是往下砸出来的，横向波纹是被推开的。
 * 玻璃横跨几条线时，折射会把线拗成 S 形，线的纵向间距正好暴露位移的梯度，
 * 水感比圆环更直接。
 */
private fun DrawScope.drawWaves(
    w: Float,
    h: Float,
    unit: Float,
    dark: Boolean,
    colors: MochiColorScheme,
    primary: Color,
    tertiary: Color,
) {
    blob(primary.copy(alpha = if (dark) 0.28f else 0.32f), Offset(w * 0.24f, h * 0.20f), unit * 0.78f)
    blob(tertiary.copy(alpha = if (dark) 0.20f else 0.22f), Offset(w * 0.80f, h * 0.78f), unit * 0.68f)

    val line = if (dark) {
        Color.White.copy(alpha = 0.11f)
    } else {
        lerpColor(colors.onSurface, primary, 0.40f).copy(alpha = 0.10f)
    }
    val stroke = Stroke(width = max(size.minDimension * 0.0045f, 1f))
    val amp = size.minDimension * 0.035f
    val lines = 13
    val stepX = w / 36f
    for (i in 0 until lines) {
        val baseY = h * ((i + 0.7f) / (lines + 0.4f))
        // 每条线的相位和波长都错开一点，不然会像一排整齐的波浪号
        val phase = i * 0.55f
        val waveLen = 1.15f + (i % 3) * 0.18f
        val path = Path()
        var x = -stepX
        path.moveTo(x, baseY + sin(x / w * 6.2832f * waveLen + phase) * amp)
        while (x < w + stepX) {
            x += stepX
            path.lineTo(x, baseY + sin(x / w * 6.2832f * waveLen + phase) * amp)
        }
        drawPath(path, color = line, style = stroke)
    }
}

/**
 * 星芒：从左上角外侧发散的一组细线。
 *
 * 和 [Prism] 的平行线正相反：**间距越往外越大**。玻璃盖上去时，折射对位移的放大
 * 是跟着位置走的，放射线会被拧成一把扇 —— 扇面往里收、往外开，
 * 是所有图案里形变最夸张的一套。
 */
private fun DrawScope.drawRays(
    w: Float,
    h: Float,
    unit: Float,
    dark: Boolean,
    colors: MochiColorScheme,
    primary: Color,
    tertiary: Color,
) {
    blob(primary.copy(alpha = if (dark) 0.26f else 0.30f), Offset(w * 0.30f, h * 0.24f), unit * 0.70f)
    blob(tertiary.copy(alpha = if (dark) 0.18f else 0.20f), Offset(w * 0.82f, h * 0.76f), unit * 0.62f)

    val center = Offset(-w * 0.10f, h * 0.06f)
    val line = if (dark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        lerpColor(colors.onSurface, primary, 0.40f).copy(alpha = 0.09f)
    }
    val stroke = max(unit * 0.0022f, 1f)
    val count = 26
    // 只铺开一个扇形（约 100°）：全周放射会有一半跑到屏幕外，白白多画二十条线
    val from = (PI * 0.16).toFloat()
    val span = (PI * 0.56).toFloat()
    val len = unit * 2.2f
    for (i in 0 until count) {
        val a = from + span * (i / (count - 1f))
        drawLine(
            color = line,
            start = center,
            end = Offset(center.x + cos(a) * len, center.y + sin(a) * len),
            strokeWidth = stroke,
        )
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color = Color(
    red = lerp(a.red, b.red, t),
    green = lerp(a.green, b.green, t),
    blue = lerp(a.blue, b.blue, t),
    alpha = lerp(a.alpha, b.alpha, t),
)
