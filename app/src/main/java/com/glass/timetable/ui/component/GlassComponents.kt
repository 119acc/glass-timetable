package com.glass.timetable.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.data.entity.Course

/** A soft, colorful environment shared by all glass surfaces. */
@Composable
fun LiquidGlassBackground(content: @Composable BoxScope.() -> Unit) {
    val dark = isSystemInDarkTheme()
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val background = MaterialTheme.colorScheme.background
    Box(
        Modifier
            .fillMaxSize()
            .background(background)
            .drawBehind {
                if (size.width <= 0f || size.height <= 0f) return@drawBehind
                val radius = maxOf(size.width, size.height)
                drawRect(
                    Brush.radialGradient(
                        listOf(primary.copy(alpha = if (dark) 0.24f else 0.30f), Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.08f),
                        radius = radius * 0.62f
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(secondary.copy(alpha = if (dark) 0.16f else 0.28f), Color.Transparent),
                        center = Offset(size.width * 0.95f, size.height * 0.42f),
                        radius = radius * 0.58f
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(primary.copy(alpha = 0.12f), Color.Transparent),
                        center = Offset(size.width * 0.25f, size.height),
                        radius = radius * 0.55f
                    )
                )
            },
        content = content
    )
}

/** Native Compose glass approximation: tint, inner light, specular edge and press response. */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    alpha: Float = 0.28f,
    shape: Shape = RoundedCornerShape(24.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val dark = isSystemInDarkTheme()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "glass-press"
    )
    val fillAlpha = alpha.coerceIn(0.1f, 0.6f)
    val highlight = if (dark) 0.18f else 0.52f
    val clickModifier = if (onClick == null) Modifier else Modifier.clickable(
        interactionSource = interactionSource,
        indication = LocalIndication.current,
        onClick = onClick
    )

    Box(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (dark) 5.dp else 12.dp,
                shape = shape,
                ambientColor = tint.copy(alpha = 0.16f),
                spotColor = tint.copy(alpha = 0.20f)
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = highlight),
                        tint.copy(alpha = fillAlpha),
                        if (dark) Color(0xFF171B29).copy(alpha = 0.82f)
                        else Color.White.copy(alpha = 0.46f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (dark) 0.48f else 0.86f),
                        tint.copy(alpha = 0.28f),
                        Color.White.copy(alpha = 0.12f)
                    )
                ),
                shape = shape
            )
            .then(clickModifier)
            .drawBehind {
                drawLine(
                    color = Color.White.copy(alpha = if (dark) 0.24f else 0.70f),
                    start = Offset(size.width * 0.12f, 1f),
                    end = Offset(size.width * 0.88f, 1f),
                    strokeWidth = 1.5f
                )
            },
        content = content
    )
}

@Composable
fun LiquidGlassCourseCard(
    course: Course,
    timeLabel: String,
    alpha: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val color = runCatching { Color(android.graphics.Color.parseColor(course.colorHex)) }
        .getOrDefault(Color(0xFF6C8CFF))
    LiquidGlassSurface(
        modifier = modifier,
        tint = color,
        alpha = alpha,
        shape = RoundedCornerShape(18.dp),
        onClick = onClick
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = course.name,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (course.room.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = course.room,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.76f),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (course.periodSpan > 1) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = timeLabel,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.64f),
                    fontSize = 9.sp,
                    maxLines = 1
                )
            }
        }
    }
}
