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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt
import ui.feice.mochi.theme.MochiTheme
import com.glass.timetable.ui.theme.BackgroundPreset
import com.glass.timetable.ui.theme.drawBackgroundPreset
/**
 * 全屏背景：**整个应用只有这一处画背景**。
 *
 * 两种形态：
 * - 没选图：按设置里的「背景样式」预设画（见 [BackgroundPreset]）。预设只换形状、
 *   不写死配色，全部由主题色推出来，换主题色整套跟着变。
 * - 选了图：center-crop 铺满，再压一层按明暗自动算的遮罩，保证前景文字可读。
 *
 * 光斑的相位由调用方用 [rememberBackgroundPhase] 提出来共享：
 * 页面转场时每一页都要在自己身上画一份同样的背景（否则新页是半透明地盖上去，两页内容叠在一起），
 * 两份背景必须逐像素一致，否则转场结束会「跳」一下。
 */
@Composable
fun AnimatedBackground(
    modifier: Modifier = Modifier,
    image: ImageBitmap? = null,
    phase: Float = 0.5f,
    preset: BackgroundPreset = BackgroundPreset.Glow,
) {
    val colors = MochiTheme.colorScheme

    Canvas(modifier.fillMaxSize()) {
        if (image == null) {
            // 没选图：整块交给预设。纯色也在预设里（第 0 项就是「只铺一层底色」）
            drawBackgroundPreset(preset, colors, phase)
            return@Canvas
        }

        drawRect(color = colors.background)
        // center-crop：取覆盖全屏的最短缩放，多余部分居中裁掉
        val scale = max(size.width / image.width, size.height / image.height)
        val w = (image.width * scale).roundToInt()
        val h = (image.height * scale).roundToInt()
        drawImage(
            image = image,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(image.width, image.height),
            dstOffset = IntOffset(
                ((size.width - w) / 2f).roundToInt(),
                ((size.height - h) / 2f).roundToInt(),
            ),
            dstSize = IntSize(w, h),
        )
        // 柔光膜：浅色图配白膜、深色图配黑膜，中间再叠一道上下渐深，
        // 保证标题、卡片文字和底部标签栏在任何照片上都能读（拾光的壁纸遮罩思路）。
        // 不再让用户拖压暗滑杆 —— 那个值大多数时候看不出来，直接按明暗给一个够用的固定值。
        val scrim = if (colors.isDark) Color.Black else Color.White
        val veil = if (colors.isDark) 0.34f else 0.42f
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
    }
}

/**
 * 光斑相位。0 → 1 → 0 来回，22 秒一个来回。
 *
 * 只有「没有玻璃」时才动：这层是玻璃的 backdrop 采样源，它一动就要重录整窗 ——
 * 开着玻璃还让它动，等于每秒十几次全窗截图，切页卡顿、转场时卡片上一片糊都是这么来的。
 */
@Composable
fun rememberBackgroundPhase(animate: Boolean): Float {
    val lifecycle = LocalLifecycleOwner.current
    var t by remember { mutableFloatStateOf(0.5f) }
    LaunchedEffect(lifecycle, animate) {
        if (!animate) {
            t = 0.5f
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                val phase = (SystemClock.uptimeMillis() % 22_000L) / 22_000f
                t = if (phase < 0.5f) phase * 2f else (1f - phase) * 2f
                // 200ms 一帧（约 5fps）。22 秒才漂一个来回的极慢变化，5fps 肉眼无感，
                // 但整窗重录的次数直接降到原来的三分之一。
                delay(200L)
            }
        }
    }
    return t
}

/** 壁纸解码：按 2048px 长边降采样，避免 4000px 原图占几十 MB 位图内存。 */
@Composable
fun rememberBackgroundImage(path: String?): ImageBitmap? {
    val image by produceState<ImageBitmap?>(initialValue = null, path) {
        value = if (path.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) { loadSampled(path)?.asImageBitmap() }
        }
    }
    return image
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
