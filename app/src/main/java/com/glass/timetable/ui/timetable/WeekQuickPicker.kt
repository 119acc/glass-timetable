package com.glass.timetable.ui.timetable

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.ui.theme.LocalGlassStrength
import com.glass.timetable.ui.theme.LocalGlassSuspended
import com.glass.timetable.ui.theme.LocalWallpaperBackdrop
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.MochiGlassSurface
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiTheme

/**
 * 长按周胶囊弹出的「快捷跳周」面板。
 *
 * 一学期 20 周，用箭头一周一周点过去要按十几次；长按直接摊开一张周表，
 * 一眼看到整学期、手指按到哪周跳哪周（`scrollToPage`，不做跨页动画 —— 从第 1 周滑到第 18 周
 * 的连续翻页动画要好几秒，反而更慢）。
 *
 * 面板本身是厚液态玻璃，和胶囊、课程块同一套材质：采样钉死的根层壁纸（[LocalWallpaperBackdrop]），
 * 转场/关闭玻璃时退回磨砂实底。
 */
@Composable
fun WeekQuickPicker(
    visible: Boolean,
    shownWeek: Int,
    currentWeek: Int,
    totalWeeks: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MochiTheme.colorScheme
    val suspended = LocalGlassSuspended.current
    val strength = LocalGlassStrength.current
    val pinned = LocalWallpaperBackdrop.current

    val state = remember { MutableTransitionState(false) }
    state.targetState = visible
    if (!state.currentState && !state.targetState) return

    val scrim = if (colors.isDark) Color.Black.copy(alpha = 0.40f) else Color.Black.copy(alpha = 0.12f)
    val material = remember(colors.primary) {
        MochiGlass(
            style = MochiGlassStyle.Thick,
            tint = colors.primary.copy(alpha = 0.12f),
            adaptive = false,
            fallback = colors.surface.copy(alpha = 0.94f),
        )
    }

    Box(Modifier.fillMaxSize()) {
        // 压暗一点底，让面板浮起来；点空白处关掉
        AnimatedVisibility(
            visibleState = state,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(120)),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(scrim)
                    .clickable(onClick = onDismiss),
            )
        }

        AnimatedVisibility(
            visibleState = state,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn(tween(120)) + scaleIn(
                initialScale = 0.90f,
                animationSpec = spring(dampingRatio = 0.62f, stiffness = 620f),
            ),
            exit = fadeOut(tween(110)) + scaleOut(targetScale = 0.94f, animationSpec = tween(110)),
        ) {
            Box(
                Modifier
                    // 5 列 × 48dp + 4 道 8dp 间隙 + 左右各 16dp 内边距 = 304dp，
                    // 面板宽度必须够，否则第 5 列会被裁掉半格
                    .width(304.dp)
                    .heightIn(max = 460.dp)
                    .clip(RoundedCornerShape(26.dp)),
            ) {
                if (strength > 0 && !suspended) {
                    CompositionLocalProvider(
                        LocalMochiBackdrop provides (pinned ?: LocalMochiBackdrop.current),
                    ) {
                        // matchParentSize 而不是 fillMaxSize：面板高度要跟着网格走，
                        // fillMaxSize 会撑到 heightIn 的上限，底下留一大块空白
                        MochiGlassSurface(
                            modifier = Modifier.matchParentSize(),
                            cornerRadius = 26.dp,
                            material = material,
                        ) {}
                    }
                } else {
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(colors.surface.copy(alpha = 0.96f)),
                    )
                }

                Column(Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "跳到指定周",
                            Modifier.weight(1f),
                            color = colors.onSurface,
                            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        )
                        Text(
                            "共 $totalWeeks 周",
                            color = colors.onSurfaceVariant,
                            style = TextStyle(fontSize = 11.sp),
                        )
                    }
                    Box(
                        Modifier
                            .padding(top = 8.dp)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.onSurface.copy(alpha = 0.08f)),
                    )
                    Column(
                        Modifier
                            .padding(top = 12.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        (1..totalWeeks).chunked(5).forEach { rowWeeks ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                rowWeeks.forEach { w ->
                                    WeekChip(
                                        week = w,
                                        selected = w == shownWeek,
                                        isNow = w == currentWeek,
                                        onClick = { onPick(w) },
                                    )
                                }
                                // 最后一行不满 5 个时补空位，保持格子对齐
                                repeat(5 - rowWeeks.size) { Box(Modifier.size(48.dp)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekChip(week: Int, selected: Boolean, isNow: Boolean, onClick: () -> Unit) {
    val colors = MochiTheme.colorScheme
    Box(
        Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(if (selected) colors.primary else colors.onSurface.copy(alpha = 0.07f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "$week",
            color = when {
                selected -> colors.background
                isNow -> colors.primary
                else -> colors.onSurface
            },
            style = TextStyle(
                fontSize = 14.sp,
                fontWeight = if (selected || isNow) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
            ),
        )
        // 本周那一格右上角点一颗小圆点：选中态是实色块，本周是「今天所在的周」，两者可能不同
        if (isNow && !selected) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 7.dp, end = 7.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(colors.primary),
            )
        }
    }
}
