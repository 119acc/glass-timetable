package com.glass.timetable.ui.timetable

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.glass.timetable.ui.theme.LocalGlassFrozen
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
) {
    val colors = MochiTheme.colorScheme
    val tint = CourseColors.displayTint(course, style, isDark, mono = colors.primary)
    val a = (style.alpha / 100f) * CourseColors.alphaFactor(style)
    val s = (style.fontScale / 100f).coerceIn(0.5f, 2f)
    val shape = RoundedCornerShape(style.corner.dp)
    val textColor = style.courseTextColor?.let { Color(it) } ?: colors.onSurface
    val subColor = style.courseTextColor?.let { Color(it).copy(alpha = 0.72f) } ?: colors.onSurfaceVariant
    val glassStrength = LocalGlassStrength.current
    val glassFrozen = LocalGlassFrozen.current

    val borderModifier = when {
        lifted -> Modifier.border(2.dp, colors.primary, shape)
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

    // 内侧上缘的折射亮线：iOS 26 玻璃最容易被认出来的特征。
    // 没有它，玻璃在平滑背景上就是一块"有色半透明塑料"。
    val rim = Modifier.drawWithContent {
        drawContent()
        drawOutline(
            outline = shape.createOutline(size, layoutDirection, this),
            brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.72f), Color.Transparent),
                endY = size.height * 0.55f,
            ),
            style = Stroke(width = 1.6.dp.toPx()),
        )
    }

    // 深色模式下颜色池本身是暗色，再叠在暗背景上会整块糊掉，
    // 提亮一点让玻璃有自己的亮度（iOS 深色模式的彩色玻璃也是亮的，不是暗的）。
    // 0.10 就够：0.22 会把饱和色又洗回粉彩，一屏看过去没有分量。
    val glassTint = if (isDark) lerp(tint, Color.White, 0.10f) else tint
    // 「不透明度」滑杆在开玻璃后曾经完全失效：染色层原来只在 0.66~0.90 之间晃，
    // 1.36 倍的跨度叠在玻璃自身的模糊+折射上，肉眼根本分不出来（滑到底看着一样）。
    // 这里把染色层的区间拉开到 0.20~0.94 —— 6 倍多的跨度：
    // 滑到 30% 是真的能透出壁纸的薄玻璃，滑到 100% 是接近实心的色块，中间的过渡也线性可感。
    val tintAlpha = (0.20f + 0.74f * a).coerceIn(0f, 1f)
    val material = remember(glassTint, a, lifted) {
        MochiGlass(
            // 只有被拿起来的块用厚玻璃（块大、瞬时、看得清），常态用 Regular：
            // 一屏十几块全是 Thick 时每块都要多跑一层全分辨率收尾，滑动明显掉帧。
            style = if (lifted) MochiGlassStyle.Thick else MochiGlassStyle.Regular,
            tint = glassTint.copy(alpha = tintAlpha),
            // 冻结期（backdrop=null 走纯色分支）直接用这个色。同样跟 a 走，
            // 否则「半透明」的设置在翻周的那几帧会突然变成实心块，颜色跳一下。
            fallback = glassTint.copy(alpha = (0.34f + 0.64f * a).coerceIn(0f, 1f)),
            // 自适应亮度要每 250ms 做一次 PixelCopy，一屏十几块就是每秒几十次截图，
            // 课表滑动会直接卡死；块上的文字对比度靠 fallback 和色条保证即可。
            adaptive = false,
        )
    }
    val pinnedBackdrop = LocalWallpaperBackdrop.current

    if (glassStrength > 0) {
        // 显式传 backdrop 参数（不用 CompositionLocalProvider）：LocalMochiBackdrop 是 static，
        // 翻转它的 provides 会重建整棵子树 = 卡顿。冻结（仅翻周）时传 null 走纯色分支、
        // 采样整个跳过；平时（含转场）直接采样真实壁纸层，一打开就是玻璃。
        MochiGlassSurface(
            modifier = modifier
                .shadow(
                    elevation = if (lifted) 12.dp else 3.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = tint.copy(alpha = 0.55f),
                    spotColor = Color.Transparent,
                )
                .clip(shape)
                .then(borderModifier)
                .then(rim),
            backdrop = if (glassFrozen) null else (pinnedBackdrop ?: LocalMochiBackdrop.current),
            cornerRadius = style.corner.dp,
            material = material,
        ) {
            // 玻璃会把课程色折射淡：壁纸偏白时一块饱和的珊瑚/薄荷会被洗成「淡淡的影子」，
            // 一屏课表看着像没上色。这里在玻璃之上再压一层薄色膜把颜色锁住。
            // 厚度跟着 a 走但**上限压到 0.22**：染色层已经把不透明度表达出来了，
            // 这层再厚就会把「滑到 30%」又拉回实心，滑杆等于白调。
            Box(
                Modifier
                    .fillMaxSize()
                    .background(tint.copy(alpha = (0.03f + 0.13f * a).coerceIn(0f, 0.22f))),
            )
            BlockContent(course, style, tint, a, s, textColor, subColor, span, adjusted, startTime, lifted)
        }
    } else {
        // 玻璃关闭：改用实心色块，而不是淡渐变。
        // 原来的 0.42 / 0.26 是「半透明叠在壁纸上」，浅色粉彩在浅背景上几乎看不出颜色，
        // 关掉玻璃反而像没上色。这里直接上接近实色的填充（深色模式先压暗一档），
        // 保证关玻璃时颜色比开玻璃更实、更清楚。
        val fill = if (isDark) lerp(tint, Color.Black, 0.12f) else tint
        val topA = (0.96f * a).coerceIn(0.12f, 1f)
        val bottomA = (0.84f * a).coerceIn(0.10f, 1f)
        Box(
            modifier
                .clip(shape)
                .background(
                    Brush.verticalGradient(listOf(fill.copy(alpha = topA), fill.copy(alpha = bottomA))),
                )
                .then(borderModifier),
        ) {
            BlockContent(course, style, tint, a, s, textColor, subColor, span, adjusted, startTime, lifted)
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
    lifted: Boolean,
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
            // 抬起时上下各让出握把的高度，否则单节块的首行文字会被握把压掉
            .padding(horizontal = style.innerPad.dp, vertical = if (lifted) 15.dp else 4.dp),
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
