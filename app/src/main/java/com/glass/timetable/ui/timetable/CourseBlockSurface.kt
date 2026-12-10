package com.glass.timetable.ui.timetable

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.data.CourseColors
import com.glass.timetable.data.GridStyle
import com.glass.timetable.data.entity.Course
import com.glass.timetable.ui.theme.LocalGlassStrength
import com.glass.timetable.ui.theme.LocalGlassSuspended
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
    val suspended = LocalGlassSuspended.current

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
    val glassTint = if (isDark) lerp(tint, Color.White, 0.22f) else tint
    val material = remember(glassTint, a, lifted) {
        MochiGlass(
            // 只有被拿起来的块用厚玻璃（块大、瞬时、看得清），常态用 Regular：
            // 一屏十几块全是 Thick 时每块都要多跑一层全分辨率收尾，滑动明显掉帧。
            style = if (lifted) MochiGlassStyle.Thick else MochiGlassStyle.Regular,
            tint = glassTint.copy(alpha = (0.55f + 0.25f * a).coerceIn(0f, 1f)),
            fallback = glassTint.copy(alpha = (0.62f + 0.28f * a).coerceIn(0f, 1f)),
            // 自适应亮度要每 250ms 做一次 PixelCopy，一屏十几块就是每秒几十次截图，
            // 课表滑动会直接卡死；块上的文字对比度靠 fallback 和色条保证即可。
            adaptive = false,
        )
    }
    val pinnedBackdrop = LocalWallpaperBackdrop.current

    if (glassStrength > 0 && !suspended) {
        // 钉死采样根层壁纸：不然切周时玻璃采到的是上一周的页面内容，块上会有残影
        CompositionLocalProvider(
            LocalMochiBackdrop provides (pinnedBackdrop ?: LocalMochiBackdrop.current),
        ) {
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
                cornerRadius = style.corner.dp,
                material = material,
            ) {
                BlockContent(course, style, tint, a, s, textColor, subColor, span, adjusted, startTime, lifted)
            }
        }
    } else {
        // 玻璃关闭：回到原来的渐变色块，保证低端机也能跑
        Box(
            modifier
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            tint.copy(alpha = (0.42f * a).coerceAtMost(1f)),
                            tint.copy(alpha = (0.26f * a).coerceAtMost(1f)),
                        ),
                    ),
                )
                .then(borderModifier),
        ) {
            BlockContent(course, style, tint, a, s, textColor, subColor, span, adjusted, startTime, lifted)
        }
    }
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
    // 顶部 3dp 实色条：无边框时靠它辨认课程色，玻璃底上也不会被折射吃掉
    Box(
        Modifier
            .fillMaxWidth()
            .height(3.dp)
            .background(tint.copy(alpha = a.coerceIn(0.25f, 1f))),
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
        val title = when {
            style.contentStyle == 0 -> course.name
            !style.showClassroom || course.classroom.isBlank() -> course.name
            style.removeAt -> "${course.name} ${course.classroom}"
            else -> "${course.name}@${course.classroom}"
        }
        Text(
            title,
            color = textColor,
            fontSize = (if (span <= 1) 10f * s else 11f * s).sp,
            lineHeight = (if (span <= 1) 12f * s else 14f * s).sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = textAlign,
            maxLines = if (style.contentStyle == 2) 4 else if (span <= 1) 2 else 8,
            overflow = TextOverflow.Ellipsis,
        )
        if (style.contentStyle == 2 && style.showClassroom && course.classroom.isNotBlank()) {
            Text(
                course.classroom,
                color = subColor,
                fontSize = (9f * s).sp,
                lineHeight = (11f * s).sp,
                textAlign = textAlign,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (style.showTeacher && style.contentStyle > 0 && span >= 2 && course.teacher.isNotBlank()) {
            Text(
                course.teacher,
                color = subColor,
                fontSize = (9f * s).sp,
                lineHeight = (11f * s).sp,
                textAlign = textAlign,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
