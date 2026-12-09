package com.glass.timetable.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.theme.MochiTheme

/**
 * Haze 版本的浮起标签栏：一块降采样模糊的玻璃胶囊 + 会滑动的选中块。
 *
 * 三种状态：
 * - 常态：整条胶囊，选中块跟着 [indicatorPosition] 连续滑动（左右滑页时也跟手走）；
 * - 收起（[collapseProgress] 0→1）：整条收成只显示当前图标的小圆，点一下展开；
 * - 点已选中的那一格：触发 [onReselect]（回到顶部），不重复切页。
 *
 * 和 Mochi 的玻璃标签栏的区别只在「怎么产生模糊」：那边是每个格子一块 AGSL 折射着色器，
 * 这边整条栏只有一次 Haze 模糊，选中块是普通的圆角矩形（纯色 + 动画）。
 */
@Composable
fun HazeTabBar(
    items: ImmutableList<MochiTabItem>,
    selectedIndex: Int,
    indicatorPosition: Float,
    collapseProgress: Float,
    onSelect: (Int) -> Unit,
    onReselect: (Int) -> Unit,
    onExpand: () -> Unit,
    state: HazeState,
    modifier: Modifier = Modifier,
    barHeight: Dp = 64.dp,
) {
    if (items.isEmpty()) return
    val colors = MochiTheme.colorScheme
    val dark = colors.isDark
    val shape = RoundedCornerShape(barHeight / 2)
    val haptics = LocalHapticFeedback.current
    val shadowTint = Color(0xFF1B1B22)

    BoxWithConstraints(modifier.fillMaxWidth().height(barHeight)) {
        val fullWidth = maxWidth
        val itemWidth = fullWidth / items.size.toFloat()
        // 收起时整条收成一个圆（宽 = 高），仍然居中在原来的位置上
        val currentWidth = fullWidth + (barHeight - fullWidth) * collapseProgress
        val current = items[selectedIndex.coerceIn(0, items.lastIndex)]

        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .width(currentWidth)
                .height(barHeight)
                .shadow(
                    elevation = 18.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = shadowTint.copy(alpha = if (dark) 0.55f else 0.14f),
                    spotColor = shadowTint.copy(alpha = if (dark) 0.45f else 0.12f),
                ),
        ) {
            HazeGlassPanel(
                state = state,
                shape = shape,
                modifier = Modifier.matchParentSize(),
                tint = glassTintColor(colors.surface, dark),
                borderColor = glassBorderColor(dark),
                blurRadius = 26.dp,
                specularAlpha = 0.13f,
            ) {
                // 展开态：永远按整条栏的宽度排版，收窄时被面板裁掉，文字不会重排
                Box(
                    Modifier
                        .requiredWidth(fullWidth)
                        .fillMaxHeight()
                        .graphicsLayer { alpha = 1f - collapseProgress },
                ) {
                    Box(
                        Modifier
                            .offset(x = itemWidth * indicatorPosition + 6.dp)
                            .align(Alignment.CenterStart)
                            .size(
                                width = (itemWidth - 12.dp).coerceAtLeast(0.dp),
                                height = barHeight - 12.dp,
                            )
                            .clip(RoundedCornerShape((barHeight - 12.dp) / 2))
                            .background(colors.primary.copy(alpha = if (dark) 0.28f else 0.16f)),
                    )
                    Row(Modifier.fillMaxWidth().fillMaxHeight()) {
                        items.forEachIndexed { index, item ->
                            val isSelected = index == selectedIndex
                            val tint = if (isSelected) colors.primary else colors.onSurfaceVariant
                            val interaction = remember(index) { MutableInteractionSource() }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable(interactionSource = interaction, indication = null) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (isSelected) onReselect(index) else onSelect(index)
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                                    val filled = item.selectedIcon
                                    if (isSelected && filled != null) filled(tint) else item.icon(tint)
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = item.label,
                                    color = tint,
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                // 收起态：只剩当前图标的小圆，盖在最上层，点一下展开
                if (collapseProgress > 0.02f) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .graphicsLayer { alpha = collapseProgress }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onExpand()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                            val filled = current.selectedIcon
                            if (filled != null) filled(colors.primary) else current.icon(colors.primary)
                        }
                    }
                }
            }
        }
    }
}
