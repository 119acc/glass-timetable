package com.glass.timetable.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.glass.timetable.ui.components.GlassListCard
import com.glass.timetable.ui.components.GlassSection
import com.glass.timetable.ui.components.StyleSliderRow
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlin.math.roundToInt
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.MochiGlassSurface
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.MochiClearTuning
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiTheme

/**
 * 「液态玻璃实验室」页：只在清晰档生效的一组观感参数，单独占一页，免得把设置首页塞满。
 *
 * 这里所有滑杆改的都是 [MochiClearTuning] 的字段；磨砂档走另一套配方，不受这些项影响。
 * 拖动时只动本地状态、松手才提交（提交会换掉全场玻璃的材质实例，一屏几十块按新配方重画一遍，跟着手指每帧改必卡）。
 *
 * 页面顶上钉一块**实时预览玻璃**（[LabPreview]）：拖滑杆时它按本地值立刻重画，不用等松手；
 * 背后的测试图案是硬边彩条 + 细网格 + 实心圆 —— 折射、厚度、色散、透镜这些在柔和壁纸上几乎看不出来的项，
 * 到这块图案上立刻就有反应。按住它还能看边光朝向和涟漪（这两项本来只在按下时存在）。
 */
@Composable
fun GlassLabScreen(vm: TimetableViewModel, onBack: () -> Unit) {
    val s = vm.settings
    val refraction by s.clearRefraction.collectAsState()
    val thickness by s.clearThickness.collectAsState()
    val rim by s.clearRim.collectAsState()
    val dispersion by s.clearDispersion.collectAsState()
    val lens by s.clearLens.collectAsState()
    val lightAngle by s.clearLightAngle.collectAsState()
    val ripple by s.clearRipple.collectAsState()

    var refr by remember(refraction) { mutableFloatStateOf(refraction) }
    var thick by remember(thickness) { mutableFloatStateOf(thickness) }
    var edge by remember(rim) { mutableFloatStateOf(rim) }
    var disp by remember(dispersion) { mutableFloatStateOf(dispersion) }
    var lensV by remember(lens) { mutableFloatStateOf(lens) }
    var angle by remember(lightAngle) { mutableFloatStateOf(lightAngle) }
    var rippleV by remember(ripple) { mutableFloatStateOf(ripple) }

    // 预览用的配方：跟着本地值走，不等松手
    val preview = remember(refr, thick, edge, disp, lensV, angle, rippleV) {
        MochiClearTuning(
            refraction = refr, thickness = thick, rim = edge,
            dispersion = disp, lens = lensV, lightAngle = angle, ripple = rippleV,
        )
    }

    // 套用预设：本地值和存储值一起对齐（滑杆不会停在旧位置），存储侧一次性写入，
    // 不让 7 个参数各推一次材质（那会把整页玻璃按 7 份中间配方重画一遍）
    fun apply(p: GlassMaterialPreset) {
        refr = p.refraction
        thick = p.thickness
        edge = p.rim
        disp = p.dispersion
        lensV = p.lens
        angle = p.lightAngle
        rippleV = p.ripple
        s.setClearTuning(
            refraction = p.refraction,
            thickness = p.thickness,
            rim = p.rim,
            dispersion = p.dispersion,
            lens = p.lens,
            lightAngle = p.lightAngle,
            ripple = p.ripple,
        )
    }

    MochiLazyLargeTitleScaffold(
        background = Color.Transparent,
        title = "液态玻璃实验室",
        navigationIcon = { MochiBackButton(onClick = onBack) },
        searchBar = { LabPreview(preview) },
    ) {
        item {
            GlassSection(
                header = "材质预设",
                footer = "一键套用一整组参数（差距拉得很开，先挑一个方向），再到底下微调。只在清晰档生效。",
            ) {
                GlassListCard {
                    GlassMaterialPreset.entries.forEach { p ->
                        MochiListRow(
                            p.label,
                            subtitle = p.subtitle,
                            trailing = {
                                Text(
                                    "套用",
                                    Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { apply(p) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    color = MochiTheme.colorScheme.primary,
                                )
                            },
                        )
                    }
                }
            }
        }

        item {
            GlassSection(
                header = "折射与边缘",
                footer = "折射 / 厚度改的是边缘那圈位移和它的宽度，色散把这道位移按 RGB 拆成三条彩边。拖动时只看上面那块预览，松手才应用到全场。",
            ) {
                GlassListCard {
                    StyleSliderRow("折射", refr, 0f..1f, "${(refr * 100).roundToInt()}%",
                        onValueChange = { refr = it }, onValueChangeFinished = { s.setClearRefraction(refr) })
                    StyleSliderRow("厚度", thick, 0.25f..4f, "${(thick * 100).roundToInt()}%",
                        onValueChange = { thick = it }, onValueChangeFinished = { s.setClearThickness(thick) })
                    StyleSliderRow("边光", edge, 0f..2.5f, "${(edge * 100).roundToInt()}%",
                        onValueChange = { edge = it }, onValueChangeFinished = { s.setClearRim(edge) })
                    StyleSliderRow("色散", disp, 0f..0.5f, "${(disp * 100).roundToInt()}%",
                        onValueChange = { disp = it }, onValueChangeFinished = { s.setClearDispersion(disp) })
                }
            }
        }

        item {
            GlassSection(
                header = "立体感与光",
                footer = "透镜是整块玻璃的径向放大（中间最明显、贴边归零）；光源决定边光朝向，按住玻璃时朝手指偏；涟漪是按下扩散的一圈水波 —— 这两项要按住上面那块预览才看得到。",
            ) {
                GlassListCard {
                    StyleSliderRow("中心透镜", lensV, 0f..1f, "${(lensV * 100).roundToInt()}%",
                        onValueChange = { lensV = it }, onValueChangeFinished = { s.setClearLens(lensV) })
                    StyleSliderRow("光源方向", angle, 0f..1f, "${(angle * 360).roundToInt()}°",
                        onValueChange = { angle = it }, onValueChangeFinished = { s.setClearLightAngle(angle) })
                    StyleSliderRow("按压涟漪", rippleV, 0f..1f, "${(rippleV * 100).roundToInt()}%",
                        onValueChange = { rippleV = it }, onValueChangeFinished = { s.setClearRipple(rippleV) })
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)) {
                        Text(
                            "恢复默认",
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { apply(GlassMaterialPreset.Default) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            color = MochiTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 实时预览：一块按 [tuning] 现画的清晰玻璃，背后是硬边测试图案。
 *
 * 采样源是这块图案自己录的一份（[rememberMochiBackdrop]），不是全屏壁纸 —— 壁纸是柔和渐变，
 * 折射过去几乎看不出变化，那才是「拖滑杆没反应」的真正原因。预览的材质只跟着 [tuning] 换实例，
 * 面积也小，拖动时每帧重画一块的开销可以接受。
 */
@Composable
private fun LabPreview(tuning: MochiClearTuning) {
    val backdrop = rememberMochiBackdrop(PreviewBase)
    val interaction = remember { MutableInteractionSource() }
    val material = remember(tuning) {
        MochiGlass(
            style = MochiGlassStyle.Clear,
            // 只留一层极淡的膜：折射 / 色散看的就是「背后的图案被怎么掰弯」，膜一厚就糊了
            tint = Color.White.copy(alpha = 0.05f),
            fallback = Color.White.copy(alpha = 0.45f),
            adaptive = false,
            clearTuning = tuning,
        )
    }
    val shape = remember { RoundedCornerShape(PreviewCorner) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(PreviewHeight)
                .clip(shape),
        ) {
            Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) { LabPattern() }
            // 玻璃和图案是兄弟，且画在图案后面；clickable 只为把按下 / 抬起喂给玻璃的光晕和涟漪
            MochiGlassSurface(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(interactionSource = interaction, indication = null) {},
                material = material,
                backdrop = backdrop,
                cornerRadius = PreviewCorner,
                interactionSource = interaction,
            ) {}
        }
        Text(
            "实时预览 · 按住这块玻璃看光源和涟漪",
            Modifier.padding(top = 8.dp, start = 4.dp),
            color = MochiTheme.colorScheme.onSurfaceVariant,
            style = MochiTheme.textStyles.footnote,
        )
    }
}

/**
 * 测试图案：左暖右冷两大块渐变（中间一条硬边）+ 正中间一个大白圆。
 *
 * 刻意只用「大」形状、而且只有一条硬边：清晰档边缘的位移是按短边算的（几十 pt），
 * 细网格、小色块那种细节在大位移下会被拧成噪点，看着像坏了；换成大色块 + 大圆之后，
 * 位移只会把边掰弯、把圆撑大 —— 那正是厚玻璃该有的样子，而中间那条硬边刚好让色散分出一圈彩边。
 */
@Composable
private fun LabPattern() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val mid = w * 0.5f
        drawRect(PreviewBase)
        drawRect(
            Brush.horizontalGradient(listOf(Color(0xFFFF453A), Color(0xFFFF9F0A)), startX = 0f, endX = mid),
            Offset(0f, 0f),
            Size(mid, h),
        )
        drawRect(
            Brush.horizontalGradient(listOf(Color(0xFF0A84FF), Color(0xFF5E5CE6)), startX = mid, endX = w),
            Offset(mid, 0f),
            Size(w - mid, h),
        )
        // 中间这个大圆：透镜会把它明显撑大，边缘折射会把它掰成椭圆
        drawCircle(Color.White, radius = 30.dp.toPx(), center = Offset(w * 0.5f, h * 0.52f))
        // 一枚小黑点当尺子：被放大多少一眼能看出来
        drawCircle(Color(0xFF11131B), radius = 7.dp.toPx(), center = Offset(w * 0.5f, h * 0.52f))
    }
}

private val PreviewBase = Color(0xFF0B0D12)
private val PreviewHeight = 124.dp
private val PreviewCorner = 24.dp

/**
 * 一套清晰档材质。数值就是 [MochiClearTuning] 的七个字段。
 *
 * 五套之间刻意拉开：原生＝几乎只有边缘；薄冰＝连边缘都很淡；水晶＝边缘厚而清、带一点彩边；
 * 棱镜＝满色散 + 强透镜；暖光＝低折射 + 极强边光，高光偏左下。
 */
enum class GlassMaterialPreset(
    val label: String,
    val subtitle: String,
    val refraction: Float,
    val thickness: Float,
    val rim: Float,
    val dispersion: Float,
    val lens: Float,
    val lightAngle: Float,
    val ripple: Float,
) {
    Default("原生", "最初那版通透玻璃：只有边缘一圈折射和细边光", 0.6f, 1f, 1f, 0.05f, 0f, 0.25f, 0f),
    Airy("薄冰", "几乎没有折射，只剩一层很淡的膜和一圈发丝边光", 0.18f, 0.35f, 0.4f, 0f, 0f, 0.25f, 0f),
    Crystal("水晶", "边缘厚、位移大，边上分出一圈彩边，像切割过的晶体", 0.9f, 1.35f, 1.4f, 0.12f, 0.3f, 0.25f, 0.35f),
    Prism("棱镜", "满色散 + 强中心透镜：整块像一块厚棱镜，图案被撑大又拆成彩条", 0.95f, 1.6f, 0.8f, 0.28f, 0.7f, 0.12f, 0.6f),
    Warm("暖光", "折射很浅但边光极强，光源偏左下，像被夕阳斜照的一块薄玻璃", 0.5f, 0.5f, 2.5f, 0f, 0f, 0.85f, 0.45f),
    ;
}
