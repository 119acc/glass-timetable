package com.glass.timetable.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.glass.timetable.ui.LocalTabPageActive
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.Text
import java.util.Locale

/**
 * 会滚的数字。
 *
 * 库里 `MochiListRow` 的 value 已经有「模糊替换」的规范（内容变化不瞬切），但那只管行尾的小字。
 * 主卡那种 40sp 的大字是裸 [Text]，值一变就整块跳过去，看着像「换了一张卡」而不是「这个数变了」。
 *
 * 两条时间线，和统计页柱子保持同一套节奏：
 * - **回到这一页**：从 0 滚到目标值（[durationMs]）。必须跟 [LocalTabPageActive] 走 ——
 *   TabPages 会在启动后后台预热没访问过的页（只组合不绘制），`LaunchedEffect(Unit)` 版本会在预热
 *   那一刻就把动画跑完，用户真点过来只能看到终态。
 * - **停在这一页时数据变了**（切周、勾了作业再回来）：从当前显示值过渡到新值，不回 0。
 *
 * 只让这一个 [Text] 重组，不牵动外层卡片。
 */
@Composable
fun AnimatedNumber(
    value: Float,
    modifier: Modifier = Modifier,
    decimals: Int = 0,
    style: TextStyle = TextStyle.Default,
    color: Color = Color.Unspecified,
    durationMs: Int = NumberRollMs,
    suffix: String = "",
) {
    val active = LocalTabPageActive.current
    // 用 Animatable 而不是 animateFloatAsState：重播时要能**瞬间**归零。
    // animateFloatAsState 只有「过渡到新目标值」，先写 0 再写目标值的话，
    // 会先真的往回数一小段再掉头往上数 —— 看着像卡了一下。
    val shown = remember { Animatable(0f) }
    var lastValue by remember { mutableFloatStateOf(value) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        shown.snapTo(0f)
        // 等页面淡入基本到位再开始数：标签页是 200ms 交叉淡化，数字要是在这 200ms 里
        // 已经数完了，用户看到的就是「一进来就是这个数」——和没做动画一样。
        delay(RollStartDelayMs)
        shown.animateTo(value, tween(durationMs, easing = FastOutSlowInEasing))
        lastValue = value
    }
    LaunchedEffect(value) {
        // 不在这一页时数据变化不播动画；回到页面时由上面那条从 0 重播
        if (!active || value == lastValue) return@LaunchedEffect
        lastValue = value
        shown.animateTo(value, tween(durationMs, easing = FastOutSlowInEasing))
    }
    Text(
        text = formatNumber(shown.value, decimals) + suffix,
        modifier = modifier,
        color = color,
        style = style,
    )
}

/**
 * 数字滚动的时长。
 *
 * 620 试过一版，用户反馈「切到统计页就已经数到了」——那 620ms 里前 200ms 还在标签页交叉淡化，
 * 真正被看见的只有最后 400ms，大字一眼就从 12 跳到 24。
 * 900 之后每一档都看得见，配合 [RollStartDelayMs] 等于「页面到了 → 才开始数」。
 */
private const val NumberRollMs = 900

/** 页面淡入（TabPages 的 200ms）走完再起步，数字不在看不见的那段里数完 */
private const val RollStartDelayMs = 180L

private fun formatNumber(v: Float, decimals: Int): String =
    if (decimals <= 0) v.toInt().toString() else String.format(Locale.US, "%.${decimals}f", v)
