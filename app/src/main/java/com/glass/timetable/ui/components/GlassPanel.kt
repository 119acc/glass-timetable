package com.glass.timetable.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.glass.timetable.ui.theme.LocalClearTuning
import com.glass.timetable.ui.theme.glassStyleFor
import com.glass.timetable.ui.theme.LocalGlassStrength
import ui.feice.mochi.effect.glass.MochiGlassSurface
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiTheme

/**
 * 面板级玻璃：空态卡、统计卡、成绩卡这类「一块就是个按钮/信息块」的玻璃。
 *
 * 和 [GlassListCard] 一样会跟着「玻璃强度」开关走 —— 这是之前漏掉的一类：
 * 这些卡片各自直接调 `MochiGlassSurface`，没有一处读 [LocalGlassStrength]，
 * 所以关掉液态玻璃之后它们照样跑 AGSL，观感完全没变，等于开关对它们无效。
 *
 * 关闭时画的是同一形状的纯色面板：分组容器色 + 一道极淡的描边，
 * 保留卡片的边界和体积感，只是不再有模糊、折射和边光。
 *
 * ## 结构：底板永远是一张「垫底的图」，内容不在它里面
 *
 * 以前是「开玻璃 → `MochiGlassSurface(modifier, content = content)`；关 → `Box(modifier, content = content)`」，
 * 两条分支各自把 content 包进去，于是换档时 content 是**一对新节点**：
 * 里面任何 `remember`（滚动位置、展开状态、`Animatable`）都会被重置，正在跑的高度动画也会跳过去。
 * 这里改成和 [GlassListCard] 一样的写法 —— 外面一个 Box 定尺寸，玻璃/纯色都用 `matchParentSize()`
 * 垫在底下（不参与测量），content 提到 Box 里当兄弟节点。换档换的只是那张垫底的图。
 *
 * 顺带修掉一个真的看得见的错位：`MochiGlassSurface` 的 `contentAlignment` 默认是
 * [Alignment.Center]，而纯色分支的那个 Box 默认是 `TopStart`。空态卡是 150dp 高、
 * 成绩卡是 92dp 高，里面的内容都比卡矮 —— 关掉玻璃那一瞬间文字会从居中跳到贴顶。
 * 现在两边统一成 Center，和开玻璃时看到的位置一致。
 */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    corner: Dp = 22.dp,
    tint: Color,
    fallback: Color = MochiTheme.colorScheme.surface.copy(alpha = 0.86f),
    style: MochiGlassStyle = MochiGlassStyle.Regular,
    content: @Composable BoxScope.() -> Unit,
) {
    val strength = LocalGlassStrength.current
    val tuning = LocalClearTuning.current
    // 磨砂程度跟全局档位走：清晰档用 Clear（不糊背景），磨砂档用调用方给的 style（默认 Regular 8pt）。
    val effectiveStyle = if (strength >= 2) style else glassStyleFor(strength)
    val material = remember(tint, fallback, effectiveStyle, tuning, strength) {
        if (strength <= 0) {
            null
        } else {
            // adaptive = false：开着一屏几块面板各自每 250ms 做一次 PixelCopy，
            // 一开页面就是十几次截图，正是「切过去卡一下」的来源。
            MochiGlass(
                style = effectiveStyle,
                tint = tint,
                fallback = fallback,
                adaptive = false,
                clearTuning = tuning,
            )
        }
    }
    val shape = remember(corner) { RoundedCornerShape(corner) }

    Box(modifier, contentAlignment = Alignment.Center) {
        // 纯色分支的底色不能用 surface：页面底本身就是 surface 系（壁纸 + 光斑压在它上面），
        // 卡片和它同色就彻底融进背景、看不出边界了（用户反馈「分辨不出来」）。
        //
        // 直接取 Mochi 分组卡的容器色（浅色 = surfaceContainerLowest，深色 = surfaceContainer），
        // 和设置页那些列表卡的实色是同一档 —— 一行行看过去，卡片一律比页面底「白一档」，
        // 不会出现「有的卡浮着、有的卡贴着」。
        if (material != null) {
            MochiGlassSurface(
                modifier = Modifier.matchParentSize(),
                cornerRadius = corner,
                material = material,
            ) {}
        } else {
            val colors = MochiTheme.colorScheme
            Box(
                Modifier
                    .matchParentSize()
                    .clip(shape)
                    .background(MochiDefaults.groupedContainer())
                    .border(0.6.dp, colors.onSurface.copy(alpha = 0.06f), shape),
            )
        }
        content()
    }
}
