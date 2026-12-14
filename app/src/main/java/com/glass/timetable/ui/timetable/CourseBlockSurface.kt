package com.glass.timetable.ui.timetable

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.data.CourseColors
import com.glass.timetable.data.GridStyle
import com.glass.timetable.data.entity.Course
import com.glass.timetable.ui.theme.LocalClearTuning
import com.glass.timetable.ui.theme.glassStyleFor
import com.glass.timetable.ui.theme.LocalGlassStrength
import com.glass.timetable.ui.theme.LocalWallpaperBackdrop
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.MochiGlassSurface
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiTheme

/**
 * 课程块外观：真实课表与设置页预览共用同一份绘制代码，
 * 避免出现「设置里好看、课表里不一样」的两套样式。
 *
 * 结构参照拾光 CourseBlock：底色 = 颜色池颜色 × 不透明度，边框按 无/实线/虚线 三态，
 * 文字支持水平/垂直居中、隐藏教师/地点、去掉 @。
 *
 * 底色是液态玻璃：采样根层壁纸 backdrop，课程色只作为薄薄一层着色膜，
 * 顶部 3dp 色条保留实色，保证课程在玻璃上依然一眼可辨。
 */
@Composable
fun CourseBlockSurface(
    course: Course,
    style: GridStyle,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    span: Int = 1,
    adjusted: Boolean = false,
    lifted: Boolean = false,
    startTime: String? = null,
    interactionSource: InteractionSource? = null,
) {
    val colors = MochiTheme.colorScheme
    val tint = CourseColors.displayTint(course, style, isDark, mono = colors.primary)
    val a = (style.alpha / 100f) * CourseColors.alphaFactor(style)
    val s = (style.fontScale / 100f).coerceIn(0.5f, 2f)
    val shape = RoundedCornerShape(style.corner.dp)
    val textColor = style.courseTextColor?.let { Color(it) } ?: colors.onSurface
    val subColor = style.courseTextColor?.let { Color(it).copy(alpha = 0.72f) } ?: colors.onSurfaceVariant
    val glassStrength = LocalGlassStrength.current

    // 拾起 / 放下做成一次「软」的状态切换：边框、内边距一起走。以前是三处瞬变叠在一起
    // （2dp 主色框啪地出现、内边距 4→15dp、玻璃 Regular→Thick），长按抬起那一下像被切了一刀。
    // 玻璃厚度没法插值 —— Regular / Thick 是两套配方（模糊半径、图集布局全不同），
    // 只能在到位时换；边框和内边距的过渡正好把这一跳盖住。
    //
    // ζ=0.78 / MediumLow：阻尼比按压缩放（ζ=0.32）大得多 —— 拾起是一个「状态」，
    // 弹过头会显得块在抖；按下才是该弹的那一下。
    val liftT by animateFloatAsState(
        targetValue = if (lifted) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "lift",
    )

    // style 边框（样式页配的那圈）和「拾起」边框是两层，不互相替换：
    // 拾起边框从 0 长起来、放下缩回去，底下的 style 边框一直都在 ——
    // 写成 `when (lifted -> …)` 的话，放下的瞬间 style 边框会先消失一下再回来。
    // 宽度和透明度一起从 0 长起来，所以不需要给宽度设最小值兜底（0.04dp 的框本来就看不见）。
    val styleBorder = when {
        style.border == 1 -> Modifier.border(1.dp, tint.copy(alpha = (0.55f * a).coerceAtMost(1f)), shape)
        style.border == 2 -> Modifier.drawBehind {
            val stroke = 1.dp.toPx()
            drawOutline(
                outline = shape.createOutline(size, layoutDirection, this),
                color = tint.copy(alpha = (0.55f * a).coerceAtMost(1f)),
                style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))),
            )
        }
        else -> Modifier
    }
    val borderModifier = styleBorder.then(
        if (liftT > 0.005f) {
            Modifier.border(2.dp * liftT, colors.primary.copy(alpha = liftT), shape)
        } else {
            Modifier
        },
    )

    // 内侧上缘的折射亮线：iOS 26 玻璃最容易被认出来的特征。
    // 没有它，玻璃在平滑背景上就是一块"有色半透明塑料"。
    // 上缘一条强高光（光从上面进来），下缘一条很淡的反向反射（玻璃有厚度才会在底边留一道光），
    // 两条叠起来才像一块有体积的玻璃；只画上缘的话，块看着还是"纸片"。
    //
    // **只在玻璃开着时画**。这条边光就是「液态玻璃」的视觉签名：
    // 之前无论开关都画，于是关掉液态玻璃之后课程块看上去还是一块玻璃
    // （用户反馈「关了玻璃课程块还是玻璃效果」）—— 块上剩下的唯一玻璃特征就是它。
    // 关掉之后是干净的实色块：色膜 + 顶部色条，没有任何高光。
    //
    // 用 drawWithCache 而不是 drawWithContent：两段渐变 Brush 和 outline 都按 size 算，
    // 放在 cache 块里只有尺寸变了才重建。drawWithContent 的写法里这四五个对象是**每次重绘**
    // 都新建一遍 —— 一屏十几块、滑起来每帧都在画，就是一笔白白的分配和 GC。
    val rim = if (glassStrength > 0) {
        Modifier.drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val topStroke = Stroke(width = 1.6.dp.toPx())
            val bottomStroke = Stroke(width = 1.2.dp.toPx())
            val topBrush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.86f), Color.Transparent),
                endY = size.height * 0.62f,
            )
            val bottomBrush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.18f)),
                startY = size.height * 0.72f,
            )
            onDrawWithContent {
                drawContent()
                // 上缘一条强高光（光从上面进来）
                drawOutline(outline, topBrush, style = topStroke)
                // 下缘一条很淡的反向反射（玻璃有厚度才会在底边留一道光）
                drawOutline(outline, bottomBrush, style = bottomStroke)
            }
        }
    } else {
        Modifier
    }

    // 深色模式下颜色池本身是暗色，再叠在暗背景上会整块糊掉，
    // 提亮一点让玻璃有自己的亮度（iOS 深色模式的彩色玻璃也是亮的，不是暗的）。
    // 0.10 就够：0.22 会把饱和色又洗回粉彩，一屏看过去没有分量。
    val glassTint = if (isDark) lerp(tint, Color.White, 0.10f) else tint
    // 课程颜色**只由这一层色膜表达**，玻璃只负责折射和模糊。
    //
    // 之前颜色由三处共同决定：玻璃 tint（0.20~0.94）、冻结时 fallback（0.34~0.98）、
    // 以及色膜（0.03~0.22）。三套公式各自调过、互相补偿，结果是同一块课在
    // 「翻周（backdrop=null 走 fallback）」和「停下（走 AGSL 着色器）」两种状态下颜色对不上：
    // 翻周时 fallback 0.98 近乎实心，停下后玻璃把背景提亮 90% 再做染色矩阵，颜色被冲淡。
    // 更糟的是 Mochi 在 Android 12 以下不跑着色器、永远画 fallback，
    // 所以这个问题只在 Android 12+ 出现 —— 同一份代码，不同机型看到两种颜色。
    //
    // 现在把染色从玻璃里摘掉（tint = null），颜色只留色膜一层，
    // fallback 设成透明（不再叠第二层色）。冻结与非冻结画的是同一层色膜，
    // 剩下的差别只有「色膜底下是页面背景还是提亮后的玻璃」，色膜越厚差别越小。
    // 上限留 0.94 而不是 1.0：色膜再厚就把玻璃的模糊和折射全盖住了，
    // 剩下 6% 刚好够透出一点壁纸，也不会让两态的基底差异（页面背景 vs 提亮后的玻璃）看出来。
    //
    // 试过把上限降到 0.88 让玻璃多透出来一些（想要更明显的折射），量下来颜色饱和度从
    // 保留 93% 掉到 78~84% —— 玻璃那层对背景做了「提亮 + 去饱和」的面色矩阵，
    // 透出来越多，课程色被冲得越淡，等于把刚修好的问题又放回来一半。所以厚度不动，
    // 折射感改由「上缘强高光 + 下缘淡反射」这两条边光来表达。
    val filmAlpha = (0.18f + 0.76f * a).coerceIn(0f, 0.94f)

    // 按压缩放 + 松手回弹：液态玻璃的「软」有一半来自这个 ——
    // 手指按下去块会缩一圈，抬手用低阻尼弹簧弹回并过冲一点，是「果冻回弹」而不是「线性弹回」。
    //
    // 参数按「要一眼看得出」调，不是按「真实物理」调：
    // 缩放 0.94（缩 6%，一屏十几块同时看也明显）、ζ=0.32 让它弹回来时过冲约 3%、
    // 刚度用 Medium 而不是 MediumLow —— 前者 1500、后者 400，MediumLow 的回弹慢到像没弹。
    // 缩放走 graphicsLayer，玻璃的着色器只画一次，每帧只做一次图层变换，不重新跑 AGSL。
    //
    // 手势在这里自己盯：用 Initial 阶段旁听、不消费任何事件，所以 WeekGrid 那套
    // 「长按抬起 + 拖动 + 点开详情」的手势完全不受影响，也不需要把按下状态从外面传进来。
    // 抬手放在 finally 里，手势被取消（翻周、块被移除）时光晕不会卡在亮着。
    // 外部传进来的只读源没法往里发事件，这里要能自己发（按下 / 抬手），
    // 所以只要可变的那一种；不传就自己建一个。
    val fallbackSource = remember { MutableInteractionSource() }
    val pressSource: MutableInteractionSource = interactionSource as? MutableInteractionSource ?: fallbackSource
    val pressScale = remember { Animatable(1f) }
    val pressed = pressSource.collectIsPressedAsState().value
    LaunchedEffect(pressed) {
        pressScale.animateTo(
            if (pressed) 0.94f else 1f,
            spring(dampingRatio = 0.32f, stiffness = Spring.StiffnessMedium),
        )
    }
    val pressInput = Modifier.pointerInput(pressSource) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val press = PressInteraction.Press(down.position)
            pressSource.tryEmit(press)
            try {
                // 只等手指离开，不看位移、不判断方向：缩放在按下那一刻就该压下去，
                // 之后无论是滑走、抬起还是被长按接管，都只等它松手。
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                }
            } finally {
                pressSource.tryEmit(PressInteraction.Release(press))
            }
        }
    }

    val tuning = LocalClearTuning.current
    val material = remember(lifted, glassStrength, tuning) {
        MochiGlass(
            // 磨砂档：常态 Regular（8pt），拿起来时换成厚玻璃（16pt）加强层次。
            // 十几块常态全 Thick 会多跑一层全分辨率收尾、滑动掉帧，所以只在「拿起」这种
            // 单块场景才加厚。清晰档一律 Clear，拿起来也不加厚——忽然糊一下会很突兀。
            style = if (lifted && glassStrength >= 2) MochiGlassStyle.Thick else glassStyleFor(glassStrength),
            clearTuning = tuning,
            // 不染色：留着 tint 会重新引入按背景亮度插值的 vibrantColorMatrix，
            // 浅色壁纸下又被冲淡，等于回到老问题。颜色统一交给下面的色膜。
            tint = null,
            // 冻结期（backdrop=null 走纯色分支）必须透明：色已经由色膜画了，
            // 这里再上一次色就是叠两层，翻周时会比停下深一档。
            fallback = Color.Transparent,
            // 自适应亮度要每 250ms 做一次 PixelCopy，一屏十几块就是每秒几十次截图，
            // 课表滑动会直接卡死；块上的文字对比度靠色膜和色条保证即可。
            adaptive = false,
        )
    }
    val pinnedBackdrop = LocalWallpaperBackdrop.current

    // 唯一的颜色层。玻璃本身不染色，这里直接按滑杆给不透明度：
    // 滑到 30% 是真能透出壁纸的薄色，滑到 100% 是接近实心的块，中间线性可感。
    // 不用 `tint` 而用 `glassTint`：深色模式下那 10% 的提亮要一起带上，
    // 否则色膜会和边框、色条（都用 glassTint 提亮过）对不上。
    //
    // 玻璃开着时色膜按上浅下深走一道极缓的渐变：平均颜色不变，但块有了「厚度」。
    // **玻璃关掉时改成纯色平涂**：没有边光、没有阴影，再留着上下渐变就还是一块「有体积的玻璃」。
    // 玻璃开 / 关的颜色本身一致（同一层色膜同一档不透明度）——
    // 开关玻璃只该改变「有没有模糊和边光」，不该改变课程是什么颜色。
    val film = if (glassStrength > 0) {
        Brush.verticalGradient(
            listOf(
                glassTint.copy(alpha = filmAlpha),
                glassTint.copy(alpha = (filmAlpha * 0.95f).coerceIn(0f, 1f)),
            ),
        )
    } else {
        SolidColor(glassTint.copy(alpha = filmAlpha))
    }

    Box(
        modifier
            .then(pressInput)
            .graphicsLayer {
                scaleX = pressScale.value
                scaleY = pressScale.value
            }
            .then(borderModifier),
    ) {
        if (glassStrength > 0) {
            // 显式传 backdrop 而不是靠 CompositionLocalProvider：static local 一翻就整棵子树重建。
            // 只画玻璃、不带内容：色膜和文字要放进下面那个**裁到块形**的容器里，
            // 否则块顶那条色条是方的，会从圆角轮廓里冒出两个方角（看上去就是块上多了一条线）。
            MochiGlassSurface(
                modifier = Modifier.matchParentSize(),
                backdrop = pinnedBackdrop ?: LocalMochiBackdrop.current,
                cornerRadius = style.corner.dp,
                material = material,
            ) {}
        }
        // 色膜 + 文字共用一个裁切容器：整块只有这一个形状，任何一层都不会越出圆角。
        // 色膜直接当这个容器的背景画（不再多套一个 Box）：一屏十几块，少一层布局就少一份
        // 每帧的测量/绘制遍历，而且少一个 RenderNode。
        Box(Modifier.matchParentSize().clip(shape).background(film)) {
            // 色膜压在玻璃**之上**：玻璃本身不染色（tint = null），只负责模糊和折射，
            // 课程颜色全部由这一层表达。
            BlockContent(course, style, tint, a, s, textColor, subColor, span, adjusted, startTime, liftT)
        }
        // 上缘折射亮线最后一个画：压在色膜上面才看得见（这就是玻璃的视觉签名）。
        if (glassStrength > 0) {
            Box(Modifier.matchParentSize().then(rim))
        }
    }
}


