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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import kotlinx.coroutines.coroutineScope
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
 * - **纯 alpha 交叉**（150ms 进 / 100ms 出），没有位移和缩放 —— 挪动会让玻璃卡片采样错位、
 *   边缘露出壁纸，淡入淡出反而最干净，也是 iOS 标签页的观感；
 * - **访问过的页留在组合里**（不清 state），切回来立刻是原样，不重新组合整页；
 * - 只有「正在过渡」的页才 place：不在场的页不绘制、不接触摸，也不会叠在上面挡住点击；
 * - 过渡一结束就从在场列表里摘掉，之后的每一帧都只有一页在画。
 */
private const val TabFadeInMillis = 150
private const val TabFadeOutMillis = 100

private class TabLayer(val key: Int, initial: Float = 0f) {
    /** 这一页此刻的显隐（0 = 完全退场，1 = 到位） */
    val vis = Animatable(initial)
}

@Composable
fun TabPages(
    selected: Int,
    modifier: Modifier = Modifier,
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

    Layout(
        modifier = modifier,
        content = {
            layers.forEach { layer ->
                key(layer.key) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val v = layer.vis.value.coerceIn(0f, 1f)
                                alpha = v
                                // alpha < 1 时 Compose 本来就会开离屏层；这里只是把「到位」的那些帧
                                // 明确成 Auto，省掉一层全屏离屏合成
                                if (v < 0.999f) compositingStrategy = CompositingStrategy.Offscreen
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
