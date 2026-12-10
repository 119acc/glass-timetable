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

/** 玻璃是否启用。 */
val glassEnabled: Boolean
    @Composable @ReadOnlyComposable get() = LocalGlassStrength.current > 0
