package com.glass.timetable.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 标签页容器：自己写的纯交叉淡入淡出。
 *
 * 不用 Mochi 的 `MochiTabScaffold` 页面转场，原因是它那套「景深」切换对这里太重：
 * 切之前先 `awaitFrameSettle()` 预热新页（2 帧，最多 160ms），再跑 0.42s 的 Page 弹簧，
 * 点一下标签要等近半秒页面才显出来 —— 这正是「页面切换太慢、出来的太慢」的来源。
 * 这两段时序在 Mochi 内部是常量，`MochiTabScaffold` 也没有暴露可调的 spec。
 *
 * 这里做的事：
 * - **交叉淡入 + 一点点「浮上来」**：出去的那页只淡（100ms），进来的那页淡入（200ms）的同时
 *   从 0.97 放大到 1、从下方 6dp 浮到位置（240ms）。同层页面不能用模态那种「从 0.84 缩进来」，
 *   那会读成「进入了下一层」；这里只有 3% 的缩放和 6dp 位移，观感是「内容就地刷新了一版」，
 *   层次没变、但一眼能看出页面换过。缩放和位移都走 graphicsLayer 整层变换，玻璃只画一次。
 * - **访问过的页留在组合里**（不清 state），切回来立刻是原样，不重新组合整页；
 * - 只有「正在过渡」的页才 place：不在场的页不绘制、不接触摸，也不会叠在上面挡住点击；
 * - 过渡一结束就从在场列表里摘掉，之后的每一帧都只有一页在画。
 */
private const val TabFadeInMillis = 200
private const val TabFadeOutMillis = 100
private const val TabEnterMillis = 220

/** 入场时的起始缩放：3% 就够被看见，再大就变成「弹出」了 */
private const val TabEnterFromScale = 0.97f

/** 入场的起始下沉量（dp）：和缩放同一个进度，一起走到 0 */
private val TabEnterRise = 4.dp

/** 入场时的水平起点（dp）：从左边那个标签切过来就从左侧进，反之从右侧进 */
private val TabEnterShift = 16.dp

private class TabLayer(val key: Int, initial: Float = 0f) {
    /** 这一页此刻的显隐（0 = 完全退场，1 = 到位） */
    val vis = Animatable(initial)
    /** 入场进度（0 = 刚切到这一页，1 = 缩放和位移都到位） */
    val enter = Animatable(1f)
    /** 入场时的水平起点（px，正 = 从右边来） */
    var dx by mutableFloatStateOf(0f)
}

