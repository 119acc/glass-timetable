package com.glass.timetable.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import com.glass.timetable.ui.theme.LocalGlassFrozen
import com.glass.timetable.ui.theme.LocalGlassStrength
import com.glass.timetable.ui.theme.LocalWallpaperBackdrop
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.MochiGlassSurface
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiTheme

/**
 * 液态玻璃版分组卡片。行高、分隔线、行几何与 MochiListCard 完全一致，
 * 只是把不透明底换成真玻璃——采样根层壁纸 backdrop，边缘有高光和折射。
 *
 * 实现要点：
 * 1. 玻璃用 matchParentSize 垫在底层，不参与测量。让 MochiGlassSurface 当父容器
 *    去测 MochiListCard，会把行内容撑出屏幕、分段控件横跨全屏。
 * 2. backdrop 显式钉到根层壁纸。Mochi 的页面脚手架会插自己的 page source，
 *    切页时玻璃还在采样上一页 → 转场那几百毫秒卡片上会有旧页面的重影。
 * 3. adaptive 关掉。开着它每块玻璃都要每 250ms 做一次 PixelCopy 测亮度，
 *    一页二十多块卡就是每秒上百次截图，这才是切页卡顿的主因。
 * 4. 转场冻结靠「传 null backdrop」走 Mochi 的 uSolidOn 纯色分支：采样管线整个跳过，
 *    马赛克根除。不切应用层 composable 树（那样主页十几块同时拆装 = 卡顿），
 *    只有当前这一块玻璃在库内部从 GlassBody 切成轻量的纯色 Box。
 */
@Composable
fun GlassListCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val strength = LocalGlassStrength.current
    val frozen = LocalGlassFrozen.current
    val colors = MochiTheme.colorScheme
    if (strength <= 0) {
        MochiListCard(modifier, content = content)
        return
    }
    val light = colors.surface.luminance() > 0.5f
    val shape = remember { RoundedCornerShape(GlassCardCorner) }
    val rim = remember(shape) {
        Modifier.drawWithContent {
            drawContent()
            drawOutline(
                outline = shape.createOutline(size, layoutDirection, this),
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.32f), Color.Transparent),
                    endY = size.height * 0.5f,
                ),
                style = Stroke(width = 1.2.dp.toPx()),
            )
        }
    }
    // 材质与配色强相关，缓存起来避免每次重组都新建对象（玻璃内部按材质做缓存键）
    val material = remember(light, strength, colors.surface) {
        MochiGlass(
            style = MochiGlassStyle.Regular,
            // 中性着色：设置页要读字，不能被主题色染花
            tint = if (light) {
                Color.White.copy(alpha = 0.10f + strength * 0.035f)
            } else {
                Color.Black.copy(alpha = 0.09f + strength * 0.035f)
            },
            // 留着一点磨砂底：完全没有 backdrop 时，壁纸很暗/很花会顶到文字
            fallback = colors.surface.copy(alpha = 0.55f),
            adaptive = false,
        )
    }
    // 冻结（仅翻周时）走纯色分支用的材质：fallback 提到接近实底，观感贴原来的磨砂卡。
    // tint 设 null：纯色分支里 AGSL 仍会叠 tint，去掉它颜色最干净。
    val frozenMaterial = remember(colors.surface) {
        MochiGlass(
            style = MochiGlassStyle.Regular,
            tint = null,
            fallback = colors.surface.copy(alpha = 0.94f),
            adaptive = false,
        )
    }
    val pinned = LocalWallpaperBackdrop.current

    Box(modifier.fillMaxWidth()) {
        // 显式传 backdrop 参数（不靠 CompositionLocalProvider）：
        // LocalMochiBackdrop 是 staticCompositionLocalOf，翻转 provides 会让整棵子树重建 = 卡顿。
        // 冻结（翻周）时传 null → 走纯色分支，采样整个跳过；平时传真实壁纸层（转场中也是）。
        MochiGlassSurface(
            modifier = Modifier.matchParentSize().then(rim),
            backdrop = if (frozen) null else (pinned ?: LocalMochiBackdrop.current),
            cornerRadius = GlassCardCorner,
            material = if (frozen) frozenMaterial else material,
        ) {}
        MochiListCard(
            Modifier.fillMaxWidth(),
            colors = MochiListDefaults.colors(container = Color.Transparent),
            content = content,
        )
    }
}

private fun Color.luminance(): Float = 0.299f * red + 0.587f * green + 0.114f * blue

/** 与 MochiListCard 的分组圆角保持一致，避免玻璃比卡片大一圈 */
private val GlassCardCorner = 22.dp
