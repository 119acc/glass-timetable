// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 液态玻璃的样式。上游只有标准和厚实两档，**本地 fork 补了 [Clear]**（清晰玻璃）。
 *
 * 三种样式的区别主要是「背景被糊掉多少」：
 * - [Clear]：不模糊背景，只留折射、边光、极淡的面色 —— iOS 26 那种能看清背后内容的通透玻璃；
 * - [Regular]：8pt 模糊；
 * - [Thick]：16pt 模糊，透出的背景更少。
 */
public enum class MochiGlassStyle {
    /**
     * 清晰玻璃（本地 fork 新增）：模糊、边缘渗色、背景滤镜全部归零，只保留内外折射、
     * 上缘高光和一圈极淡的收边。背景原样透出来，玻璃只做「一层有厚度的膜」。
     *
     * 上游 0.3.0 的着色器里 clear 通道是齐的（uCapOn 取样夹紧、HighlightClear 高光矩阵、
     * 不参与滚动降采样），但没有构造 clear = true 配方的入口，这里补上。
     */
    Clear,

    /** 标准玻璃：8pt 模糊、外折射、边缘渗色、按尺寸出现的投影和环形阴影；面色分浅色、深色两套。栏和栏里的控件用 */
    Regular,

    /**
     * 厚实玻璃：12pt 模糊；浅色透出 45% 的背景、饱和度翻倍、提亮一成，深色把白压到中灰、黑抬到 32/255，色相和彩度不变。
     * 选择列表（菜单）、警告框用
     */
    Thick,
}

/**
 * 液态玻璃材质。渲染管线移植自 liquid.refract.im 的 WebGL 版本（其作者从 macOS 27 QuartzCore 采样的配方，
 * 见 THIRD_PARTY_NOTICES），在 Android 13+ 用 AGSL 实现：超圆连续圆角距离场、多块玻璃光滑融合、13 点下采样模糊金字塔、
 * 内外折射、背景滤镜、面色矩阵、边缘渗色、投影与环形阴影、描边高光和漫反射高光、染色、按压光晕。
 * 参数随玻璃短边（pt）连续变化，和原生一样；这里只选样式和染色，不提供逐项调参。
 *
 * - [style]：[MochiGlassStyle.Regular] 或 [MochiGlassStyle.Thick]
 * - [tint]：染色（iOS 的 `.tint(_:)`），null 不染；透明度就是染色层的不透明度，比如黑色 0.42 是搜索框那种深色玻璃
 * - [adaptive]：按背后亮度自动翻转明暗（每 250ms 取样，浅色底 0.1 / 0.3、深色底 0.7 / 0.9 两道迟滞），
 *   玻璃里的内容色跟着在 110ms 后用 180ms 换过去
 * - [spacing]：几块玻璃靠近时开始融合的距离（GlassEffectContainer 的 spacing），默认 8
 * - [fallback]：没有背景来源或系统不支持时整块画的纯色；null 时按样式和深浅色取默认
 *
 * Android 12 只有系统模糊加面色矩阵；更低的系统画 [fallback]。
 */
