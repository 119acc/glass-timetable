package com.glass.timetable.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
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
 * 和 Mochi 的玻璃标签栏的区别只在「怎么产生模糊」：那边是每个格子一块 AGSL 折射着色器，
 * 这边整条栏只有一次 Haze 模糊，选中块是普通的圆角矩形（纯色 + 动画），
 * 切页时不再有 N 个全分辨率着色器同时跑。
 *
 * 交互保留：点按切换（选中项再点不重复触发）、轻震动反馈、选中块弹簧滑动。
 */
@Composable
fun HazeTabBar(
    items: ImmutableList<MochiTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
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

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(barHeight)
            .shadow(
                elevation = 18.dp,
                shape = shape,
                clip = false,
                ambientColor = shadowTint.copy(alpha = if (dark) 0.55f else 0.14f),
                spotColor = shadowTint.copy(alpha = if (dark) 0.45f else 0.12f),
            ),
    ) {
        val itemWidth = maxWidth / items.size.toFloat()
        val targetOffset = itemWidth * selectedIndex.toFloat()
        val indicatorOffset by animateDpAsState(
            targetValue = targetOffset,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
            label = "tabIndicator",
        )
        HazeGlassPanel(
            state = state,
            shape = shape,
            modifier = Modifier.fillMaxSize(),
            tint = glassTintColor(colors.surface, dark),
            borderColor = glassBorderColor(dark),
            blurRadius = 30.dp,
            specularAlpha = 0.13f,
            inputScale = 0.32f,
        ) {
            // 选中块：半透明主题色，压在玻璃上，和图标一起滑动
            Box(
                Modifier
                    .offset(x = indicatorOffset + 6.dp)
                    .align(Alignment.CenterStart)
                    .size(width = (itemWidth - 12.dp).coerceAtLeast(0.dp), height = barHeight - 12.dp)
                    .clip(RoundedCornerShape((barHeight - 12.dp) / 2))
                    .background(colors.primary.copy(alpha = if (dark) 0.28f else 0.16f)),
            )
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { index, item ->
                    val selected = index == selectedIndex
                    val tint = if (selected) colors.primary else colors.onSurfaceVariant
                    val interaction = remember(index) { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                            ) {
                                if (index != selectedIndex) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(index)
                                }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                            val filled = item.selectedIcon
                            if (selected && filled != null) filled(tint) else item.icon(tint)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = item.label,
                            color = tint,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