/**
 * 整屏共用的 [TextMeasurer]。
 *
 * 之前每个课程块各 rememberTextMeasurer() 一份：一屏十几块就是十几套排版缓存，
 * 切周/滑动时每块都在自己的缓存里重新量。这里在网格层建一份往下传，量过的文本能跨块复用。
 */
val LocalCourseTextMeasurer = staticCompositionLocalOf<TextMeasurer?> { null }

@Composable
fun ProvideCourseTextMeasurer(content: @Composable () -> Unit) {
    val measurer = rememberTextMeasurer(cacheSize = 96)
    CompositionLocalProvider(LocalCourseTextMeasurer provides measurer, content = content)
}

@Composable
private fun BoxScope.BlockContent(
    course: Course,
    style: GridStyle,
    tint: Color,
    a: Float,
    s: Float,
    textColor: Color,
    subColor: Color,
    span: Int,
    adjusted: Boolean,
    startTime: String?,
    /** 拾起进度 0..1（不是布尔：内边距要跟着一起过渡，见 [CourseBlockSurface] 里的 liftT） */
    liftT: Float,
) {
    val measurer = LocalCourseTextMeasurer.current ?: rememberTextMeasurer()
    // 顶部 3dp 实色条：无边框时靠它辨认课程色，玻璃底上也不会被折射吃掉。
    // 跟着不透明度滑杆一起淡（下限 0.10），否则把块调到很透的时候这条色带还是一条实色，
    // 看起来像「透明度没生效」。
    Box(
        Modifier
            .fillMaxWidth()
            .height(3.dp)
            .background(tint.copy(alpha = (0.10f + 0.90f * a).coerceIn(0.10f, 1f))),
    )
    Column(
        Modifier
            .fillMaxSize()
            // 抬起时上下各让出握把的高度，否则单节块的首行文字会被握把压掉。
            // 4 → 15dp 走 liftT 插值：瞬变的话块里的文字会「跳」一下（单节块 58dp 里跳 11dp 很明显）。
            .padding(horizontal = style.innerPad.dp, vertical = (4f + 11f * liftT).dp),
        horizontalAlignment = if (style.hCenter) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = if (style.vCenter) Arrangement.Center else Arrangement.Top,
    ) {
        val textAlign = if (style.hCenter) TextAlign.Center else TextAlign.Start
        if (style.showStartTime && startTime != null) {
            Text(
                startTime,
                color = subColor.copy(alpha = 0.85f),
                fontSize = (9f * s).sp,
                lineHeight = (11f * s).sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = textAlign,
                maxLines = 1,
            )
        }
        // 层级按大家看课表的习惯来：第一行课程名，地点、教师依次跟在下面。
        // 三行**同一个字号**（都取 baseTitle，也就是「课程表外观 → 字号」的那一档），
        // 差别只靠颜色深浅和字重，不靠把后两行缩成脚注 ——
        // 旧版地点是课名后面的 @L302 小字、教师 8.5sp，窄格里最先被省略的恰恰是它们。
        val baseTitle = if (span <= 1) 10f * s else 11f * s
        // 行高按 1.16 倍收：三行同字号要挤进 58dp 的单节块，1.2 倍会顶出去一行
        val lineH = baseTitle * 1.16f
        val compact = style.contentStyle == 0
        val hasRoom = style.showClassroom && course.classroom.isNotBlank()
        val teacherLine = style.showTeacher && course.teacher.isNotBlank() && style.contentStyle > 0
        // 量宽度必须用**真正渲染的那套字体**：Mochi 的 Text 默认吃 LocalTextStyle，
        // 之前这里只给了 fontSize/weight、没带字体，量出来的宽度比实际窄，
        // 于是「量着放得下、画出来断成两行」（Chemistry → Chem / istry），
        // 而真正该缩字号的场合又没缩。
        val baseStyle = LocalTextStyle.current

        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val availPx = constraints.maxWidth.toFloat()
            if (compact) {
                // 精简模式（0）：课名 + 地点拼成一串，信息密度优先
                val suffix = if (hasRoom) {
                    if (style.removeAt) " ${course.classroom}" else "@${course.classroom}"
                } else {
                    ""
                }
                val text = course.name + suffix
                val lines = if (style.contentStyle == 2) 4 else if (span <= 1) 2 else 8
                // 窄格里最难看的是英文课名被拦腰拆开（Chem / istry）。量一下最长那个词要占多宽，
                // 装不下就先把字号压一档，压到 62% 还装不下才允许断词。
                // 中文逐字断行本来就是正常排版，所以只有拉丁词才触发缩放。
                val shrink = remember(text, baseTitle, availPx, baseStyle) {
                    fitScale(text, baseTitle, availPx, measurer, baseStyle)
                }
                Text(
                    text,
                    color = textColor,
                    fontSize = (baseTitle * shrink).sp,
                    lineHeight = (lineH * shrink).sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = textAlign,
                    maxLines = lines,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                // 注意：BoxWithConstraints 的 content 是 BoxScope，多行文字直接放进去会叠在一起，
                // 这里必须自己套一层 Column。
                Column(
                    horizontalAlignment = if (style.hCenter) Alignment.CenterHorizontally else Alignment.Start,
                ) {
                    // 地点的排版方案先算出来：教师要不要让位取决于地点占了几行
                    val room = remember(course.classroom, baseTitle, availPx, baseStyle, hasRoom, span) {
                        if (hasRoom) {
                            // 跨节的块够高，地点最多可以摆三行；单节块只有三行总量的空间，
                            // 地点占两行以上就得把教师让出去。
                            fitRoom(course.classroom, baseTitle, availPx, measurer, baseStyle, roomLines = if (span <= 1) 2 else 3)
                        } else {
                            RoomFit(1f, 1)
                        }
                    }
                    // 课程名：主行。单节块只给它一行（三行同字号时两行课名会把教师顶出块外），
                    // 跨节的块空间够，可以断到 4 行。
                    val shrink = remember(course.name, baseTitle, availPx, baseStyle) {
                        fitScale(course.name, baseTitle, availPx, measurer, baseStyle)
                    }
                    Text(
                        course.name,
                        color = textColor,
                        fontSize = (baseTitle * shrink).sp,
                        lineHeight = (lineH * shrink).sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = textAlign,
                        maxLines = if (span <= 1) 1 else 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    // 地点：**绝不省略**。地点是查课表的第一目的，截成「东区三教A3…」等于没写。
                    // 具体怎么摆交给 fitRoom：原字号一行 → 原字号两行 → 压字号两行。
                    if (hasRoom) {
                        Text(
                            course.classroom,
                            color = textColor.copy(alpha = 0.92f),
                            fontSize = (baseTitle * room.scale).sp,
                            lineHeight = (lineH * room.scale).sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = textAlign,
                            maxLines = room.lines,
                            overflow = TextOverflow.Clip,
                        )
                    }
                    // 教师：同字号，一行。一样先缩字号（下限 0.72）再省略 ——
                    // 窄格里「Liuheng」直接截成「Liuh…」比小一号但完整更糟。
                    // 单节块里地点已经占两行时让位：块高只够三行，硬塞会把教师裁成半个字。
                    if (teacherLine && !(span <= 1 && room.lines > 1)) {
                        val teacherShrink = remember(course.teacher, baseTitle, availPx, baseStyle) {
                            shrinkToFit(course.teacher, baseTitle, availPx, measurer, baseStyle, minScale = 0.72f)
                        }
                        Text(
                            course.teacher,
                            color = subColor,
                            fontSize = (baseTitle * teacherShrink).sp,
                            lineHeight = (lineH * teacherShrink).sp,
                            textAlign = textAlign,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        if (style.contentStyle == 2 && span >= 3) {
            Text(
                course.weeksLabel(),
                color = subColor.copy(alpha = 0.75f),
                fontSize = (8f * s).sp,
                lineHeight = (10f * s).sp,
                textAlign = textAlign,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (adjusted) {
        Text(
            "调",
            Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 5.dp),
            color = tint,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** 地点压字号时的档位：从大到小，第一个能塞进两行的就采用。 */
private val RoomScaleSteps = floatArrayOf(0.85f, 0.72f, 0.62f)

/** 地点这一行的排法：字号缩放 + 行数。lines 是这一行实际会占的行数。 */
private data class RoomFit(val scale: Float, val lines: Int)

/**
 * 地点的专属排版：**保证一个字都不少**。
 *
 * 地点是查课表的第一目的，截成「东区三教A3…」等于没写。所以这里不按「一行放不下就省略」
 * 来处理，而是在「原字号一行 → 原字号两行 → 压字号两行」里找一个真的装得下的组合：
 *
 * - 先试原字号一行（绝大多数楼号 L302 / 教2-301 走这条）；
 * - 再试 0.85 倍一行：房间号是原子信息，"D401" 拆成 "D40"/"1" 比小一号更难认；
 * - 再试原字号两行（逸夫楼B301 这种 5~8 字的，中文按字断行，两行足够）；
 * - 两行也装不下（再长就只能压字号）就按 0.85 / 0.72 / 0.62 逐档试两行；
 * - 跨节的块还有富余高度，最小档仍溢出就改走三行，宁可窄也不要半个字。
 *
 * 判「装不装得下」不是靠算宽度，而是真的用 [TextMeasurer] 按可用宽度量一次、
 * 看 [androidx.compose.ui.text.TextLayoutResult.didOverflowHeight] ——
 * 中文逐字断行 + 英文整词换行（A305 不会被拆）的实际损失只能量过才知道。
 * 一节课最多跑 7 次测量，且结果被 remember 缓存，重组不重算。
 */
private fun fitRoom(
    text: String,
    fontSizeSp: Float,
    availPx: Float,
    measurer: TextMeasurer,
    baseStyle: TextStyle,
    roomLines: Int = 2,
): RoomFit {
    if (availPx <= 0f) return RoomFit(1f, 1)
    val maxWidth = (availPx * 0.98f).toInt().coerceAtLeast(1)

    // 字重必须和下面真正渲染时一致（SemiBold）：Medium 量出来的宽度偏窄，
    // 会出现「量着刚刚好两行、画出来最后一字被 Clip 掉」。
    fun layout(scale: Float, lines: Int) = measurer.measure(
        text = AnnotatedString(text),
        style = baseStyle.copy(fontSize = (fontSizeSp * scale).sp, fontWeight = FontWeight.SemiBold),
        maxLines = lines,
        softWrap = true,
        constraints = Constraints(maxWidth = maxWidth),
    )

    if (!layout(1f, 1).didOverflowHeight) return RoomFit(1f, 1)
    // 轻压一档能换回一行就先换：房间号 "D401" 两行会被拆成 "D40" / "1"，
    // 比小一号但完整更难认。只允许用 0.85 这一档换行，再小就不值得了 ——
    // 「实验楼B座301」这种本来就两行才合适的，这一步量出来必然溢出，照旧往下走。
    if (!layout(RoomScaleSteps.first(), 1).didOverflowHeight) return RoomFit(RoomScaleSteps.first(), 1)
    if (!layout(1f, 2).didOverflowHeight) return RoomFit(1f, 2)
    // 两行装不下就逐档压字号。不用「按比例一次算」：换行发生在哪、整词（A305）会不会
    // 被整体推到下一行，都会让实际宽度偏离线性估算，一次算出来往往直接掉到底线。
    // 三档试出来的结果最差也能保住 0.85，比一律压到 0.62 大了一圈。
    for (step in RoomScaleSteps) {
        if (!layout(step, 2).didOverflowHeight) return RoomFit(step, 2)
    }
    // 字号被调大（外观 → 字号 130% 以上）时两行必然不够：跨节的块还有富余高度，
    // 压到最小档改走三行，也不允许出现半个字。
    if (roomLines >= 3 && !layout(RoomScaleSteps.last(), 3).didOverflowHeight) {
        return RoomFit(RoomScaleSteps.last(), 3)
    }
    return RoomFit(RoomScaleSteps.last(), 2)
}

/**
 * 让一段文字整段缩到一行放得下：0.5sp 一档往下试，最细到原字号的 55%。
 *
 * 和 [fitScale] 的区别是不挑「最长词」—— 教室号这种短串只要整体塞得进就行，
 * 缩到 0.55 也比截成「@C1…」强。
 */
private fun shrinkToFit(
    text: String,
    fontSizeSp: Float,
    availPx: Float,
    measurer: TextMeasurer,
    baseStyle: TextStyle,
    minScale: Float = 0.55f,
): Float {
    if (availPx <= 0f) return 1f
    val needed = measurer.measure(
        text = AnnotatedString(text),
        style = baseStyle.copy(fontSize = fontSizeSp.sp, fontWeight = FontWeight.Medium),
        maxLines = 1,
        softWrap = false,
    ).size.width
    if (needed <= 0) return 1f
    return (availPx * 0.96f / needed).coerceIn(minScale, 1f)
}

/**
 * 课名放不下时该缩多少。
 *
 * 只关心「最长的一个词能不能整词放进一行」：放得下就不动字号，放不下就 0.5sp 一档往下试，
 * 最细到原字号的 62%（再小就看不清）。用试探而不是按比例算：按比例算出来正好等于可用宽度，
 * 差一个像素就会把词拆开。
 *
 * 两种情况返回 1f：纯中文课名（中文没有词的边界，逐字换行本来就是正常排版）；
 * 以及压到 62% 仍装不下 —— 一格宽的块里 Chemistry 这种长词本来就没救，
 * 缩小只会让它又小又断，不如按原字号断行。
 */
private fun fitScale(
    title: String,
    fontSizeSp: Float,
    availPx: Float,
    measurer: TextMeasurer,
    baseStyle: TextStyle,
): Float {
    if (availPx <= 0f) return 1f
    val longest = title
        .split(' ', '@', '/', '-', '·', '(', '（')
        .maxByOrNull { it.length }
        ?: return 1f
    // 少于 5 个字符不必为它缩字号；含中日韩字符的直接放行
    if (longest.length < 5 || longest.any { it.code >= 0x2E80 }) return 1f
    val needed = measurer.measure(
        text = AnnotatedString(longest),
        style = baseStyle.copy(fontSize = fontSizeSp.sp, fontWeight = FontWeight.SemiBold),
        maxLines = 1,
        softWrap = false,
    ).size.width
    if (needed <= 0) return 1f
    // 一次测量算出比例就够了 —— 早先一档一档试（最多 30 次 measure），
    // 一屏十几块每块 30 次排版，切页时主线程直接被拖住。
    val ratio = availPx * 0.96f / needed
    return if (ratio >= 1f || ratio < 0.62f) 1f else ratio
}
