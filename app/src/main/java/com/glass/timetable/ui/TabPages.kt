package com.glass.timetable.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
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
 * - **纯交叉淡入淡出**：出去的那页淡出 120ms，进来的那页淡入 200ms。以前还叠了 3% 缩放、
 *   4dp 上浮、16dp 横移，看着更「有层次」，但那是液态玻璃卡顿的直接来源：玻璃相对壁纸采样源
 *   的位置每帧都在变，Mochi 的刚体运动复用（onGloballyPositioned 里相对位置不变就跳过重录）
 *   只在 `GlassMotion.active` 时生效，而这套自绘标签切换没有走 MochiNavHost，库根本不知道在转场，
 *   于是两页几十块玻璃每帧都重跑取样 → 金字塔 → 面色。改成只动 alpha 后，玻璃的位置一帧不变，
 *   取样结果可以直接留在离屏纹理里，整段切换只有一次图层合成。
 * - **访问过的页留在组合里**（不清 state），切回来立刻是原样，不重新组合整页；
 * - 只有「正在过渡」的页才 place：不在场的页不绘制、不接触摸，也不会叠在上面挡住点击；
 * - 过渡一结束就从在场列表里摘掉，之后的每一帧都只有一页在画。
 */
private const val TabFadeInMillis = 200
/**
 * 旧页退场的时长。
 *
 * 100 试过，交叉点太靠前：旧页已经透明了，新页才淡到一半，中间那几帧只剩一页半透明的画面 ——
 * 如果新页是第一次切过去（首帧要建二十块玻璃的取样层，那一帧本身就慢），这段空白会把那一顿放大。
 * 120 让旧页多盖住一点点，交叉发生在两页都有实体的区间里。
 */
private const val TabFadeOutMillis = 120

/**
 * 当前这一页是不是「用户真的切过来了」。
 *
 * 需要它是因为下面有**后台预热**：启动 500ms 后，没访问过的页会被提前组合一次（只组合 + 排版，
 * 不进 onStage 所以不绘制）。于是页面里所有 `LaunchedEffect(Unit)` 的入场动画都会在预热那一刻
 * 跑完 —— 用户真点过去时，看到的是动画的终态，也就是「这些图一动不动」。
 * 统计页的柱子生长就是这么被吃掉的。
 *
 * 读它的组件应该用 `LaunchedEffect(active)` 驱动，并且 `active` 变 true 时把进度重置再播一遍。
 */
val LocalTabPageActive = compositionLocalOf { true }

private class TabLayer(val key: Int, initial: Float = 0f) {
    /** 这一页此刻的显隐（0 = 完全退场，1 = 到位） */
    val vis = Animatable(initial)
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

    LaunchedEffect(selected) {
        val existing = layers.firstOrNull { it.key == selected }
        val target = existing ?: TabLayer(selected).also { layers.add(it) }
        if (selected !in onStage) onStage.add(selected) else {
            onStage.remove(selected)
            onStage.add(selected)
        }
        // 第一页已经是 1f（上面按初始值建的），不用再淡入一次 —— 启动时淡一次看起来像「开得慢」
        if (target.vis.value == 1f && target.vis.targetValue == 1f && onStage.size == 1) return@LaunchedEffect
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
                            // 只动 alpha，不动位置/缩放：玻璃相对壁纸采样源的位置一帧不变，
                            // Mochi 那套「相对位置没变就不重录」的复用才能命中。
                            // 缩放/横移看着更花，但会让两页所有玻璃每帧重跑取样，液态玻璃下必卡。
                            .graphicsLayer {
                                alpha = layer.vis.value.coerceIn(0f, 1f)
                            },
                    ) {
                        // 告诉页面「你是不是当前这一页」：预热组合出来的页是 false，
                        // 用户真切过来才变 true（见 [LocalTabPageActive]）
                        CompositionLocalProvider(LocalTabPageActive provides (layer.key == selected)) {
                            holder.SaveableStateProvider(layer.key) { content(layer.key) }
                        }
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
