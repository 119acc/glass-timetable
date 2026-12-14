package com.glass.timetable.ui.timetable

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.ui.theme.LocalGlassStrength
import com.glass.timetable.ui.theme.LocalWallpaperBackdrop
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.MochiGlassSurface
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiTheme
import kotlinx.coroutines.launch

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
    val strength = LocalGlassStrength.current
    val pinned = LocalWallpaperBackdrop.current

    val scrim = if (colors.isDark) Color.Black.copy(alpha = 0.40f) else Color.Black.copy(alpha = 0.12f)
    // 这颗材质**刻意不跟清晰档走**，固定磨砂厚玻璃 —— 和 [WeekSwitcher] 那颗小胶囊的规矩不一样：
    // 那颗浮在网格上只有 44dp，一整页通透时它却磨砂会很割裂；这个面板是 304x460、背后压着
    // 满屏彩色课程块，真换成 Clear（不模糊）之后字会直接压在色块上，读不清。模态面板需要一层「底」。
    //
    // keys 里带上 colors.surface：fallback 用的就是它，深浅色一翻必须换一份新实例，
    // 否则下一个「没有采样源」的瞬间会闪出上一套配色的底。
    val material = remember(colors.primary, colors.surface) {
        MochiGlass(
            style = MochiGlassStyle.Thick,
            tint = colors.primary.copy(alpha = 0.12f),
            adaptive = false,
            fallback = colors.surface.copy(alpha = 0.94f),
        )
    }

    // 显隐完全手写，不用 AnimatedVisibility。两个理由：
    //
    // 1) **布局必须恒定**。AnimatedVisibility 在退出结束时把内容 dispose，那个 fillMaxSize 的
    //    盒子随之消失 —— 页面正文要重排一次。玻璃正容易在这种「整页重绘」的那一帧闪
    //    （离屏取样层刚好被重建）。这里让盒子常驻、只把 alpha 归零：从打开到关闭，
    //    课表页的布局一帧都不变，也就不存在那一帧。
    // 2) **遮罩收得比面板慢**（200 vs 110）。面板先缩没，剩下那一点暗色再慢慢退干净 ——
    //    中间不存在「遮罩已经没了、页面还没恢复」的空档，观感是均匀变亮。
    //
    // 两条进度各自 animateTo，谁也不写谁的状态（之前两颗 AnimatedVisibility 共用一个
    // MutableTransitionState，先结束的那条会把另一条的淡出砍在半路）。
    val scrimA = remember { Animatable(if (visible) 1f else 0f) }
    val panelA = remember { Animatable(if (visible) 1f else 0f) }
    // 遮罩自己的 interaction source：不走 ripple（原因见下面那圈遮罩的注释），
    // 但 clickable 要一个稳定的 source，不能每次重组新建。
    val scrimInteraction = remember { MutableInteractionSource() }
    // 面板本身**关到底就要整块卸掉**，不能只把 alpha 归零。
    //
    // alpha 只影响绘制，命中测试照走：这块面板里有一个 verticalScroll 包着整片周表，
    // 只要它还挂在树上，那 304 x（最高 460）的矩形就是一块**隐形挡板** —— 手指点在中间几行，
    // 事件被面板收走（还没到课程块就被 scroll 抢了），课块、空格怎么点都没反应。
    // 这就是「课程表页面点击全失效」的真因：一次长按唤出过面板，之后就一直是这个样子。
    // （遮罩不受影响：它没有 pointerInput，alpha=0 时是真穿透，可以常驻保布局。）
    //
    // 布局仍然是不抖的：常驻的是 fillMaxSize 那圈遮罩，面板是 wrap content 的浮块，
    // 它出现/消失不会让课表正文重排。
    var panelMounted by remember { mutableStateOf(visible) }
    LaunchedEffect(visible) {
        if (visible) {
            panelMounted = true
            launch { scrimA.animateTo(1f, tween(150)) }
            panelA.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 620f))
        } else {
            // 先缩完再卸：110ms 里面板还在，需要它把淡出画完
            launch {
                panelA.animateTo(0f, tween(110))
                panelMounted = false
            }
            scrimA.animateTo(0f, tween(200))
        }
    }

    Box(Modifier.fillMaxSize()) {
        // 压暗一点底，让面板浮起来；点空白处关掉。
        // alpha 归零之后这块也还在（不绘制、不拦截触摸），布局因此不抖。
        //
        // **indication = null**：这圈遮罩不能有水波纹。
        // clickable 默认吃 M3 的 ripple，颜色取 LocalContentColor —— 浅色模式下那是近黑，
        // 叠在 12% 的黑遮罩上就是一个明显的暗斑，正好在手指按下去的位置往外扩。
        // 用户看到的「关的瞬间暗一下」就是它：点哪暗哪，同时遮罩开始淡出，两者一起消失。
        // 遮罩本身就是反馈（页面被压暗了），不需要再补一层涟漪。
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = scrimA.value }
                .background(scrim)
                .then(
                    if (visible) {
                        Modifier.clickable(
                            interactionSource = scrimInteraction,
                            indication = null,
                            onClick = onDismiss,
                        )
                    } else {
                        Modifier
                    },
                ),
        )

        if (panelMounted) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    // 缩放挂在图层上：玻璃一帧都不用重画。graphicsLayer 放在 clip 前面（外层），
                    // 先把面板裁成圆角再整体缩放，圆角才跟着一起动。
                    .graphicsLayer {
                        alpha = panelA.value
                        scaleX = 0.90f + 0.10f * panelA.value
                        scaleY = 0.90f + 0.10f * panelA.value
                    }
                    .width(304.dp)
                    .heightIn(max = 460.dp)
                    .clip(RoundedCornerShape(26.dp)),
            ) {
                if (strength > 0) {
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
