package com.glass.timetable.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.glass.timetable.ui.theme.LocalGlassStrength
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
 * 实现要点：玻璃用 matchParentSize 垫在底层，不参与测量。
 * 不能让 MochiGlassSurface 当父容器去测 MochiListCard，
 * 那样卡片的宽度约束会变（实测会导致行内容撑出屏幕、分段控件横跨全屏）。
 */
@Composable
fun GlassListCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val strength = LocalGlassStrength.current
    val colors = MochiTheme.colorScheme
    if (strength <= 0) {
        MochiListCard(modifier, content = content)
        return
    }
    val light = colors.surface.luminance() > 0.5f
    val shape = RoundedCornerShape(GlassCardCorner)
    Box(modifier.fillMaxWidth()) {
        MochiGlassSurface(
            modifier = Modifier
                .matchParentSize()
                // 与课程块同一套「边缘折射亮线」，保证全局玻璃是同一个语言
                .drawWithContent {
                    drawContent()
                    drawOutline(
                        outline = shape.createOutline(size, layoutDirection, this),
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.32f), Color.Transparent),
                            endY = size.height * 0.5f,
                        ),
                        style = Stroke(width = 1.2.dp.toPx()),
                    )
                },
            cornerRadius = GlassCardCorner,
            material = MochiGlass(
                style = MochiGlassStyle.Regular,
                // 中性着色：设置页要读字，不能被主题色染花
                tint = if (light) {
                    Color.White.copy(alpha = 0.09f + strength * 0.035f)
                } else {
                    Color.Black.copy(alpha = 0.08f + strength * 0.035f)
                },
                // 留着一点磨砂底：完全没有 fallback 时，壁纸很暗/很花会顶到文字
                fallback = colors.surface.copy(alpha = 0.55f),
                adaptive = true,
            ),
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
