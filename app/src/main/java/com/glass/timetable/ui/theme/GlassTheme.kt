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
    val reduceMotion by vm.settings.reduceMotion.collectAsState()
    val glassStrength by vm.settings.glassStrength.collectAsState()
    val isDark = isSystemInDarkTheme()

    val seed = ThemePalette.colorAt(themeIndex)
    val colors: MochiColorScheme = if (isDark) darkColorScheme(seed) else lightColorScheme(seed)
    val tintAlpha = 0.06f + glassStrength * 0.08f
    val glass = MochiGlass(tint = colors.primary.copy(alpha = tintAlpha))

    CompositionLocalProvider(LocalMochiReduceMotion provides reduceMotion) {
        MochiTheme(colors = colors, materials = mochiGlassMaterials(glass = glass)) {
            content()
        }
    }
}
