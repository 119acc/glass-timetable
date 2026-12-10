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
 * 页面正在做转场动画。
 *
 * 玻璃靠采样一张固定的背景纹理来折射；页面被 toolbar 推着平移时，
 * 采样坐标和实际绘制位置对不上，卡片上就会拖出一条彩虹色糊影
 * （就是「切设置页时一块糊」的来源）。转场期间改用磨砂实底，落位后再恢复玻璃。
 */
val LocalGlassSuspended = compositionLocalOf { false }

/** 玻璃是否启用。 */
val glassEnabled: Boolean
    @Composable @ReadOnlyComposable get() = LocalGlassStrength.current > 0
