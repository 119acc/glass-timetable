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

/**
 * 转场期间冻结玻璃（改用实色渲染）。
 *
 * 页面侧推的那几十到一两百毫秒里，采样源（壁纸层）和玻璃所在的坐标系在动，
 * Mochi 采到的纹理会被放大铺开 —— 卡片上出现一块块灰色马赛克/旧页面残影。
 * 冻结期间不采样、直接画「观感接近玻璃」的实色，等落位后立刻恢复玻璃，
 * 既没有马赛克，也不会有「先白一下」的闪烁（用的不是纯白，是卡片自身的色）。
 *
 * 用 [compositionLocalOf]（动态）而不是 static：static 的局部变量一变，
 * **整棵子树**都要重组；这个值在每次转场开始/结束时各翻一次，
 * 一翻就是把整页几十个节点重新组合一遍，反而自己造出一次卡顿。
 * 动态版本只失效真正的读取方（卡片 / 课程块），代价小得多。
 */
val LocalGlassFrozen = compositionLocalOf { false }


/** 玻璃是否启用。 */
val glassEnabled: Boolean
    @Composable @ReadOnlyComposable get() = LocalGlassStrength.current > 0
