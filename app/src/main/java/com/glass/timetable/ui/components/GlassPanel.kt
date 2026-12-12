package com.glass.timetable.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
 * 关闭时画的是同一形状的纯色面板：表面色 + 一道极淡的描边，
 * 保留卡片的边界和体积感，只是不再有模糊、折射和边光。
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
    if (strength <= 0) {
        val shape = remember(corner) { RoundedCornerShape(corner) }
        // 纯色分支的底色不能用 surface：页面底本身就是 surface 系（壁纸 + 光斑压在它上面），
        // 卡片和它同色就彻底融进背景、看不出边界了（用户反馈「分辨不出来」）。
        //
        // 直接取 Mochi 分组卡的容器色（浅色 = surfaceContainerLowest，深色 = surfaceContainer），
        // 和设置页那些列表卡的实色是同一档 —— 一行行看过去，卡片一律比页面底「白一档」，
        // 不会出现「有的卡浮着、有的卡贴着」。
        val container = MochiDefaults.groupedContainer()
        val colors = MochiTheme.colorScheme
        Box(
            modifier
                .clip(shape)
                .background(container)
                .border(0.6.dp, colors.onSurface.copy(alpha = 0.06f), shape),
            content = content,
        )
        return
    }
    val material = remember(tint, fallback, style) {
        // adaptive = false：开着一屏几块面板各自每 250ms 做一次 PixelCopy，
        // 一开页面就是十几次截图，正是「切过去卡一下」的来源。
        MochiGlass(style = style, tint = tint, fallback = fallback, adaptive = false)
    }
    MochiGlassSurface(
        modifier = modifier,
        cornerRadius = corner,
        material = material,
        content = content,
    )
}
