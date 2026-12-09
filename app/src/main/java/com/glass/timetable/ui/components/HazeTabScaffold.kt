package com.glass.timetable.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.navigation.LocalMochiBottomBarInset

/**
 * 根页的标签页骨架（Haze 版）：底部浮起 [HazeTabBar]，上面是每个标签一页。
 *
 * 和 Mochi 的 `MochiTabScaffold` 相比，这里只保留「切页 + 状态保留」，
 * 换掉的是整套玻璃管线：
 * - 整页内容（不含壁纸）作为**唯一**的 Haze 取样来源，只有一层录制；
 * - 标签栏的玻璃是一次降采样模糊，不再为每一格跑一块折射着色器；
 * - 壁纸 [AnimatedBackground] 放在取样来源**外面**：它本身就是柔和渐变，模不模糊肉眼没差别，
 *   放外面就不会因为壁纸每帧漂移而让取样层反复重录。
 *
 * 每个标签的滚动位置 / 页面状态用 [rememberSaveableStateHolder] 保留，切走再切回还在原处。
 */
@Composable
fun HazeTabScaffold(
    items: ImmutableList<MochiTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (index: Int) -> Unit,
) {
    val haze = rememberHazeState()
    val states = rememberSaveableStateHolder()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val barHeight = 64.dp
    val barVerticalPadding = 10.dp
    val barInset = barHeight + barVerticalPadding * 2

    Box(modifier.fillMaxSize()) {
        // 壁纸由上层（GlassTimetableApp）统一画在取样来源外面：它是柔和渐变，模不模糊肉眼没差别，
        // 放外面就不会因为壁纸每帧漂移而让取样层反复重录
        Box(
            Modifier
                .fillMaxSize()
                .hazeSource(haze),
        ) {
            AnimatedContent(
                targetState = selectedIndex,
                transitionSpec = {
                    // 只有淡入淡出：切页时不去缩放 / 位移整页，避免同时重绘两块满屏内容
                    fadeIn(tween(190)) togetherWith fadeOut(tween(130))
                },
                label = "tabPage",
            ) { index ->
                states.SaveableStateProvider(index) {
                    content(index)
                }
            }
        }

        CompositionLocalProvider(LocalMochiBottomBarInset provides barInset) {
            HazeTabBar(
                items = items,
                selectedIndex = selectedIndex,
                onSelect = onSelect,
                state = haze,
                barHeight = barHeight,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        start = 20.dp,
                        end = 20.dp,
                        bottom = navBottom + barVerticalPadding,
                    ),
            )
        }
    }
}

/** 记住底部标签栏的选中项；和 Mochi 的 `rememberMochiTabScaffoldState` 对齐，便于迁移 */
@Composable
fun rememberHazeTabIndex(initial: Int = 0): MutableIntState =
    rememberSaveable { mutableIntStateOf(initial) }
