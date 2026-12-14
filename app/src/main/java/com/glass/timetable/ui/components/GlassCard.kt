package com.glass.timetable.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.glass.timetable.ui.theme.LocalClearTuning
import com.glass.timetable.ui.theme.glassStyleFor
import com.glass.timetable.ui.theme.LocalGlassStrength
import com.glass.timetable.ui.theme.LocalWallpaperBackdrop
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.MochiBackdrop
import ui.feice.mochi.effect.glass.MochiGlassSurface
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListSectionFooter
import ui.feice.mochi.list.MochiListSectionHeader
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiTheme

/**
 * 液态玻璃版分组卡片。行高、分隔线、行几何与 MochiListCard 完全一致，
 * 只是把不透明底换成真玻璃 —— 采样根层壁纸 backdrop，边缘有高光和折射。
 *
 * 实现要点：
 * 1. 玻璃用 matchParentSize 垫在底层，不参与测量。让 MochiGlassSurface 当父容器
 *    去测 MochiListCard，会把行内容撑出屏幕、分段控件横跨全屏。
 * 2. backdrop 显式钉到根层壁纸。Mochi 的页面脚手架会插自己的 page source，
 *    切页时玻璃还在采样上一页 → 转场那几百毫秒卡片上会有旧页面的重影。
 * 3. adaptive 关掉。开着它每块玻璃都要每 250ms 做一次 PixelCopy 测亮度，
 *    一页二十多块卡就是每秒上百次截图，这才是切页卡顿的主因。
 * 4. **关档（strength = 0）也走同一条分支**，只是 [GlassPane] 里直接返回不画玻璃。
 *    卡片本身因此不会在换档时被拆掉重建 —— MochiListCard 的高度动画对「刚出生」的节点
 *    是直接跳到目标值的（防抖），一旦重建，清晰 ↔ 关 那一档就只剩生硬的跳变了。
 *
 * 分组要配 [GlassSection]（它不带卡），别用 `MochiListSection { GlassListCard { … } }`。
 */
@Composable
fun GlassListCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val strength = LocalGlassStrength.current
    val tuning = LocalClearTuning.current
    val colors = MochiTheme.colorScheme
    val light = colors.surface.luminance() > 0.5f
    val shape = remember { RoundedCornerShape(GlassCardCorner) }
    val rim = remember(shape) {
        Modifier.drawWithCache {
            val brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.32f), Color.Transparent),
                endY = size.height * 0.5f,
            )
            val outline = shape.createOutline(size, layoutDirection, this)
            val stroke = Stroke(width = 1.2.dp.toPx())
            onDrawWithContent {
                drawContent()
                drawOutline(outline, brush, style = stroke)
            }
        }
    }
    // 材质与配色强相关，缓存起来避免每次重组都新建对象（玻璃内部按材质做缓存键）
    // 色膜：清晰档要极淡（0.07），浓了会盖住背景；磨砂档 0.16，给糊掉的背景一点中性底。
    val filmAlpha = if (strength <= 1) 0.07f else 0.16f
    val material = remember(light, strength, colors.surface, tuning) {
        if (strength <= 0) {
            null
        } else {
            MochiGlass(
                style = glassStyleFor(strength),
                clearTuning = tuning,
                // 中性着色：设置页要读字，不能被主题色染花
                tint = if (light) {
                    Color.White.copy(alpha = filmAlpha)
                } else {
                    Color.Black.copy(alpha = filmAlpha)
                },
                // 留着一点磨砂底：完全没有 backdrop 时，壁纸很暗/很花会顶到文字
                fallback = colors.surface.copy(alpha = 0.55f),
                adaptive = false,
            )
        }
    }
    val pinned = LocalWallpaperBackdrop.current

    Box(modifier.fillMaxWidth()) {
        // 关档也走这条分支，只是 GlassPane 内部直接返回：卡片本身（连同它的高度收起动画）
        // 不会因为换档被拆掉重建。以前这里写成 `if (strength <= 0) { MochiListCard(…); return }`，
        // 清晰 ↔ 关 时卡片是一对新节点，`mochiAnimateHeight` 对刚出生的节点不做动画 → 高度直接跳过去。
        GlassPane(
            material = material,
            backdrop = pinned ?: LocalMochiBackdrop.current,
            modifier = Modifier.matchParentSize().then(rim),
        )
        // 宽度只由外层 Box 决定一次。MochiListCard 内部的 ListCardImpl 已经 fillMaxWidth，
        // 这里再叠一个 `Modifier.fillMaxWidth()` 是两处各自决定宽度：调用方一旦传了限宽的
        // modifier（width / widthIn / wrapContentWidth），两层就可能算出不同宽度 —— 玻璃按 Box
        // 的尺寸铺满，卡片按约束铺满，边缘错开一条缝。传 `Modifier` 让宽度只有一个来源。
        MochiListCard(
            Modifier,
            colors = if (material == null) {
                MochiListDefaults.colors()
            } else {
                MochiListDefaults.colors(container = Color.Transparent)
            },
            content = content,
        )
    }
}

/**
 * 玻璃本体；[material] 为 null（关档）时什么都不画。
 * 单独拆出来是为了让调用点恒在 —— 关档时这个组合项返回空，下面的 [MochiListCard] 位置不变。
 */
@Composable
private fun GlassPane(
    material: MochiGlass?,
    backdrop: MochiBackdrop?,
    modifier: Modifier,
) {
    if (material == null) return
    // 显式传 backdrop 参数（不靠 CompositionLocalProvider）：
    // LocalMochiBackdrop 是 staticCompositionLocalOf，翻转 provides 会让整棵子树重建 = 卡顿。
    // 钉死根层壁纸：切页时玻璃还在采样上一页的内容 —— 那正是「卡片上一块糊一块清」的来源。
    MochiGlassSurface(
        modifier = modifier,
        backdrop = backdrop,
        cornerRadius = GlassCardCorner,
        material = material,
    ) {}
}

private fun Color.luminance(): Float = 0.299f * red + 0.587f * green + 0.114f * blue

/**
 * 分组的排版壳：小标题 + 内容 + 说明文字，**自己不带卡片**。
 * 里面放 [GlassListCard]（或任意一张卡），这样「一个分组 = 一张卡」。
 *
 * 不要用 `MochiListSection { GlassListCard { … } }`：`MochiListSection` 自带一张 `MochiListCard`，
 * 于是每个分组都是「白卡里再套一张玻璃卡」，两张卡各有各的高度动画。关档时两张都是白的，
 * 看不出问题；一开玻璃，玻璃只盖住里面那张，外面那张只要比它高一点（换档那一帧有行被增删就够了），
 * 底下就露出一条纯白 —— 看着像玻璃没收回去，实际是外面那张白卡的底。
 */
@Composable
fun GlassSection(
    header: String? = null,
    footer: String? = null,
    content: @Composable () -> Unit,
) {
    // 标题 / 说明的文字色和 MochiListSection 完全一致（它也用的是 colors.secondary），
    // 换掉外层容器不该让这两行的颜色跟着变。
    val colors = MochiListDefaults.colors()
    Column(Modifier.fillMaxWidth()) {
        if (header != null) MochiListSectionHeader(header, color = colors.secondary)
        content()
        if (footer != null) MochiListSectionFooter(footer, color = colors.secondary)
    }
}

/** 与 MochiListCard 的分组圆角保持一致，避免玻璃比卡片大一圈 */
private val GlassCardCorner = 22.dp
