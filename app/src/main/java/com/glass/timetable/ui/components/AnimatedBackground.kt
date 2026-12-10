package com.glass.timetable.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import com.glass.timetable.ui.theme.LocalGlassStrength
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme

/**
 * 全屏壁纸：**整个应用只有这一处画背景**。
 *
 * 优先级：自定义背景图片 > 氛围预设。图片只在后台解码一次（降采样到 1600px），
 * 绘制时用 center-crop 铺满，再压一层可调的柔光膜保证前景文字可读——
 * 这是拾光「壁纸 + 遮罩」的做法，比实时模糊便宜得多。
 */
@Composable
fun AnimatedBackground(
    modifier: Modifier = Modifier,
    preset: Int = 0,
    imagePath: String? = null,
    dim: Int = 18,
) {
    val colors = MochiTheme.colorScheme
    val reduceMotion = LocalMochiReduceMotion.current
    val lifecycle = LocalLifecycleOwner.current
    val flat = preset == 3 || reduceMotion == true

    val image by produceState<ImageBitmap?>(initialValue = null, imagePath) {
        value = if (imagePath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) { loadSampled(imagePath)?.asImageBitmap() }
        }
    }

    // 纯色模式用绝对纯的白/黑，不掺主题色的灰；其余预设用主题背景打底
    val base = if (preset == 3) {
        if (colors.isDark) Color(0xFF0C0E12) else Color.White
    } else {
        colors.background
    }

    val primary = when (preset) {
        1 -> Color(0xFFFF9F0A)
        2 -> Color(0xFF0A84FF)
        else -> colors.primary
    }
    val secondary = when (preset) {
        1 -> Color(0xFFFF375F)
        2 -> Color(0xFF64D2FF)
        else -> colors.tertiary
    }

    // 只有「没有玻璃」时才让背景漂移。
    // 这层是玻璃的 backdrop 采样源，它每动一次就要重录一遍整窗背景；
    // 开着玻璃还让它动，等于每秒十几次全窗截图 —— 切页卡顿、转场时卡片上一片糊，
    // 都是这么来的。关掉玻璃（低端机档位）没东西采样，动画才是免费的。
    val animate = LocalGlassStrength.current <= 0
    var t by remember { mutableFloatStateOf(0.5f) }
    LaunchedEffect(flat, lifecycle, image, animate) {
        if (flat || image != null || !animate) {
            t = 0.5f
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                val phase = (SystemClock.uptimeMillis() % 22_000L) / 22_000f
                t = if (phase < 0.5f) phase * 2f else (1f - phase) * 2f
                // 200ms 一帧（约 5fps）。这层是玻璃的 backdrop 采样源，每更新一次
                // 就要重录一遍整窗背景；22 秒才漂一个来回的极慢变化，5fps 肉眼无感，
                // 但整窗重录的次数直接降到原来的三分之一，切页和滑动明显顺。
                delay(200L)
            }
        }
    }

    Canvas(modifier.fillMaxSize()) {
        drawRect(color = base)

        val picture = image
        if (picture != null) {
            // center-crop：取覆盖全屏的最短缩放，多余部分居中裁掉
            val scale = max(size.width / picture.width, size.height / picture.height)
            val w = (picture.width * scale).roundToInt()
            val h = (picture.height * scale).roundToInt()
            drawImage(
                image = picture,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(picture.width, picture.height),
                dstOffset = IntOffset(
                    ((size.width - w) / 2f).roundToInt(),
                    ((size.height - h) / 2f).roundToInt(),
                ),
                dstSize = IntSize(w, h),
            )
            // 柔光膜：浅色图配白膜、深色图配黑膜，中间再叠一道上下渐深，
            // 保证大标题、卡片文字和底部标签栏在任何照片上都能读（拾光的壁纸遮罩思路）
            val scrim = if (colors.isDark) Color.Black else Color.White
            val veil = (0.20f + (dim / 100f) * 0.55f).coerceIn(0f, 0.8f)
            drawRect(color = scrim.copy(alpha = veil))
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(
                        scrim.copy(alpha = 0.18f),
                        Color.Transparent,
                        Color.Transparent,
                        scrim.copy(alpha = 0.22f),
                    ),
                ),
            )
            return@Canvas
        }

        if (flat) return@Canvas

        val glowScale = if (colors.isDark) 0.42f else 1f
        fun glow(color: Color, sizeDp: Float, nx: Float, ny: Float, scale: Float = 1f) {
            val radius = sizeDp.dp.toPx() * scale
            val center = Offset(nx * size.width, ny * size.height)
            // 三段落色：0–55% 保持近乎实色，之后才柔化。
            // 只用「实色 → 全透明」两段时，整块背景是极平滑的渐变，
            // 玻璃采样后还是同一片色，看起来就跟没有玻璃一样。
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to color,
                        0.50f to color.copy(alpha = color.alpha * 0.86f),
                        0.78f to color.copy(alpha = color.alpha * 0.34f),
                        1f to color.copy(alpha = 0f),
                    ),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }
        val turn = t * 6.28f
        val breath = 1f + sin(turn) * 0.05f
        glow(
            primary.copy(alpha = 0.62f * glowScale), 340f,
            lerp(0.12f, 0.58f, t), lerp(0.10f, 0.26f, t), breath,
        )
        glow(
            secondary.copy(alpha = 0.50f * glowScale), 300f,
            lerp(0.82f, 0.28f, t), lerp(0.72f, 0.92f, t), 1f + cos(turn) * 0.05f,
        )
        // 第三处小亮斑：刻意让明暗交界更陡一点。
        // 整页只有两团超大柔光时，玻璃采样到的是近乎纯色的一块，什么折射都看不出来；
        // 有了这团边界更清楚的色块，卡片和课程块的玻璃才透出层次。
        glow(
            primary.copy(alpha = (if (colors.isDark) 0.30f else 0.34f)), 230f,
            lerp(0.86f, 0.58f, t), lerp(0.24f, 0.62f, t), 1f + sin(turn * 0.8f) * 0.07f,
        )
    }
}

/** 按 2048px 长边降采样解码，避免 4000px 原图占几十 MB 位图内存。 */
private fun loadSampled(path: String): Bitmap? = runCatching {
    val file = File(path)
    if (!file.exists()) return@runCatching null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    val longest = max(bounds.outWidth, bounds.outHeight)
    if (longest <= 0) return@runCatching null
    var sample = 1
    while (longest / sample > 2048) sample *= 2
    val opts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    BitmapFactory.decodeFile(path, opts)
}.getOrNull()
