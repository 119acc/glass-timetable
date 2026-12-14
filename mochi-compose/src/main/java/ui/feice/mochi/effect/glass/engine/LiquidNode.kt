// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass.engine

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.os.SystemClock
import androidx.annotation.RequiresApi
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import com.kyant.backdrop.Backdrop
import kotlin.math.ceil
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ui.feice.mochi.effect.glass.GlassMotion
import ui.feice.mochi.effect.glass.GlassScroll
import ui.feice.mochi.effect.glass.motionKey
import ui.feice.mochi.theme.MochiClearTuning
import ui.feice.mochi.theme.MochiGlassStyle

/** 一块玻璃的外观：样式、深浅（主题给的基准，自适应可能翻过去）、染色、要不要自适应 */
internal data class LiquidLook(
    val style: MochiGlassStyle,
    val dark: Boolean,
    val tint: Color?,
    val adaptive: Boolean,
    val tuning: MochiClearTuning = MochiClearTuning.Default,
)

/**
 * 玻璃组里的一块（pt，以节点左上角为原点）：中心 [cx] [cy]、半宽半高（已乘按压形变）、圆角 [r]、
 * 和前面已经并起来的形状做光滑并集的半径 [k]；[w0] [h0] 是没按压时的宽高（配方按最小短边取）
 */
internal class LiquidShape(
    val cx: Float,
    val cy: Float,
    val hw: Float,
    val hh: Float,
    val r: Float,
    val k: Float,
    val w0: Float,
    val h0: Float,
)

/** 按压叠加层（pt）：矩阵层不透明度 [b]、光晕不透明度 [g]、光晕中心、sigma */
internal class LiquidPressFrame(val b: Float, val g: Float, val x: Float, val y: Float, val sigma: Float)

/**
 * 一帧的输入。[hold]（pt，以节点左上角为原点）是这块玻璃接下来会扫过的整个范围（菜单开合：按钮、面板、过冲、橡皮筋的并集）：
 * 给了就按它取样，形状在里面变来变去时取样和金字塔原样留用，只重跑面色和收尾（FlClash 的 hold 做法）
 */
internal class LiquidFrame(
    val look: LiquidLook,
    val shapes: List<LiquidShape>,
    val press: LiquidPressFrame?,
    val alpha: Float,
    val shadow: Float,
    val hold: Rect? = null,
    /** 选配方用的短边（pt）；null = 组里最小那块的短边。会变形的玻璃（菜单从按钮长出来）按变形后的尺寸给，途中不跳配方 */
    val recipeSide: Float? = null,
    /** 厚实玻璃的厚度（0 = 标准，1 = 厚实），见 [liquidRecipe] */
    val recipeThick: Float = 1f,
)

/** 面色区每 pt 的像素：贴边以外是低频的，按 2 倍算（3 倍屏上像素数约降到一半），贴边细节在全分辨率的收尾里画 */
private const val FaceResolution = 2f

/** 运动档（[GlassMotion]）：取样每 pt 的 texel、面色每 pt 的像素都减半，金字塔少一级，离屏像素约降到 1/4 */
private const val MotionBackScale = 0.25f

private const val MotionFaceResolution = 1f

/**
 * 运动 / 滚动档最多留几级金字塔。
 *
 * 磨砂配方的级数是被 `bleedBlurPt`（0.28·h ≈ 12pt）和 `bfRadiusPt`（12.8pt）顶上去的：
 * 满分辨率下要 5~6 级，每级一次 record + 一个下采样着色器，再加面色和收尾，
 * 一块磨砂玻璃静态就是 8 个离屏 pass（清晰档只有 3 个）—— 这就是「磨砂比清晰明显卡」的账。
 *
 * 动起来降到 3 级：模糊短一点、粗一点，但页面在飞、底下还压着压暗层，看不出来；
 * 停下后 [GlassMotion] / [GlassScroll] 会回调 refresh，按全级重画一遍。
 * 只影响运动档，静止画面一个像素都不变。
 */
private const val MotionMaxLod = 3

/**
 * 转场开头这段时间内仍然冻结取样（毫秒）。
 *
 * 页面切 Offscreen 缓存那几帧背景源不可靠（第 21~24 轮：玻璃每帧重采 → 撞上没录好的那一帧 → 纯黑块），
 * 所以刚进转场的这一小段不重画，直接用上一帧成品。过了这段背景源已经稳定，恢复实时重采
 * （效果等同列表滚动：玻璃跟着壁纸折射，不再是「贴纸」）。
 *
 * 想退回「整段转场都冻结」的旧行为：把它改成 `Long.MAX_VALUE`。
 */
private const val MotionSettleMs = 90L

