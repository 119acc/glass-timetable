package com.glass.timetable.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiMaterialsScope
import ui.feice.mochi.theme.MochiTheme

/**
 * 页面正文的材质作用域：把「浮在正文上的栏」那一档玻璃关掉，只留菜单 / 面板 / 弹窗。
 *
 * ## 为什么必须关
 *
 * Mochi 的标题脚手架（`MochiLazyCompactTitleScaffold` / `MochiLazyLargeTitleScaffold`）在
 * 「栏里的按钮是玻璃」时会做一件事：把**整个正文**录进一张离屏图层，作为顶栏按钮玻璃的取样源
 * （`rememberMochiBarBackdrop()` + `Modifier.mochiBackdropSource`）。
 *
 * 这份录制的代价是「每帧一次整屏离屏录制 + 一次整屏合成」——正文每重绘一帧就要重录一帧。
 * 一屏十几块课程玻璃、或者统计页那一堆卡片，本来只要画一遍到屏幕上；有了它就要先画进一张
 * 1080×2400 的离屏纹理（约 10MB 写入），再把这张纹理贴到屏幕上（又是 10MB 读 + 10MB 写）。
 * 标签页淡入淡出时两页同时在场，这笔开销直接翻倍 —— 这就是「切课表 ↔ 统计明显卡顿」和
 * 「滑起来有点发涩」的主要来源之一。
 *
 * 而它换来的东西很小：顶栏右上角那两个图标按钮底下的玻璃胶囊（44dp 见方）。
 * 关掉之后按钮退回主题给的半透明实色胶囊，在壁纸上肉眼几乎分辨不出差别 ——
 * 用一次整屏录制去换两个小圆点的折射，怎么算都不划算。
 *
 * ## 关的方式
 *
 * `MochiMaterials` 里 `controlGlass = control ?: bar`，两个都要给 null 才算真关掉
 * （`rememberMochiBarBackdrop()` 判的就是 `controlGlass != null`）。
 * `menu` / `sheet` / `alert` 原样保留：它们开合时只录自己那一块，而且弹窗的玻璃是用户明确要求过的。
 *
 * 注意：**只包页面，不包底部的标签栏**。标签栏是页面容器的兄弟，包在这里面会让它一起变实色。
 */
@Composable
fun PageGlassScope(content: @Composable () -> Unit) {
    val materials = MochiTheme.materials
    // 材质对象在主题切换（换主题色 / 深浅 / 玻璃开关）时会换一个实例，
    // 这里跟着换一份新的；不 remember 的话每次读都新建对象，static 局部变量一翻就把整页重组一遍。
    val pageMaterials = remember(materials) { materials.forPageBody() }
    MochiMaterialsScope(pageMaterials, content)
}

/**
 * 去掉栏玻璃那一档，其余不动。
 *
 * 玻璃本来就没开（`MochiMaterials()` 全空）时原样返回，不再多包一层 —— 那时候本来就没有录制。
 */
private fun MochiMaterials.forPageBody(): MochiMaterials {
    if (!anyGlass) return this
    if (bar == null && control == null) return this
    return copy(bar = null, control = null)
}