/**
 * 清晰玻璃（[MochiGlassStyle.Clear]）的可调参数（本地 fork 新增）。
 *
 * 上游只有三档固定样式，没有逐项调参；清晰档的几个系数（折射总量、边缘厚度、边光）
 * 恰好是最影响观感的三个，而且互不耦合，所以单独拎出来做成可调。
 * 其余系数（面色、渗色、背景滤镜）在清晰档里已经归零，调了也看不出，不值得开放。
 *
 * - [refraction]：折射总量 0..1。0 = 背后内容一点不弯、只剩一块带高光的平膜，1 = 位移量是默认的 1.67 倍。
 *   0.6 是基准值（等于 fork 最初写死的强度），默认值下画面和不开可调项时完全一致。
 *   带宽度按 sqrt 跟着涨一点，避免只放大位移时采样点被夹到玻璃边界、糊成一片死色
 * - [thickness]：折射带的宽度倍率 0.25..4。1 = 原来的 min(20, 短边/4) 那一圈；
 *   拉到 4 时带宽约 80pt，课程块和卡片**中间**的背景也会跟着扭 —— 这是让滑杆「看得出来」的关键。
 *   只改宽度、不改弯曲量，弯曲量归 [refraction]
 * - [rim]：边光倍率 0..2.5。上缘高光强度 + 一圈细收边；同时把高光的衰减距离从 8pt 拉到 20pt，
 *   所以不再只是边缘一条细线。太大像塑料片，0 则完全没有边光
 * - [dispersion]：色散强度 0..0.5。内折射时 R/G/B 按不同位移量各采一次样，边缘会浮出一圈淡彩边
 *   （真实厚玻璃的色散：蓝光偏折比红光多）。默认 0.05 是很淡的一点；0 完全无色散，走单次采样的快路径，
 *   0.5 是夸张的彩色描边。只拆**边缘那圈位移**、不拆 [lens]：透镜是整块一起缩放，
 *   把它也拆开的话整个面会糊成一层彩虹，字压上去发花
 * - [lens]：中心透镜 0..1。默认 0（只有边缘折射）。大于 0 时是一块真凸透镜：整块玻璃沿径向放大，
 *   中心最强（1 时约 1.33 倍）、贴边归零，和边缘折射正好接上。图案被撑大、直线被掰弯，
 *   玻璃从此有「厚度」而不只是描了一圈边。系数 0.25 是上限，再大直线会拧成圈
 * - [lightAngle]：光源方向 0..1（对应 0..360°）。高光的朝向；0.25 是正上方（默认）。
 *   按压时会朝按压点偏一点，形成「光源跟着手指走」的感觉
 * - [ripple]：按压涟漪强度 0..1。按下时从触点扩散的一圈水波，0 = 关
 *
 * 改这些值会换掉 [MochiGlass] 的实例，整块玻璃按新配方重画一次 —— 不要在拖动过程中逐帧写。
 */
@Immutable
public data class MochiClearTuning(
    val refraction: Float = 0.6f,
    val thickness: Float = 1f,
    val rim: Float = 1f,
    val dispersion: Float = 0.05f,
    val lens: Float = 0f,
    val lightAngle: Float = 0.25f,
    val ripple: Float = 0f,
) {
    public companion object {
        public val Default: MochiClearTuning = MochiClearTuning()
    }
}

@Immutable
public data class MochiGlass(
    val style: MochiGlassStyle = MochiGlassStyle.Regular,
    val tint: Color? = null,
    val adaptive: Boolean = true,
    val spacing: Dp = 8.dp,
    val fallback: Color? = null,
    /** 只对 [MochiGlassStyle.Clear] 生效，见 [MochiClearTuning] */
    val clearTuning: MochiClearTuning = MochiClearTuning.Default,
) {
    /** 没有背景时的纯色 */
    public fun fallbackColor(dark: Boolean): Color = fallback ?: when {
        style == MochiGlassStyle.Thick -> if (dark) Color(0xF02C2C2E) else Color(0xF2F5F5F7)
        dark -> Color(0xE62C2C2E)
        else -> Color(0xEBF5F5F7)
    }
}

/**
 * 内置档位：两种样式，加上系统蓝染色。深色玻璃不用染色，跟着主题的深色走。
 */
public object MochiGlassDefaults {
    /** 标准玻璃（栏、菜单、面板、弹窗、栏里的控件） */
    public val Regular: MochiGlass = MochiGlass()

    /** 厚实玻璃（选择列表、警告框） */
    public val Thick: MochiGlass = MochiGlass(style = MochiGlassStyle.Thick)

    /** 系统蓝染色的标准玻璃（强调按钮） */
    public val TintedBlue: MochiGlass = MochiGlass(tint = Color(0xFF0A84FF))
}

/**
 * 整套玻璃材质：栏、控件、面板用 [glass]，选择列表（菜单）和警告框用更实的 [menu]；[scrollEdge] 是滚动边缘效果。
 */
public fun mochiGlassMaterials(
    glass: MochiGlass = MochiGlassDefaults.Regular,
    menu: MochiGlass = MochiGlassDefaults.Thick,
    scrollEdge: MochiScrollEdge? = MochiScrollEdge.Default,
): MochiMaterials = MochiMaterials(
    bar = glass,
    scrollEdge = scrollEdge,
    control = glass,
    menu = menu,
    alert = menu,
    sheet = glass,
)
