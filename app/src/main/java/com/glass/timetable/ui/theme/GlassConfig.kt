package com.glass.timetable.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import ui.feice.mochi.effect.glass.MochiBackdrop
import ui.feice.mochi.theme.MochiClearTuning
import ui.feice.mochi.theme.MochiGlassStyle

/**
 * 全局玻璃档位（0 关 / 1 清晰 / 2 磨砂），来自设置页「液态玻璃」。
 * 0 时所有玻璃件回退成纯色绘制，用于低端机或性能敏感场景。
 *
 * 两档开启态是**两种配方**，不是同一条滑杆的两端：
 * - 清晰 → [MochiGlassStyle.Clear]：不模糊背景，只留折射、边光、一圈细收边，
 *   背景原样透出来（iOS 26 的 clear glass）；
 * - 磨砂 → [MochiGlassStyle.Regular]：8pt 模糊，背景糊成一片。
 *
 * Clear 是本地 fork 补的（见 mochi-compose/build.gradle.kts）。
 * 上游的 Thick（16pt + 更实的面色）实测已接近实底、和关掉玻璃区别不大，所以不再作为档位。
 */
val LocalGlassStrength = compositionLocalOf { 2 }

/**
 * 清晰档的三个可调参数。放在 CompositionLocal 里，是因为它要一路传到每一块玻璃的
 * [ui.feice.mochi.theme.MochiGlass] 实例上 —— 材质是数据类，参数变了必须换一个实例
 * 才会按新配方重画，拿不到「悄悄改个全局变量下一帧就生效」那套。
 */
val LocalClearTuning = compositionLocalOf { MochiClearTuning.Default }

/**
 * 把档位映射成 Mochi 玻璃样式：磨砂档用 8pt 模糊，清晰档用 clear。
 * 关闭档不会走到玻璃绘制，这里给它 Clear 只是让函数是全映射。
 */
fun glassStyleFor(strength: Int): MochiGlassStyle =
    if (strength >= 2) MochiGlassStyle.Regular else MochiGlassStyle.Clear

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
