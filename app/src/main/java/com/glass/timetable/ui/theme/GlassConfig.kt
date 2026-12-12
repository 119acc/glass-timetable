package com.glass.timetable.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import ui.feice.mochi.effect.glass.MochiBackdrop

/**
 * 全局玻璃强度（0 关闭 / 1 低 / 2 中 / 3 高），来自设置页「玻璃强度」。
 * 0 时所有玻璃件回退成纯色绘制，用于低端机或性能敏感场景。
 */
val LocalGlassStrength = compositionLocalOf { 2 }

/**
 * 根层录制的 backdrop（壁纸层）。
 * 页面里的玻璃卡片/课程块默认采样它；不提供时 Mochi 会退化成纯色。
 */
val LocalWallpaperBackdrop = staticCompositionLocalOf<MochiBackdrop?> { null }

// 这里曾经有一个 LocalGlassFrozen（把玻璃临时冻成实色）。
// 现在整条「冻结」机制已移除，理由是库自己就做了这件事，而且做得更便宜：
// - GlassScroll：列表滚动时把玻璃的离屏分辨率降到 1/4，停 150ms 后按全分辨率重画一次，
//   全程不触发重组（只是 invalidateDraw）；标题脚手架已经接好。
// - LiquidGlassNode.motionKey：玻璃相对来源做刚性位移时（翻周、滚动）直接复用上次录的取样，
//   不重跑取样 / 金字塔 / 面色。
// 我们在外面再冻一次，等于把几十块玻璃的节点整批拆掉再装回来 —— 那才是卡顿本身。

/** 玻璃是否启用。 */
val glassEnabled: Boolean
    @Composable @ReadOnlyComposable get() = LocalGlassStrength.current > 0