@Composable
fun TabPages(
    selected: Int,
    modifier: Modifier = Modifier,
    /** 一共有几页。给了才会做「后台预热」（见下面的 LaunchedEffect） */
    pageCount: Int = 1,
    content: @Composable (Int) -> Unit,
) {
    val holder = rememberSaveableStateHolder()
    // 访问过的所有页：保持组合，切回来时 state（滚动位置、pager 周次）还在
    val layers = remember { mutableStateListOf(TabLayer(selected, 1f)) }
    // 此刻要画 / 要触摸的页，顺序即层级（后面的盖在上面）
    val onStage = remember { mutableStateListOf(selected) }
    val currentSelected by rememberUpdatedState(selected)
    // 入场方向取「上一个标签在左边还是右边」：往右切就从右边进来，往左切就从左边进来
    var prevSelected by remember { mutableIntStateOf(selected) }
    val shiftPx = with(LocalDensity.current) { TabEnterShift.toPx() }

    LaunchedEffect(selected) {
        val existing = layers.firstOrNull { it.key == selected }
        val target = existing ?: TabLayer(selected).also { layers.add(it) }
        val from = prevSelected
        prevSelected = selected
        target.dx = when {
            selected > from -> shiftPx
            selected < from -> -shiftPx
            else -> 0f
        }
        if (selected !in onStage) onStage.add(selected) else {
            onStage.remove(selected)
            onStage.add(selected)
        }
        // 第一页已经是 1f（上面按初始值建的），不用再淡入一次 —— 启动时淡一次看起来像「开得慢」
        if (target.vis.value == 1f && target.vis.targetValue == 1f && onStage.size == 1) return@LaunchedEffect
        // 目标页此刻还看不见（被淡出过），把入场进度按回起点不会闪；
        // 手指连点导致切回一页时它可能还在半透明，那就直接从当前进度接着走，不跳。
        if (target.vis.value < 0.05f) target.enter.snapTo(0f)
        coroutineScope {
            for (key in onStage.toList()) {
                if (key == selected) continue
                val l = layers.firstOrNull { it.key == key } ?: continue
                launch {
                    l.vis.animateTo(0f, tween(TabFadeOutMillis, easing = LinearOutSlowInEasing))
                }
            }
            launch {
                target.vis.animateTo(1f, tween(TabFadeInMillis, easing = FastOutSlowInEasing))
            }
            // 缩放 / 位移比淡入稍长：淡入 200ms 走完时，放大还差一点点才到位，
            // 收尾那一下「落定感」就是靠这段尾巴，同长会显得同时停住、有点板。
            launch {
                target.enter.animateTo(1f, tween(TabEnterMillis, easing = FastOutSlowInEasing))
            }
        }
        // 中途又切走的话不收拾，交给接管的那一次 —— 那时 currentSelected 已经不是 selected
        if (currentSelected == selected) {
            onStage.clear()
            onStage.add(selected)
        }
    }

    // 后台预热：把还没访问过的页**提前组合一次**（不进 onStage，所以只组合 + 排版，不绘制）。
    //
    // 之前第一次点「统计」会卡：那一帧里要同时做三件事 —— 组合整页（标题脚手架、HeroCard、
    // 一堆 GlassListCard、柱状图 Canvas）、排版、再叠上淡入的整屏离屏图层。三件事挤在同一帧，
    // 点下去就是「顿一下才动」。预热把「组合 + 排版」挪到用户还在看课表的空档里，
    // 真的切过去时只剩淡入本身。
    //
    // 节奏：先等 500ms —— 冷启动那一两百毫秒是用户第一眼看到的东西，不能往上加活；
    // 之后每页之间隔 60ms（等于一页一帧），避免三页挤在一帧里又造出一次卡顿。
    LaunchedEffect(pageCount) {
        if (pageCount <= 1) return@LaunchedEffect
        delay(500)
        for (i in 0 until pageCount) {
            if (layers.any { it.key == i }) continue
            if (i == currentSelected) continue
            layers.add(TabLayer(i))
            // 等这一帧走完（组合 → 排版），再排下一页
            withFrameNanos { }
            delay(60)
        }
    }

    Layout(
        modifier = modifier,
        content = {
            layers.forEach { layer ->
                key(layer.key) {
                    // 这里**不再**在切换途中把玻璃冻成实色。
                    //
                    // 以前的写法是「vis/enter 在跑 → LocalGlassFrozen provides true」，本意是省掉
                    // 交叉淡化那 200ms 里两页同时采样的成本。实际代价更大：
                    // 冻结靠的是把 backdrop 传 null，让库内部从 GlassBody 切成一个纯色 Box ——
                    // 一页十几块课程块，切换开始那一帧要同时拆掉十几棵子树、结束那一帧再装回来，
                    // 正好卡在「开始动」和「刚停稳」两个最容易被看见的位置，就是那次明显的顿。
                    // 而且中途整屏块会变成实色再变回玻璃，观感上像闪了一下，「切换效果」也跟着变差。
                    //
                    // 现在玻璃全程都是玻璃：转场只是整层 alpha/缩放，块本身一帧都不用重建。
                    // 采样源是根层壁纸（LocalWallpaperBackdrop），两页同时采样也只是两次贴图读，
                    // 比拆装三十棵子树便宜得多。
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val v = layer.vis.value.coerceIn(0f, 1f)
                                val e = layer.enter.value.coerceIn(0f, 1f)
                                alpha = v
                                // 每帧都赋值：停到 1 的那一帧要把缩放和位移写回原值，
                                // 只在 e<1 时设的话，图层会留着上一帧的 0.999x 不还原
                                val s = TabEnterFromScale + (1f - TabEnterFromScale) * e
                                scaleX = s
                                scaleY = s
                                translationX = (1f - e) * layer.dx
                                translationY = (1f - e) * TabEnterRise.toPx()
                                // alpha < 1 时 Compose 本来就会开离屏层；这里只是把「到位」的那些帧
                                // 明确成 Auto，省掉一层全屏离屏合成
                                if (v < 0.999f || e < 0.999f) compositingStrategy = CompositingStrategy.Offscreen
                            },
                    ) {
                        holder.SaveableStateProvider(layer.key) { content(layer.key) }
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            // 按 onStage 的顺序 place（目标页最后 place，画在最上面）；
            // 不在场的页不 place —— 不绘制、不接收触摸
            for (key in onStage) {
                val i = layers.indexOfFirst { it.key == key }
                if (i >= 0 && i < placeables.size) placeables[i].place(0, 0)
            }
        }
    }
}
