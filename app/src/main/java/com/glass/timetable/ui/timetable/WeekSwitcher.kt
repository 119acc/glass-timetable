package com.glass.timetable.ui.timetable

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.MochiGlassSurface
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiTheme
import com.glass.timetable.ui.theme.LocalClearTuning
import com.glass.timetable.ui.theme.LocalGlassStrength
import com.glass.timetable.ui.theme.glassStyleFor
import com.glass.timetable.ui.theme.LocalWallpaperBackdrop
import kotlin.math.abs
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * 周切换胶囊。
 *
 * 液态感来自三处，都不是贴图/模糊，成本很低：
 * 1. **按压挤压**：手指按在胶囊上时横向压扁 3.5%、纵向鼓 5%，松手用低阻尼弹簧弹回——
 *    像戳了一下装着液体的袋子；
 * 2. **液滴拉伸**：中间那条主题色高光跟着左右滑动/箭头切换一起拉伸（宽度随周间偏移量变大），
 *    停下来时收回成一颗圆角胶囊；
 * 3. **数字跟手位移**：周数文字按 pager 的偏移量平移 + 淡出，翻页时数字是被「带」过去的，
 *    而不是原地跳变。
 *
 * 玻璃本身走厚玻璃 + 钉死根层壁纸采样（[LocalWallpaperBackdrop]）：采样源是固定的壁纸层，
 * 转场时页面怎么平移都不会拖出糊影，所以不需要在转场期间退回实底 —— 那会让胶囊白闪一下。
 */