/**
 * 一块（一组）液态玻璃，Android 13+。渲染节点：
 * 1. 取样：背后的内容按每 pt [backScale] 个 texel 录进第 0 级（CABackdropLayer.scale = 0.5 的做法），范围是玻璃外扩取样半径；
 * 2. 金字塔：第 1..N 级各录上一级缩小一半，挂 13 点下采样（N 按配方里最粗那路模糊取，clear 一般只要 1 级）；
 * 3. 面色：读 [面色区 | 0..N 级]，挂 [LIQUID_FACE_AGSL]；
 * 4. 收尾：比玻璃大一圈（投影、环形阴影），读 [收尾区 | 面色 | 第 0 级]，挂 [LIQUID_FINISH_AGSL]。
 * 输入没变时效果对象原样复用。[look] 自适应时每 250ms 读一次最小那级算背后亮度，翻转时回调 [onAdapt]
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun Modifier.liquidNode(
    page: Backdrop,
    face: Backdrop,
    frame: (Size, Float) -> LiquidFrame,
    onAdapt: (Boolean?) -> Unit,
    base: Color,
): Modifier = this then LiquidElement(page, face, frame, onAdapt, base)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private data class LiquidElement(
    val page: Backdrop,
    val face: Backdrop,
    val frame: (Size, Float) -> LiquidFrame,
    val onAdapt: (Boolean?) -> Unit,
    /** 取样层先铺的底色（= 页面底色）。见 [LiquidGlassNode.draw] 里取样那段的注释 */
    val base: Color,
) : ModifierNodeElement<LiquidGlassNode>() {
    override fun create(): LiquidGlassNode = LiquidGlassNode(page, face, frame, onAdapt, base)

    override fun update(node: LiquidGlassNode) {
        node.page = page
        node.face = face
        node.frame = frame
        node.onAdapt = onAdapt
        node.base = base
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "liquidGlass"
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class LiquidGlassNode(
    var page: Backdrop,
    var face: Backdrop,
    var frame: (Size, Float) -> LiquidFrame,
    var onAdapt: (Boolean?) -> Unit,
    var base: Color,
) : Modifier.Node(),
    DrawModifierNode,
    GlobalPositionAwareModifierNode,
    LayoutAwareModifierNode,
    CompositionLocalConsumerModifierNode {
    private var canvas: GraphicsLayer? = null
    private val levels = arrayOfNulls<GraphicsLayer>(LiquidMaxLod + 1)
    private val downShaders = arrayOfNulls<RuntimeShader>(LiquidMaxLod + 1)
    private val downEffects = arrayOfNulls<RenderEffect>(LiquidMaxLod + 1)
    private val downSizes = arrayOfNulls<IntSize>(LiquidMaxLod + 1)
    private var clampShader: RuntimeShader? = null
    private var clampKey: Any? = null
    private var faceLayer: GraphicsLayer? = null
    private var finishLayer: GraphicsLayer? = null
    private var faceShader: RuntimeShader? = null
    private var finishShader: RuntimeShader? = null
    private var faceKey: Any? = null
    private var faceEffect: RenderEffect? = null
    private var finishKey: Any? = null
    private var finishEffect: RenderEffect? = null
    private var position: Offset? = null
    // 左上角没动但尺寸变了（字体缩放、窗口变化、布局重排）也必须重画：
    // 形状、取样范围和高光带都是按这个节点的尺寸算的，只比 Offset 会留下拉伸/错位的残影
    private var lastSize: IntSize? = null
    // 上一次排版量到的尺寸。尺寸一变就把整条离屏链作废重录（见 onRemeasured）
    private var laidOut: IntSize? = null

    // 按扫过范围（LiquidFrame.hold）录好的取样和金字塔：范围、分辨率、相对来源的位置都没变就不重录。
    // 不重录时这几个图层的显示列表不变，HWUI 留着它们的离屏纹理；来源自己的内容变了照样顺着引用更新
    private var holdKey: List<Any?>? = null
    private var holdLod = 0

    // 刚体运动判定：上一帧玻璃相对各份来源的位置（见 motionKey）；一样就不重录
    private var relKey: List<Any>? = null
    private val relScratch = ArrayList<Any>(4)

    // 整块在窗口外、这次没画：移动时要按窗口位置重新判断
    private var culled = false

    // 这一帧按运动档画了，运动结束时 GlassMotion 回调它按全分辨率重画
    private var lowered = false
    // 这次转场是什么时候开始的（见 MotionSettleMs）：只在「转场刚开头」那几帧冻结取样
    private var motionSince = 0L
    private val refresh: () -> Unit = {
        lowered = false
        relKey = null
        // 转场刚结束时**错开重画**。
        //
        // 转场期间所有玻璃都冻结了取样（见 onGloballyPositioned），结束时必须各按真实位置重画一次。
        // 一屏二十块在同一帧 invalidate，下一帧要跑八十个离屏 pass —— 这一顿正好落在
        // 「页面刚停稳」这个最显眼的位置，就是「退出动画放完了还卡一下」的来源。
        // 按自己在屏幕上的高度分成四批（每 400px 一批），每块最多多留 3 帧错位，肉眼看不出来。
        val stagger = (((position?.y ?: 0f) / 400f).toInt()).coerceIn(0, 3)
        coroutineScope.launch {
            repeat(stagger) { withFrameNanos { } }
            if (isAttached) invalidateDraw()
        }
    }

    // 头几帧补画（见 warmUp）。换材质 = MochiTheme 的 materials 是 staticCompositionLocalOf，
    // 整棵树重建，每块玻璃都是新节点 —— 第一帧的取样层是带着「背景还没录好」录进去的，
    // 之后又没有东西再喊重画，那一帧就留在屏幕上了。
    private var warmLeft = 3
    private var warmJob: Job? = null
    private var warmRecipe: LiquidRecipe? = null

    /**
     * 新节点的第一次画是「生」的：取样层是这一帧刚录的离屏，而壁纸层的离屏可能到这时候才 record 完，
     * 筛出来的就是一片没有内容的面色。清晰档的面色接近恒等（黑的还是黑的、背景透不出来），看不出来；
     * 磨砂档的面色矩阵要把糊掉的背景提回中性色，于是「没采到东西」被提成一整片发白 ——
     * 清晰切磨砂时那块不收缩的死白块就是这么来的。
     *
     * 它不会自己好：这块玻璃之后没有任何输入变化，没有任何东西再 invalidate，错的那一帧就永久留着。
     * 所以在节点刚出现的几帧里自己再喊两次重画（此时背景层已经录好了），等于给每块新玻璃一次重来的机会。
     * 配方变化（样式 / 清晰档滑杆）也补一次 —— 那同样是「缓存按旧配方录的、背景按新参数采」的换挡点。
     */
    private fun warmUp() {
        if (warmLeft <= 0) return
        // 转场 / 滚动中只补一次。
        //
        // 补画的用处是「背景层还没录好就先画了一帧」时给它一次重来的机会，那件事只需要再画一帧。
        // 连补三帧在动起来的时候是有害的：新进场的页（设置 / 成绩）每块玻璃都在转场头几帧补画，
        // 而转场要等「帧率回稳」才开始动（MochiNavHost 的 awaitFrameSettle），
        // 这三轮补画等于把「点了没反应」那段一直顶到上限（160ms）。
        // 转场结束时 GlassMotion 本来就会让每块玻璃按全分辨率重画一次，兜底还在。
        if (GlassMotion.active && warmLeft <= 2) {
            warmLeft = 0
            return
        }
        warmLeft--
        warmJob?.cancel()
        warmJob = coroutineScope.launch {
            withFrameNanos { }
            if (isAttached) invalidateDraw()
        }
    }

    // 运动快照机制已在第 25 轮整条移除（原 snap / snapKey / snapAlpha / snapAt / lastSnapKey /
    // lastSnapAlpha / snapJob / snapCaptureJob）。原因：转场现在只有开头 MotionSettleMs 冻结、
    // 之后实时重采，贴图会把「实时」中途换回一张旧照片；而且 toImageBitmap() 是无校验的 GPU 回读，
    // 是第 23 轮黑块的来源之一。要恢复请从 git 历史里取。
    private var watching = false
    // 这块玻璃是不是完整画出过一帧。
    // 转场冻结取样（见 onGloballyPositioned）以前拿 `relKey != null` 当「画过」的代理，
    // 但 relKey 记的是「玻璃相对来源的位置」，列表还在滚、页面还在移动时它本来就是 null ——
    // 于是「一边滑一边退出」那一刻冻结失效，每块玻璃每帧重跑整条离屏链，
    // 其中一帧正好撞上页面 Offscreen 缓存建立 → 面色读到没就绪的输入 → 纯黑块。
    private var hasDrawn = false

    // 列表滚动的开始 / 停下：换一次分辨率（clear 玻璃不降，不用重画）
    private var lastClear = false
    private val onScrollChange: () -> Unit = {
        // 转场里**不因为滚动换档**：一边惯性滑一边退出时，这个回调正好落在「页面刚切 Offscreen
        // 缓存」的那几帧上，一喊重画就是一次实时取样链，撞上没就绪的输入就是一块黑的。
        // 转场结束时 GlassMotion 会回调 refresh 按全分辨率重画一次，分辨率档不会漏。
        if (isAttached && !lastClear && !culled && !GlassMotion.active) invalidateDraw()
    }
    private val onMotionBegin: () -> Unit = {
        // 转场开始只做三件事，**一个 draw 都不发**：
        // 1. 登记「运动结束时按全分辨率重画一次」（lowered → refresh）；
        // 2. 记下这次转场的起点（开头 MotionSettleMs 内冻结，之后恢复实时，见 onGloballyPositioned）；
        // 3. 不再补拍快照（第 21 轮那套已删，见上面字段区的注释）。
        //
        // 曾经这里会「有快照就 invalidateDraw 一帧」，那会逼所有磨砂玻璃在转场第一帧重画一遍 ——
        // 而那一帧正是整页 Offscreen 缓存建立、背景源最不可靠的一帧（第 23/24 轮的黑块）。
        if (isAttached && !lowered) {
            lowered = true
            GlassMotion.markLowered(refresh)
        }
        motionSince = SystemClock.uptimeMillis()
    }

    // 自适应
    private var adaptJob: Job? = null
    private var adaptDark: Boolean? = null
    private var smoothed: Float? = null
    private var sampler: LiquidLumaSampler? = null
    private var lumaOuter: android.graphics.Rect? = null
    private var lumaInner: android.graphics.Rect? = null
    private var baseDark = false

    /**
     * 尺寸变了：整条离屏链作废，必须重画。
     *
     * 只靠「尺寸变了 → 脏标记」是不够的：卡片高度是带动画变的（列表增删行），那些帧里外层容器每帧换一次尺寸，
     * 而这一层在某些路径上拿不到 draw 的脏标记 —— 上一次录下的取样 / 面色 / 收尾图层（按旧尺寸录的）就被原样画出来，
     * 卡片底下留一块「没跟上收缩」的玻璃残影（磨砂档里是一片死白）。所以在这里自己喊一次重画。
     */
    override fun onRemeasured(size: IntSize) {
        if (laidOut != null && laidOut != size) {
            holdKey = null
            relKey = null
            // 尺寸变了，旧那张成品按旧尺寸录的，不能再拿去冻结复用
            hasDrawn = false
            if (isAttached) invalidateDraw()
        }
        laidOut = size
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (!page.isCoordinatesDependent && !face.isCoordinatesDependent) return
        val next = coordinates.positionInWindow()
        val nextSize = coordinates.size
        if (next == position && nextSize == lastSize) return
        val sizeChanged = nextSize != lastSize
        position = next
        lastSize = nextSize
        // 转场起点（见 MotionSettleMs）：watcher 只在 count 0→1 时通知，所以这里再兜一次，
        // 免得节点晚一帧才拿到起点、把「开头那几帧」错过去
        if (!GlassMotion.active) motionSince = 0L else if (motionSince == 0L) motionSince = SystemClock.uptimeMillis()
        // 转场期间（GlassMotion）一律冻结取样：位置变了也不重录。
        //
        // 模态转场是整页 0.84→1 的缩放。玻璃跟着页面缩，但它采样的是**钉在根层**的壁纸
        // （LocalWallpaperBackdrop），不跟着缩 —— 两者相对位置每帧都在变，于是下面那条
        // 「刚体运动」判定永远命中不了（motionKey 要求相对位置**完全相等**），
        // 每块玻璃每帧都要重跑 取样 → 金字塔 → 面色 → 收尾。一屏二十块就是八十个离屏 pass，
        // 这正是「进出设置页 / 成绩页那一卡」。
        //
        // 冻结的代价是玻璃里显示的是上一帧的背景。缩放幅度只有 16%，错位最多几个 dp，
        // 而且整页在飞、下层还压着 scrim，看不出来。转场结束 GlassMotion 会回调 refresh
        // 按真实位置重画一次（下面 lowered 那套就是干这个的）。
        //
        // 三个前提：没被 cull（否则下一帧回来要重算）、尺寸没变（形状 / 取样范围 / 图集布局
        // 全按新尺寸算，快路径会漏）、之前完整画过（hasDrawn，首次必须完整画一遍）。
        //
        // 这里**不能**再拿 relKey 当「画过」的代理：列表还在滚 / 页面还在动时，玻璃相对壁纸的位置
        // 每帧都在变，relKey 本来就是 null。以前写成 relKey != null，结果「一边滑一边退出」时
        // 冻结整条失效 —— 每块玻璃每帧重跑取样 → 金字塔 → 面色 → 收尾，撞上 Offscreen 缓存建立
        // 那一帧就是一片纯黑（用户报的「本页还在移动时退出必有黑块」）。
        // 转场冻结只保**开头那一下**：页面刚切 Offscreen 缓存的头几帧，背景源本身也在重录，
        // 这时候每帧重采就是往那一帧的空图上撞（第 21~24 轮查到的纯黑块）。
        // 过了这段就恢复实时：跟列表滚动一模一样，每帧重采一次背景、玻璃始终跟着壁纸折射。
        // 代价是转场中每帧重跑整条链，所以这段窗口要短；出问题把这个常量调回 Long.MAX_VALUE 就退回旧行为。
        val motionFrozen = GlassMotion.active &&
            SystemClock.uptimeMillis() - motionSince < MotionSettleMs
        if (!culled && !sizeChanged && hasDrawn && motionFrozen) {
            if (!lowered) {
                lowered = true
                GlassMotion.markLowered(refresh)
            }
            return
        }
        // 刚体运动：玻璃和它取样的来源在同一个移动的页里（侧推、缩放），相对位置没变，画出来一模一样。
        // 不重录：外面那层的页面缓存（离屏纹理）保持有效，这块玻璃的几个离屏 pass 一个都不用重跑。
        // 尺寸变了必须走完整重画：形状、取样范围都按新尺寸算，刚体快路径只看相对位置，会漏掉这一帧
        if (!culled && !sizeChanged) {
            relScratch.clear()
            if (page.motionKey(coordinates, relScratch) && face.motionKey(coordinates, relScratch)) {
                val prev = relKey
                if (prev != null && prev == relScratch) return
                // 运动中冻结取样：转场期间玻璃相对背景在动（侧推时收起的底栏、一镜到底里被缩放代画的栏），
                // 不重新取样，上一帧的玻璃纹理跟着图层走；这段时间栏在快速滑走 / 被压暗盖住，取样旧一点看不出来。
                // 转场一结束按真实背景重画（GlassMotion 回调 refresh）
                //
                // **这条就是第 25 轮之前「玻璃像贴纸」的真正原因**：转场里玻璃相对壁纸每帧都在变，
                // 于是每帧都走到这里 return —— 开头那段 hasDrawn 冻结放开之后还有它兜着，玻璃照样不动。
                // 现在它和开头那段用同一个窗口：MotionSettleMs 内先冻结（安全），之后放开实时重采。
                if (prev != null && motionFrozen) {
                    if (!lowered) {
                        lowered = true
                        GlassMotion.markLowered(refresh)
                    }
                    return
                }
                relKey = ArrayList(relScratch)
            } else {
                relKey = null
            }
        }
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (size.width < 1f || size.height < 1f) return
        val dens = density
        val f = frame(size, dens)
        val shapes = f.shapes.take(LiquidMaxElements)
        if (shapes.isEmpty()) return
        // 完全透明（转场共享栏里没用上的槽位、淡没了的玻璃）：一个 pass 都不跑
        if (f.alpha <= 0.002f) return
        val look = f.look
        syncAdaptive(look)
        val dark = adaptDark ?: look.dark
        val hMin = (f.recipeSide ?: shapes.minOf { min(it.w0, it.h0) }).coerceAtLeast(1f)
        val recipe = liquidRecipe(look.style, dark, hMin, f.recipeThick, look.tuning)
        // 新节点 / 配方刚换：补画（见 warmUp）
        val prevRecipe = warmRecipe
        if (prevRecipe != null && prevRecipe != recipe) warmLeft = maxOf(warmLeft, 2)
        warmRecipe = recipe
        warmUp()
        val context = requireGraphicsContext()
        val coords = requireLayoutCoordinates()
        val d = Density(dens, fontScale)

        // 出屏剔除：整块（含投影）在窗口外时一个 pass 都不跑；移回来时 onGloballyPositioned 会按窗口位置补画
        if (face.isCoordinatesDependent) {
            val root = currentValueOf(LocalView).rootView
            val pos = coords.positionInWindow()
            position = pos
            val pad = recipe.reach * dens
            culled = root.width > 0 && root.height > 0 &&
                (
                    pos.x - pad >= root.width || pos.y - pad >= root.height ||
                        pos.x + size.width + pad <= 0f || pos.y + size.height + pad <= 0f
                    )
            if (culled) {
                relKey = null
                return
            }
            // 记下这次画的时候玻璃相对各份来源的位置，之后的刚体运动 / 冻结判断都和它比
            relScratch.clear()
            relKey = if (page.motionKey(coords, relScratch) && face.motionKey(coords, relScratch)) ArrayList(relScratch) else null
        }
        // 运动档：只有转场中真的要重画的这块降质（不读成快照依赖，静止的玻璃不会因为转场开始被拉来重录）；
        // clear 玻璃几乎不模糊，降了看得出，不降
        val moving = GlassMotion.active && !recipe.clear
        if (moving && !lowered) {
            lowered = true
            GlassMotion.markLowered(refresh)
        }
        // 列表在滚：背后内容每帧都变，整条离屏链每帧都要重跑，同样按运动档画；停下时 GlassScroll 回调重画
        lastClear = recipe.clear
        val scrollLow = GlassScroll.active && !recipe.clear
        val low = moving || scrollLow
        val faceRes = if (low) MotionFaceResolution else FaceResolution

        // 形状的外包框（pt）
        var x0 = Float.MAX_VALUE
        var y0 = Float.MAX_VALUE
        var x1 = -Float.MAX_VALUE
        var y1 = -Float.MAX_VALUE
        for (s in shapes) {
            x0 = min(x0, s.cx - s.hw)
            y0 = min(y0, s.cy - s.hh)
            x1 = max(x1, s.cx + s.hw)
            y1 = max(y1, s.cy + s.hh)
        }
        // 光滑并集在两块相接处会鼓出外包框（最多半径的 1/4，水滴贴着托盘边时鼓在边外）：
        // 面色、收尾都按外包框录，不放大的话鼓出去那截没有面色，画成一道黑弧
        val bulge = shapes.maxOf { it.k } / 4f
        if (bulge > 0f) {
            x0 -= bulge
            y0 -= bulge
            x1 += bulge
            y1 += bulge
        }

        // 快照贴图整条停用（第 25 轮）。
        //
        // 现在转场只有开头 MotionSettleMs 冻结、之后恢复实时重采，贴图只会把「实时」中途换回一张
        // 旧照片；而这张旧照片还是 GPU 回读来的，是第 23 轮黑块的来源之一。字段留着只为回滚。
        // 原来这里还有一次 GlassMotion.begin 的补拍，也已停（见 onMotionBegin）。
        if (!watching) {
            GlassMotion.watch(onMotionBegin)
            GlassScroll.watch(onScrollChange)
            watching = true
        }

        // 1. 取样：第 0 级覆盖外包框外扩取样半径，按 2^N 对齐（每级正好减半）
        //    网页版整页都是背景，取样半径不设上限；这里只录到窗口边（纯色画布录到节点边），再往外由 LIQUID_CLAMP 重复边上像素
        val bs = dens * (if (low) MotionBackScale else 0.5f)
        val margin = recipe.sampleReach()
        val bounds = sourceBounds(dens)
        // 取样范围：形状的外包框；给了扫过范围就并上它（开合途中范围不变，取样不用重录）
        val hold = f.hold
        val hx0 = if (hold == null) x0 else min(x0, hold.left)
        val hy0 = if (hold == null) y0 else min(y0, hold.top)
        val hx1 = if (hold == null) x1 else max(x1, hold.right)
        val hy1 = if (hold == null) y1 else max(y1, hold.bottom)
        val originX = max(hx0 - margin, min(bounds.left, hx0))
        val originY = max(hy0 - margin, min(bounds.top, hy0))
        val endX = min(hx1 + margin, max(bounds.right, hx1))
        val endY = min(hy1 + margin, max(bounds.bottom, hy1))
        val validW = ceil((endX - originX) * bs)
        val validH = ceil((endY - originY) * bs)
        // 扫过范围里形状变小时配方要的级数可能变少：多留几级不碍事（着色器按半径取级、夹到 uMaxLod），不为这个重录
        val nextHoldKey: List<Any?>? = if (hold == null) {
            null
        } else {
            listOf(originX, originY, validW, validH, bs, relKey, position, if (face.isCoordinatesDependent) null else size)
        }
        val wantLod = neededLod(recipe, bs, if (low) MotionMaxLod else LiquidMaxLod)
        val keepSampling = nextHoldKey != null && nextHoldKey == holdKey && levels[0] != null && wantLod <= holdLod
        val maxLod = if (keepSampling) holdLod else wantLod
        val align = 1 shl maxLod
        val bw = alignUp(validW.toInt(), align)
        val bh = alignUp(validH.toInt(), align)
        val l0 = levels[0] ?: context.createGraphicsLayer().also {
            it.clip = true
            levels[0] = it
        }
        if (!keepSampling) {
            val drawSource = sourceDrawer(face, d, coords, context)
            l0.record(d, layoutDirection, IntSize(bw, bh)) {
                // **取样层先铺一层不透明底色。**
                //
                // 收尾着色器把 alpha 钉成 1（LiquidShaders.kt: res = float4(rgb, 1.0)），所以取样层
                // 只要有一块是半透明的，那一块就会被放大成「黑色 + 半透明图案」—— 手测截图里
                // 「黑块里还能看见壁纸的波纹、波纹是暗的」就是 premultiplied 的半透明内容被
                // alpha=1 硬拉直的结果。转场开始那几帧，页面背景源可能只录到图案、没录到底色
                // （rememberMochiBackdrop 的 onDraw 里那次 drawRect），大块玻璃最容易撞上。
                // 这里补一层页面底色：正常帧完全看不见（被取样内容盖住），出问题的那一帧
                // 退化成一块纯色玻璃，而不是黑块。
                drawRect(base, topLeft = Offset.Zero, size = Size(bw.toFloat(), bh.toFloat()))
                scale(bs / dens, bs / dens, Offset.Zero) {
                    translate(-originX * dens, -originY * dens) { drawSource() }
                }
            }
            holdKey = nextHoldKey
            holdLod = maxLod
        }
        val nextClampKey = listOf(validW, validH, bw, bh)
        if (nextClampKey != clampKey) {
            if (validW < bw || validH < bh) {
                val sh = clampShader ?: RuntimeShader(LIQUID_CLAMP_AGSL).also { clampShader = it }
                sh.setFloatUniform("uValid", 0f, 0f, validW, validH)
                l0.renderEffect = RenderEffect.createRuntimeShaderEffect(sh, "content").asComposeRenderEffect()
            } else {
                l0.renderEffect = null
            }
            clampKey = nextClampKey
        }
        // 2. 金字塔
        for (i in 1..maxLod) {
            val sz = IntSize(bw shr i, bh shr i)
            val layer = levels[i] ?: context.createGraphicsLayer().also {
                it.clip = true
                levels[i] = it
            }
            val prev = levels[i - 1]!!
            if (!keepSampling) layer.record(d, layoutDirection, sz) { scale(0.5f, 0.5f, Offset.Zero) { drawLayer(prev) } }
            if (downSizes[i] != sz) {
                val sh = downShaders[i] ?: RuntimeShader(LIQUID_DOWN_AGSL).also { downShaders[i] = it }
                sh.setFloatUniform("uSize", sz.width.toFloat(), sz.height.toFloat())
                downEffects[i] = RenderEffect.createRuntimeShaderEffect(sh, "content")
                layer.renderEffect = downEffects[i]!!.asComposeRenderEffect()
                downSizes[i] = sz
            }
        }

        // 3. 面色
        val facePad = 1.5f
        val faceOriginX = x0 - facePad
        val faceOriginY = y0 - facePad
        val faceW = ceil((x1 - x0 + facePad * 2f) * faceRes).toInt()
        val faceH = ceil((y1 - y0 + facePad * 2f) * faceRes).toInt()
        var laneWidth = faceW
        for (i in 0..maxLod) laneWidth += (bw shr i) + 2
        val atlasSize = IntSize(laneWidth, max(faceH, bh))
        val fl = faceLayer ?: context.createGraphicsLayer().also {
            it.clip = true
            faceLayer = it
        }
        fl.record(d, layoutDirection, atlasSize) {
            var x = faceW.toFloat()
            for (i in 0..maxLod) {
                val layer = levels[i]!!
                translate(x, 0f) { drawLayer(layer) }
                x += (bw shr i) + 2
            }
        }
        val shapeKey = shapes.map { listOf(it.cx, it.cy, it.hw, it.hh, it.r, it.k) }
        val common = CommonUniforms(shapes, faceW.toFloat(), bw, bh, originX, originY, bs, maxLod, recipe.clear, x0, y0, x1, y1)
        val nextFaceKey = listOf(recipe, shapeKey, faceW, faceH, bw, bh, originX, originY, maxLod, faceRes)
        if (nextFaceKey != faceKey) {
            val sh = faceShader ?: RuntimeShader(LIQUID_FACE_AGSL).also { faceShader = it }
            common.apply(sh)
            sh.faceUniforms(recipe, bs, faceRes, faceOriginX, faceOriginY, faceW.toFloat())
            faceEffect = RenderEffect.createRuntimeShaderEffect(sh, "content")
            fl.renderEffect = faceEffect!!.asComposeRenderEffect()
            faceKey = nextFaceKey
        }

        // 4. 收尾
        val reach = recipe.reach
        val fx0 = x0 - reach
        val fy0 = y0 - reach
        val finW = ceil((x1 - x0 + reach * 2f) * dens).toInt()
        val finH = ceil((y1 - y0 + reach * 2f) * dens).toInt()
        val faceX = finW + 2
        val l0X = faceX + faceW + 2
        val finishSize = IntSize(l0X + bw, max(finH, max(faceH, bh)))
        val out = finishLayer ?: context.createGraphicsLayer().also {
            it.clip = true
            finishLayer = it
        }
        out.record(d, layoutDirection, finishSize) {
            translate(faceX.toFloat(), 0f) {
                clipRect(0f, 0f, faceW.toFloat(), faceH.toFloat()) { drawLayer(fl) }
            }
            translate(l0X.toFloat(), 0f) { drawLayer(l0) }
        }
        val finishCommon = CommonUniforms(shapes, l0X.toFloat(), bw, bh, originX, originY, bs, maxLod, recipe.clear, x0, y0, x1, y1)
        val p = f.press
        val nextFinishKey = listOf(
            recipe, shapeKey, finW, finH, faceW, bw, bh, originX, originY, look.tint ?: Unit, f.alpha, f.shadow,
            if (p == null) Unit else listOf(p.b, p.g, p.x, p.y, p.sigma), dens, faceRes,
        )
        if (nextFinishKey != finishKey) {
            val sh = finishShader ?: RuntimeShader(LIQUID_FINISH_AGSL).also { finishShader = it }
            finishCommon.apply(sh)
            sh.finishUniforms(
                recipe, look, dens, fx0, fy0, finW.toFloat(), faceX.toFloat(), faceOriginX, faceOriginY, shapes, p, f, faceRes,
            )
            finishEffect = RenderEffect.createRuntimeShaderEffect(sh, "content")
            out.renderEffect = finishEffect!!.asComposeRenderEffect()
            finishKey = nextFinishKey
        }
        translate(fx0 * dens, fy0 * dens) {
            clipRect(0f, 0f, finW.toFloat(), finH.toFloat()) { drawLayer(out) }
        }
        // 完整画出过一帧了：转场开头那几帧可以据此冻结（见 onGloballyPositioned）
        hasDrawn = true

        // 自适应取样：窗口里玻璃外扩 max(16, .35h) 的范围，只算玻璃外面那圈
        if (look.adaptive) {
            val m = max(16f, 0.35f * hMin)
            val pos = position ?: coords.positionInWindow()
            fun r(l: Float, t: Float, rr: Float, b: Float) = android.graphics.Rect(
                (pos.x + l * dens).roundToInt(),
                (pos.y + t * dens).roundToInt(),
                (pos.x + rr * dens).roundToInt(),
                (pos.y + b * dens).roundToInt(),
            )
            lumaOuter = r(x0 - m, y0 - m, x1 + m, y1 + m)
            lumaInner = r(x0, y0, x1, y1)
        }
    }

    /**
     * 背景有内容的范围（本节点坐标，pt）：跟随位置的来源是整个窗口，纯色画布这类按节点尺寸铺的来源是节点本身
     */
    private fun DrawScope.sourceBounds(dens: Float): Rect {
        if (!face.isCoordinatesDependent) return Rect(0f, 0f, size.width / dens, size.height / dens)
        val root = currentValueOf(LocalView).rootView
        val pos = position ?: requireLayoutCoordinates().positionInWindow()
        if (root.width <= 0 || root.height <= 0) return Rect(-1e5f, -1e5f, 1e5f, 1e5f)
        return Rect(-pos.x / dens, -pos.y / dens, (root.width - pos.x) / dens, (root.height - pos.y) / dens)
    }

    /** 配方里最粗那路模糊要到第几级；[cap] 是上限（运动档给 [MotionMaxLod]，少几级就少几个 pass） */
    private fun neededLod(r: LiquidRecipe, bs: Float, cap: Int = LiquidMaxLod): Int {
        fun lod(radius: Float) = if (radius <= 0f) 0f else max(0f, log2(if (radius < 2f) radius * 0.5f + 1f else radius))
        val need = maxOf(lod(r.blurPt * bs * (r.blurAlpha[0].coerceAtLeast(1f))), lod(r.bleedBlurPt * bs), lod(r.bfRadiusPt * bs) + 1f)
        return ceil(need).toInt().coerceIn(1, cap)
    }

    private fun alignUp(v: Int, a: Int) = ((v.coerceAtLeast(a) + a - 1) / a) * a

    private fun DrawScope.sourceDrawer(
        backdrop: Backdrop,
        d: Density,
        coords: LayoutCoordinates,
        context: GraphicsContext,
    ): DrawScope.() -> Unit {
        if (backdrop.isCoordinatesDependent) return { with(backdrop) { drawBackdrop(d, coords, null) } }
        // 纯色画布这类按当前画布尺寸铺的来源：先按节点尺寸录一层
        val layer = canvas ?: context.createGraphicsLayer().also { canvas = it }
        layer.record(d, layoutDirection, IntSize(ceil(size.width).toInt(), ceil(size.height).toInt())) {
            with(backdrop) { drawBackdrop(d, coords, null) }
        }
        return { drawLayer(layer) }
    }

    /** 自适应：网页版 adapt.sample()，每 250ms 一次 */
    private fun syncAdaptive(look: LiquidLook) {
        baseDark = look.dark
        if (!look.adaptive) {
            adaptJob?.cancel()
            adaptJob = null
            if (adaptDark != null) {
                adaptDark = null
                onAdapt(null)
            }
            return
        }
        if (adaptJob?.isActive == true) return
        adaptJob = coroutineScope.launch {
            val sampler = sampler ?: LiquidLumaSampler().also { sampler = it }
            while (isActive) {
                delay(250)
                // 转场中不回读：PixelCopy 要等这一帧画完再拷，正在掉帧的时候只会更卡；背后亮度停下来再判断
                if (GlassMotion.active) continue
                val outer = lumaOuter ?: continue
                val inner = lumaInner ?: continue
                sampler.request(currentValueOf(LocalView), outer, inner)
                val luma = sampler.luma ?: continue
                val prev = smoothed
                val sm = if (prev == null) luma else 0.3f * prev + 0.7f * luma
                smoothed = sm
                val q = if (sm <= 0f) 0f else (min(sm, 1f) * 32f).roundToInt() / 32f
                val cur = adaptDark ?: baseDark
                val (lo, hi) = if (baseDark) 0.7f to 0.9f else 0.1f to 0.3f
                val next = if (q < lo) {
                    true
                } else if (q > hi) {
                    false
                } else {
                    cur
                }
                if (next != cur) {
                    adaptDark = if (next == baseDark) null else next
                    onAdapt(adaptDark)
                    invalidateDraw()
                }
            }
        }
    }

    override fun onDetach() {
        GlassMotion.forget(refresh)
        GlassMotion.unwatch(onMotionBegin)
        GlassScroll.unwatch(onScrollChange)
        watching = false
        warmJob?.cancel()
        warmJob = null
        lowered = false
        hasDrawn = false
        motionSince = 0L
        relKey = null
        culled = false
        position = null
        lastSize = null
        laidOut = null
        adaptJob?.cancel()
        adaptJob = null
        val context = requireGraphicsContext()
        (listOfNotNull(canvas, faceLayer, finishLayer) + levels.filterNotNull()).forEach { context.releaseGraphicsLayer(it) }
        canvas = null
        levels.fill(null)
        downSizes.fill(null)
        downEffects.fill(null)
        faceLayer = null
        finishLayer = null
        faceKey = null
        faceEffect = null
        finishKey = null
        finishEffect = null
        position = null
        smoothed = null
        warmRecipe = null
        warmLeft = 3
        if (adaptDark != null) {
            adaptDark = null
            onAdapt(null)
        }
    }
}

/** 两段着色器共用的 uniform：形状、金字塔布局、clear 的取样夹紧 */
private class CommonUniforms(
    val shapes: List<LiquidShape>,
    val lane0X: Float,
    val bw: Int,
    val bh: Int,
    val originX: Float,
    val originY: Float,
    val bs: Float,
    val maxLod: Int,
    val clear: Boolean,
    val x0: Float,
    val y0: Float,
    val x1: Float,
    val y1: Float,
) {
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun apply(sh: RuntimeShader) {
        val el = FloatArray(LiquidMaxElements * 4)
        val er = FloatArray(LiquidMaxElements * 4)
        shapes.forEachIndexed { i, s ->
            el[i * 4] = s.cx
            el[i * 4 + 1] = s.cy
            el[i * 4 + 2] = s.hw
            el[i * 4 + 3] = s.hh
            val k = cornerK(s.hw, s.hh, min(s.r, min(s.hw, s.hh)))
            er[i * 4] = k[0]
            er[i * 4 + 1] = k[1]
            er[i * 4 + 2] = k[2]
            er[i * 4 + 3] = s.k
        }
        sh.setFloatUniform("uCount", shapes.size.toFloat())
        sh.setFloatUniform("uEl", el)
        sh.setFloatUniform("uElR", er)
        sh.setFloatUniform("uLane0X", lane0X)
        sh.setFloatUniform("uBackSize", bw.toFloat(), bh.toFloat())
        sh.setFloatUniform("uBackOrigin", originX, originY)
        sh.setFloatUniform("uBackScale", bs)
        sh.setFloatUniform("uMaxLod", maxLod.toFloat())
        sh.setFloatUniform("uCap", (x0 - originX) * bs, (y0 - originY) * bs, (x1 - originX) * bs, (y1 - originY) * bs)
        sh.setFloatUniform("uCapOn", if (clear) 1f else 0f)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun RuntimeShader.matrix(prefix: String, m: Matrix34) {
    for (i in 0..2) setFloatUniform("$prefix$i", m[i * 4], m[i * 4 + 1], m[i * 4 + 2], m[i * 4 + 3])
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun RuntimeShader.faceUniforms(r: LiquidRecipe, bs: Float, res: Float, ox: Float, oy: Float, faceW: Float) {
    setFloatUniform("uFaceRes", res)
    setFloatUniform("uFaceOrigin", ox, oy)
    setFloatUniform("uFaceW", faceW)
    setFloatUniform("uInnerAmt", r.innerAmt)
    setFloatUniform("uInnerInvH", r.innerInvH)
    setFloatUniform("uOuterAmt", r.outerAmt)
    setFloatUniform("uOuterInvH", r.outerInvH)
    setFloatUniform("uRefrOpacity", r.refrOpacity)
    setFloatUniform("uBlurRadius", r.blurPt * bs)
    setFloatUniform("uBlurAlpha", r.blurAlpha)
    setFloatUniform("uBlurDist", r.blurDist)
    setFloatUniform("uBleedAmt", r.bleedAmt)
    setFloatUniform("uBleedInvH", r.bleedInvH)
    setFloatUniform("uBleedBlur", r.bleedBlurPt * bs)
    setFloatUniform("uBleedOpacity", r.bleedOpacity)
    setFloatUniform("uBleedDarken", r.bleedDarken)
    matrix("uBleed", r.bleed)
    setFloatUniform("uBF", r.bfRadiusPt * bs, r.bfDarken, r.bfLighten, r.bfNormal)
    setFloatUniform("uBFEnabled", r.bfEnabled)
    matrix("uFace", r.face)
    setFloatUniform("uLumaComp", r.lumaComp)
    setFloatUniform("uDispersion", r.dispersion)
    setFloatUniform("uLens", r.lens)
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun RuntimeShader.finishUniforms(
    r: LiquidRecipe,
    look: LiquidLook,
    dens: Float,
    fx0: Float,
    fy0: Float,
    finW: Float,
    faceX: Float,
    faceOx: Float,
    faceOy: Float,
    shapes: List<LiquidShape>,
    press: LiquidPressFrame?,
    f: LiquidFrame,
    faceRes: Float,
) {
    setFloatUniform("uDensity", dens)
    setFloatUniform("uFinishOrigin", fx0, fy0)
    setFloatUniform("uFinishW", finW)
    setFloatUniform("uFaceX", faceX)
    setFloatUniform("uFaceRes", faceRes)
    setFloatUniform("uFaceOrigin", faceOx, faceOy)
    setFloatUniform("uFaceOn", 1f)
    setFloatUniform("uShInvR", 1f / r.shadowRadius)
    setFloatUniform("uShOpacity", r.shadowOpacity * f.shadow.coerceIn(0f, 1f))
    setFloatUniform("uRingOpacity", r.ringOpacity * f.shadow.coerceIn(0f, 1f))
    setFloatUniform("uKFSpread", r.kfSpread)
    setFloatUniform("uKFAmount", r.kfAmount)
    setFloatUniform("uKFBias", r.kfBias)
    matrix("uFace", r.face)
    setFloatUniform("uFaceMatOn", 1f)
    setFloatUniform("uLumaComp", r.lumaComp)
    setFloatUniform("uClampLimit", r.clampLimit)
    setFloatUniform("uHL", r.highlight)
    setFloatUniform("uHLAmt", r.hlAmount)
    setFloatUniform("uHLBand", r.hlBand)
    matrix("uHLM", r.highlightMatrix)
    setFloatUniform("uHLOval", r.highlightOval)
    // 光源方向：基础角来自配方；按下时朝触点偏最多 60°，形成「光跟着手指走」。
    // 角度 0..1 → 0..2π；atan2 的结果换算回 0..1。只在有按压时算，避免每帧无谓开销
    var angle = r.lightAngle
    if (press != null && shapes.isNotEmpty()) {
        val s = shapes[0]
        val dx = press.x - s.cx
        val dy = press.y - s.cy
        if (dx * dx + dy * dy > 1f) {
            val at = (kotlin.math.atan2(dy.toDouble(), dx.toDouble()) / (2.0 * Math.PI) + 1.0).toFloat() % 1f
            // 和基础角按最短弧混合 0.6
            var diff = at - angle
            if (diff > 0.5f) diff -= 1f
            if (diff < -0.5f) diff += 1f
            angle = (angle + diff * 0.6f + 1f) % 1f
        }
    }
    setFloatUniform("uLightAngle", angle)
    setFloatUniform("uRipple", r.ripple)
    val tint = look.tint
    if (tint != null && tint.alpha > 0f) {
        setFloatUniform("uTintA", tint.alpha)
        matrix("uTM", liquidTintMatrix(tint.red, tint.green, tint.blue, !r.clear && r.dark))
    } else {
        setFloatUniform("uTintA", 0f)
        matrix("uTM", FloatArray(12))
    }
    setFloatUniform("uTintGrow", r.tintGrow)
    setFloatUniform("uTintOn", FloatArray(LiquidMaxElements) { if (it < shapes.size) 1f else 0f })
    val pr = FloatArray(LiquidMaxElements * 4)
    val ps = FloatArray(LiquidMaxElements) { 1f }
    if (press != null && press.b + press.g > 1e-4f) {
        // 光晕落在手指所在的那一块（离中心最近的）
        val i =
            shapes.indices.minByOrNull {
                val s = shapes[it]
                (s.cx - press.x) * (s.cx - press.x) + (s.cy - press.y) * (s.cy - press.y)
            }
                ?: 0
        pr[i * 4] = press.b
        pr[i * 4 + 1] = press.g
        pr[i * 4 + 2] = press.x
        pr[i * 4 + 3] = press.y
        ps[i] = press.sigma.coerceAtLeast(0.01f)
        setFloatUniform("uPrOn", 1f)
    } else {
        setFloatUniform("uPrOn", 0f)
    }
    setFloatUniform("uPr", pr)
    setFloatUniform("uPrS", ps)
    setFloatUniform("uFade", f.alpha.coerceIn(0f, 1f))
    setFloatUniform("uSolidOn", 0f)
    setFloatUniform("uSolid", 0f, 0f, 0f, 0f)
}
