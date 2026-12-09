package com.glass.timetable.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import com.glass.timetable.viewmodel.TimetableViewModel
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

/** 6 套主题色种子。 */
object ThemePalette {
    data class Seed(val name: String, val color: Color)
    val all = listOf(
        Seed("系统", Color(0xFF0A84FF)),
        Seed("靛蓝", Color(0xFF5E5CE6)),
        Seed("翠绿", Color(0xFF30D158)),
        Seed("橘红", Color(0xFFFF9F0A)),
        Seed("玫粉", Color(0xFFFF375F)),
        Seed("青色", Color(0xFF64D2FF)),
    )
    fun colorAt(index: Int): Color = all.getOrElse(index.coerceIn(0, all.lastIndex)) { all[0] }.color
    fun nameAt(index: Int): String = all.getOrElse(index.coerceIn(0, all.lastIndex)) { all[0] }.name
}

@Composable
fun GlassTimetableTheme(
    vm: TimetableViewModel = viewModel(),
    content: @Composable () -> Unit,
) {
    val themeIndex by vm.settings.themeIndex.collectAsState()
    val themeMode by vm.settings.themeMode.collectAsState()
    val reduceMotion by vm.settings.reduceMotion.collectAsState()
    val glassStrength by vm.settings.glassStrength.collectAsState()
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        1 -> false
        2 -> true
        else -> systemDark
    }

    val seed = ThemePalette.colorAt(themeIndex)
    val colors: MochiColorScheme = if (isDark) darkColorScheme(seed) else lightColorScheme(seed)
    // 玻璃强度映射到着色膜透明度：关闭/低/中/高 → 0.10/0.20/0.30/0.40。
    // fallback 给玻璃一层稳定的磨砂底，即使背景光斑飘走也不会发白扁平。
    val tintAlpha = 0.10f + glassStrength * 0.10f
    val glass = MochiGlass(
        tint = colors.primary.copy(alpha = tintAlpha),
        fallback = colors.surface.copy(alpha = 0.80f),
    )
    // 底部标签栏用固定浅色的厚玻璃：厚实磨砂透出的内容更少，不会把整条栏染成深灰，
    // 各页面（课表 / 今日 / 任务 / 统计）观感一致；再叠一点主题色和选中高亮呼应。
    val barGlass = glass.copy(
        style = MochiGlassStyle.Thick,
        adaptive = false,
        tint = colors.primary.copy(alpha = (tintAlpha + 0.02f).coerceAtMost(0.45f)),
        fallback = colors.surface.copy(alpha = 0.94f),
    )
    val materials = mochiGlassMaterials(glass = glass).copy(bar = barGlass)

    CompositionLocalProvider(LocalMochiReduceMotion provides reduceMotion) {
        MochiTheme(colors = colors, materials = materials) {
            content()
        }
    }
}
