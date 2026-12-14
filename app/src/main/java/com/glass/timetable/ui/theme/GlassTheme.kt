package com.glass.timetable.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import com.glass.timetable.viewmodel.TimetableViewModel
import ui.feice.mochi.theme.MochiClearTuning
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

/** 6 套主题色种子。 */
object ThemePalette {
    data class Seed(val name: String, val color: Color)
    val all = listOf(
        Seed("蓝色", Color(0xFF0A84FF)),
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
    val glassStrength by vm.settings.glassStrength.collectAsState()
    // 清晰档的可调项（折射 / 厚度 / 边光 / 色散 / 透镜 / 光源 / 涟漪）。磨砂档不读它们，那边是另一套配方。
    val clearRefraction by vm.settings.clearRefraction.collectAsState()
    val clearThickness by vm.settings.clearThickness.collectAsState()
    val clearRim by vm.settings.clearRim.collectAsState()
    val clearDispersion by vm.settings.clearDispersion.collectAsState()
    val clearLens by vm.settings.clearLens.collectAsState()
    val clearLightAngle by vm.settings.clearLightAngle.collectAsState()
    val clearRipple by vm.settings.clearRipple.collectAsState()
    val clearTuning = remember(
        clearRefraction, clearThickness, clearRim, clearDispersion,
        clearLens, clearLightAngle, clearRipple,
    ) {
        MochiClearTuning(
            refraction = clearRefraction, thickness = clearThickness,
            rim = clearRim, dispersion = clearDispersion,
            lens = clearLens, lightAngle = clearLightAngle, ripple = clearRipple,
        )
    }
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        1 -> false
        2 -> true
        else -> systemDark
    }

    val seed = ThemePalette.colorAt(themeIndex)
    // 生成整套色调色板（HCT 换算）不便宜，而且 GlassTimetableTheme 会因为任意一个设置项
    // 重新组合 —— 不 remember 的话，启动时主题色/深色/玻璃强度三个 flow 各到一次就要算三遍。
    val colors: MochiColorScheme = remember(seed, isDark) {
        if (isDark) darkColorScheme(seed) else lightColorScheme(seed)
    }
    // 磨砂档：淡/中两档已合并为「清晰 / 磨砂」，这里只区分两种配方（见 GlassConfig）。
    val glassStyle = glassStyleFor(glassStrength)
    // 色膜透明度：清晰档要极淡（0.08），浓了就把背景盖住、失去「通透」；磨砂档给到 0.26。
    // fallback 给玻璃一层稳定的磨砂底，即使背景光斑飘走也不会发白扁平。
    val tintAlpha = if (glassStrength <= 1) 0.08f else 0.26f
    val glass = MochiGlass(
        style = glassStyle,
        tint = colors.primary.copy(alpha = tintAlpha),
        fallback = colors.surface.copy(alpha = 0.80f),
        clearTuning = clearTuning,
    )
    // 底部标签栏用浅色厚玻璃：浅色模式用白色系（surface 本身偏灰蓝，叠上去会发脏），
    // 深色模式退回 surface；高不透明度 fallback 保证光斑飘到下方时也不透出脏色。
    val barBase = if (isDark) colors.surface else Color.White
    // 清晰档的栏只留一层很淡的膜：0.70 的白在浅色壁纸上就是一块白板，和「通透」相反。
    // 磨砂档保持 0.70 —— 那时候背景已经被模糊成一片色块，需要靠膜把文字托起来。
    val barTintAlpha = if (glassStrength <= 1) 0.26f else 0.70f
    val barGlass = glass.copy(
        // 标签栏跟档位走：清晰档也是通透的，磨砂档是 8pt。
        // fallback 只在没有背景采样源时才用（冻结期），清晰档给低一点，
        // 否则翻页那一瞬间会闪成一块实白。
        style = glassStyle,
        adaptive = false,
        tint = barBase.copy(alpha = barTintAlpha),
        fallback = barBase.copy(alpha = if (glassStrength <= 1) 0.52f else 0.96f),
    )
    // 弹窗（alert）单独配一块中性薄玻璃。
    // Mochi 默认给 Alert 的是不透明厚玻璃，浅色模式是一整块死白、深色模式是一整块死黑，
    // 背景的色和明暗完全透不上来，观感像贴了张白纸/黑板。这里改成：
    // 中性白/黑只做一层膜（不吃主题色，iOS 的弹窗也是中性玻璃），
    // 让背后壁纸的色相与明暗透过来；fallback 保留六成不透明度，万一某个窗口没有
    // 背景录制源也不至于变成透明纸糊在页面上。
    //
    // 膜的厚度按「背后是什么」定：设置页背后是一片近乎纯白的列表，薄一点没关系；
    // 但课表页的课程详情 / 编辑弹窗背后是满屏彩色课程块，膜太薄时整张弹窗会被
    // 染成蓝紫、字压在彩色上发闷 —— 就是用户说的「这几个弹窗没配好」。
    // 所以浅色模式提到 ~0.32 的白：底下的结构（网格、块的轮廓）还看得见，
    // 但色相被压回中性，读起来是一块磨砂白玻璃，和系统弹窗一个观感。
    // 深色模式反过来压到 ~0.16：白色多了会把深色弹窗洗成灰板，不如让暗部透出来。
    val alertTintAlpha = if (glassStrength <= 1) {
        if (isDark) 0.05f else 0.12f
    } else {
        if (isDark) 0.16f else 0.32f
    }
    val alertGlass = if (glassStrength <= 0) {
        MochiGlass(tint = colors.surface, fallback = colors.surface)
    } else {
        MochiGlass(
            style = glassStyle,
            tint = Color.White.copy(alpha = alertTintAlpha),
            adaptive = true,
            fallback = colors.surface.copy(alpha = if (isDark) 0.78f else 0.68f),
            clearTuning = clearTuning,
        )
    }
    // 玻璃关闭时整套材质置空：MochiMaterials 的每个字段都是可空的，null = 该处画纯色。
    // 弹窗（alert）、动作表 / 底部面板（sheet）、选择菜单（menu）、标签栏（bar）全是
    // Mochi 自己的组件，我们改不到它们内部，只能在这一层一刀切 —— 之前只把 alert 材质换成
    // 不透明玻璃，AGSL 照样跑，染色还会被边缘渐变和 tintGrow 削弱，看起来仍然是玻璃，
    // 于是「关掉液态玻璃」对这些组件等于没关。
    // remember：材质对象是 MochiTheme 的 static 局部变量，换一个实例就会让整棵树重建。
    // 不缓存的话，主题页/设置页随便哪次重组都会白白重造一份 —— 代价是整屏重新组合。
    val materials = remember(glassStrength, colors, isDark, clearTuning) {
        if (glassStrength <= 0) {
            MochiMaterials()
        } else {
            mochiGlassMaterials(glass = glass).copy(bar = barGlass, alert = alertGlass)
        }
    }

    CompositionLocalProvider(
        LocalGlassStrength provides glassStrength,
        LocalClearTuning provides clearTuning,
    ) {
        MochiTheme(colors = colors, materials = materials) {
            content()
        }
    }
}
