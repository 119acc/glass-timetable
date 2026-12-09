package com.glass.timetable.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.rememberMochiTabBarScrollBehavior
import ui.feice.mochi.navigation.LocalMochiBottomBarInset
import kotlin.math.abs

/**
 * 根页的标签页骨架（Haze 版）：底部浮起 [HazeTabBar]，上面是每个标签一页（`HorizontalPager`，可左右滑切页）。
 *
 * 换掉的是整套玻璃管线，交互对齐 iOS 的那几条：
 * - **左右滑切页**：pager 跟手，选中块按 `currentPage + offsetFraction` 连续跟随；
 * - **滚动收起**：复用 Mochi 的 [rememberMochiTabBarScrollBehavior]（方向 + 24dp 阈值判定），
 *   挂在 pager 容器的 `nestedScroll` 上，往下滚收成小圆、往上滚展开；
 * - **再点回顶**：点已选中的标签，把那一页的 [LazyListState] 动画滚回 0。
 *
 * 玻璃上只留一层录制：整页内容（不含壁纸）是唯一的 `hazeSource`；壁纸由上层画在取样来源外面。
 */
@Composable
fun HazeTabScaffold(
    items: ImmutableList<MochiTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    listStates: List<LazyListState> = emptyList(),
    content: @Composable (index: Int) -> Unit,
) {
    if (items.isEmpty()) return
    val haze = rememberHazeState()
    val states = rememberSaveableStateHolder()
    val scope = rememberCoroutineScope()
    val scrollBehavior = rememberMochiTabBarScrollBehavior()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val barHeight = 64.dp
    val barVerticalPadding = 10.dp
    val barInset = barHeight + barVerticalPadding * 2

    val pagerState = rememberPagerState(
        initialPage = selectedIndex.coerceIn(0, items.lastIndex),
        pageCount = { items.size },
    )
    // 外部切页（点标签栏）→ pager；拖动中不要抢手势。
    // 隔了两页以上直接跳（iOS 也是瞬切）：animateScrollToPage 会一路滑过中间页，
    // 既慢又会把 currentPage 依次报给 onSelect，高亮闪一串。
    LaunchedEffect(selectedIndex) {
        if (pagerState.currentPage != selectedIndex && !pagerState.isScrollInProgress) {
            if (abs(pagerState.currentPage - selectedIndex) > 1) {
                pagerState.scrollToPage(selectedIndex)
            } else {
                pagerState.animateScrollToPage(selectedIndex)
            }
        }
        // 换页时标签栏恢复展开（iOS 同款）
        scrollBehavior.expand()
    }
    // pager 滑过半页 → 通知外部，让标签栏高亮跟上
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            if (page != selectedIndex) onSelect(page)
        }
    }
    // 点标签栏时选中块用弹簧滑过去；拖动时改成跟手读 pager 的位置
    val indicator = remember { Animatable(selectedIndex.toFloat()) }
    LaunchedEffect(selectedIndex) {
        indicator.animateTo(selectedIndex.toFloat(), spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow))
    }
    val indicatorPosition = if (pagerState.isScrollInProgress) {
        pagerState.currentPage + pagerState.currentPageOffsetFraction
    } else {
        indicator.value
    }
    val collapse by animateFloatAsState(
        targetValue = if (scrollBehavior.collapsed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "barCollapse",
    )

    Box(modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .hazeSource(haze),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
            ) { page ->
                states.SaveableStateProvider(page) {
                    content(page)
                }
            }
        }

        CompositionLocalProvider(LocalMochiBottomBarInset provides barInset) {
            HazeTabBar(
                items = items,
                selectedIndex = selectedIndex,
                indicatorPosition = indicatorPosition,
                collapseProgress = collapse,
                onSelect = onSelect,
                onReselect = { index ->
                    scrollBehavior.expand()
                    listStates.getOrNull(index)?.let { list ->
                        scope.launch { list.animateScrollToItem(0) }
                    }
                },
                onExpand = { scrollBehavior.expand() },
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
