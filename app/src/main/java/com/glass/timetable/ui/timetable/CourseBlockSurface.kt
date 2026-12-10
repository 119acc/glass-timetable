package com.glass.timetable.ui.timetable

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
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
import ui.feice.mochi.theme.MochiTheme

/**
 * 课程块外观：真实课表与设置页预览共用同一份绘制代码，
 * 避免出现「设置里好看、课表里不一样」的两套样式。
 *
 * 结构参照拾光 CourseBlock：底色 = 颜色池颜色 × 不透明度，边框按 无/实线/虚线 三态，
 * 文字支持水平/垂直居中、隐藏教师/地点、去掉 @。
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
        // 顶部 3dp 实色条：无边框时靠它辨认课程色，有边框时也不违和
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(tint.copy(alpha = a.coerceAtMost(1f))),
        )
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = style.innerPad.dp, vertical = 4.dp),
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
}