@Composable
fun WeekSwitcher(
    shownWeek: Int,
    currentWeek: Int,
    totalWeeks: Int,
    offsetFraction: () -> Float,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onLongPress: () -> Unit,
) {
    val colors = MochiTheme.colorScheme
    val strength = LocalGlassStrength.current
    val pinned = LocalWallpaperBackdrop.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val mochiHaptics = rememberMochiHaptics()
    // 已经到第一周 / 最后一周时，箭头不是「点了没反应」——胶囊朝撞的那个方向顶一下再弹回来，
    // 配合一下 threshold 震动，等于告诉用户「这里到底了，不是没点上」
    val nudge = remember { Animatable(0f) }

    // 按在胶囊上（包括按在箭头上）时整体被「捏」一下
    var pressed by remember { mutableStateOf(false) }
    val squash by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.40f, stiffness = 1400f),
        label = "weekSquash",
    )

    val tuning = LocalClearTuning.current
    // keys 里必须有 colors.surface：fallback 取的就是它，而深色 / 浅色切换时
    // primary 和 surface 是**一起**变的 —— 只记 primary 的话这条分支照样会重建，
    // 记 surface 是为了让「只有 surface 变」的那种情况（换主题色时 surface 不变、
    // 但深浅一翻就变）也不会留下一个浅色 fallback 的胶囊。
    val material = remember(colors.primary, colors.surface, strength, tuning) {
        MochiGlass(
            // 磨砂档里这颗胶囊要比卡片更实一点，压在课表格子上才看得清；
            // 清晰档就跟着走 Clear，否则中间飘一块磨砂会跟整页割裂。
            style = if (strength >= 2) MochiGlassStyle.Thick else glassStyleFor(strength),
            tint = colors.primary.copy(alpha = if (strength >= 2) 0.10f else 0.06f),
            clearTuning = tuning,
            adaptive = false,
            fallback = colors.surface.copy(alpha = 0.72f),
        )
    }

    Box(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .graphicsLayer {
                    val stretch = abs(offsetFraction()).coerceIn(0f, 1f)
                    // 边界回弹：整颗胶囊（连同玻璃）横向顶一下。nudge 存的是 dp，图层要 px
                    translationX = nudge.value.dp.toPx()
                    // 捏：横向收、纵向鼓；滑动时反过来，像被往两侧拉长
                    scaleX = 1f - 0.035f * squash + 0.030f * stretch
                    scaleY = 1f + 0.055f * squash - 0.020f * stretch
                }
                .width(172.dp)
                .height(46.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        pressed = true
                        // 按住不放（超过系统的长按阈值）→ 弹快捷跳周面板；
                        // 中途滑走/抬起都算取消，所以只在「真的等超时」时才触发。
                        var cancelled = false
                        val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            val change = waitForUpOrCancellation()
                            if (change == null) cancelled = true
                            change
                        }
                        if (up == null && !cancelled) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPress()
                            waitForUpOrCancellation()
                        }
                        pressed = false
                    }
                },
        ) {
            if (strength > 0) {
                // 显式传 backdrop（钉死根层壁纸）：采样源不跟着页面容器走，翻周/转场都不会采到旧内容。
                // 不用 CompositionLocalProvider（static local 翻转会重建整棵子树 = 卡顿）。
                MochiGlassSurface(
                    modifier = Modifier.fillMaxSize(),
                    backdrop = pinned ?: LocalMochiBackdrop.current,
                    cornerRadius = 23.dp,
                    material = material,
                ) {}
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(23.dp))
                        .background(colors.surface.copy(alpha = 0.92f)),
                )
            }

            // 液滴：中间那团主题色高光。滑动时横向拉伸并跟着偏移，停住时收回成一颗胶囊。
            Canvas(Modifier.fillMaxSize()) {
                val offset = offsetFraction().coerceIn(-1f, 1f)
                val pull = abs(offset)
                val h = size.height * (0.62f - 0.10f * pull)
                val baseW = size.width * 0.44f
                val w = baseW * (1f + 0.55f * pull)
                // 液滴跟着翻页方向滑一点点，像被页面「拽」着走
                val cx = size.width / 2f + offset * size.width * 0.12f
                val left = (cx - w / 2f).coerceIn(2f, size.width - 2f)
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            colors.primary.copy(alpha = 0f),
                            colors.primary.copy(alpha = (0.22f + 0.10f * pull) * (if (colors.isDark) 1.15f else 1f)),
                            colors.primary.copy(alpha = 0f),
                        ),
                        startX = left,
                        endX = left + w,
                    ),
                    topLeft = Offset(left, (size.height - h) / 2f),
                    size = Size(w.coerceAtMost(size.width - 4f), h),
                    cornerRadius = CornerRadius(h / 2f),
                )
                // 顶部一道极细的折射亮线，玻璃感更实
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0f)),
                    ),
                    topLeft = Offset(size.width * 0.18f, 1.5f),
                    size = Size(size.width * 0.64f, 1f),
                    cornerRadius = CornerRadius(0.5f),
                )
            }

            Row(
                Modifier.fillMaxSize().padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MochiIconButton(
                    onClick = {
                        if (shownWeek <= 1) {
                            mochiHaptics.threshold()
                            scope.launch {
                                nudge.snapTo(BoundaryNudgeDp)
                                nudge.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = 700f))
                            }
                        } else {
                            onPrev()
                        }
                    },
                    style = MochiButtonStyle.Text,
                    size = 40.dp,
                ) {
                    MochiIonicon("chevron-back", tint = colors.primary)
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        "第 $shownWeek 周",
                        Modifier
                            .widthIn(min = 68.dp)
                            // 只读层属性，不在组合期读 pager 偏移 → 滑动时不重组，只更新这一层
                            .graphicsLayer {
                                offsetFraction().let { o ->
                                    translationX = o * 30f
                                    alpha = 1f - abs(o).coerceIn(0f, 1f) * 0.45f
                                }
                            },
                        color = colors.onSurface,
                        style = TextStyle(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        ),
                    )
                }
                MochiIconButton(
                    onClick = {
                        if (shownWeek >= totalWeeks) {
                            mochiHaptics.threshold()
                            scope.launch {
                                nudge.snapTo(-BoundaryNudgeDp)
                                nudge.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = 700f))
                            }
                        } else {
                            onNext()
                        }
                    },
                    style = MochiButtonStyle.Text,
                    size = 40.dp,
                ) {
                    MochiIonicon("chevron-forward", tint = colors.primary)
                }
            }
        }

        // 「本周」只在翻到别的周时出现，从右侧滑进来、消失时滑回去
        AnimatedVisibility(
            visible = shownWeek != currentWeek,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = fadeIn(animationSpec = tween(160)) +
                slideInHorizontally(animationSpec = spring(dampingRatio = 0.6f, stiffness = 700f)) { it / 2 },
            exit = fadeOut(animationSpec = tween(120)) +
                slideOutHorizontally(animationSpec = tween(140)) { it / 2 },
        ) {
            MochiButton(onClick = onToday, style = MochiButtonStyle.Text) {
                Text("本周", color = colors.primary)
            }
        }
    }
}

/**
 * 撞到第一周 / 最后一周时胶囊顶出去的距离（dp）。
 *
 * 再大就成了「滑动」而不是「撞了一下」；低阻尼弹簧弹回来才有橡皮筋那种手感。
 * 只动这一颗小胶囊，采样层是钉死的壁纸，200ms 的重录代价可以忽略。
 */
private const val BoundaryNudgeDp = 7f
