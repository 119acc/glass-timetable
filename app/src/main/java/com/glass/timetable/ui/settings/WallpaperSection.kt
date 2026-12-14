package com.glass.timetable.ui.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.ui.components.GlassListCard
import com.glass.timetable.ui.components.GlassSection
import com.glass.timetable.ui.theme.BackgroundPreset
import com.glass.timetable.ui.theme.drawBackgroundPreset
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.theme.MochiTheme
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/**
 * 「背景」分组：选图，或者从几套预设里挑一种形态。
 *
 * 预设是**只换形状、不换配色**的（见 [BackgroundPreset]）：所有颜色都由主题色推出来，
 * 换主题色五套一起变。上一版这里是四套写死的配色（极光/暖霞/冷海/纯色），
 * 和主题色互相打架 —— 选暖霞 + 翠绿主题就成了一坨脏橙绿，所以那套整个被删了。
 * 「纯色」也并到预设里当第 0 项了，不再单占一个开关。
 */
@Composable
fun WallpaperSection(vm: TimetableViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val image by vm.settings.wallpaperImage.collectAsState()
    val presetIndex by vm.settings.bgPreset.collectAsState()
    val preset = BackgroundPreset.of(presetIndex)
    val hasImage = !image.isNullOrBlank()

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val path = saveWallpaper(context, uri)
            if (path == null) {
                Toast.makeText(context, "图片读取失败", Toast.LENGTH_SHORT).show()
            } else {
                vm.settings.setWallpaperImage(path)
            }
        }
    }

    GlassSection(
        header = "背景",
        footer = if (hasImage) {
            "背景作用于整个 App：课表、设置页、弹窗里的玻璃采样的都是这一层。"
        } else {
            "背景作用于整个 App：课表、设置页、弹窗里的玻璃采样的都是这一层。样式只换形状，颜色始终跟着主题色走。"
        },
    ) {
        GlassListCard {
            MochiListRow(
                "背景图片",
                value = if (hasImage) "已设置" else "未设置",
                subtitle = if (hasImage) "铺满全屏，按明暗自动压一层遮罩保证文字可读" else "选一张图会盖住下面的样式预设",
            )
            if (!hasImage) {
                MochiListRow(
                    "背景样式",
                    subtitle = preset.subtitle,
                )
                PresetPicker(
                    selected = preset,
                    onSelect = { vm.settings.setBgPreset(BackgroundPreset.indexOf(it)) },
                )
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)) {
                Text(
                    if (hasImage) "换一张" else "选择图片",
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { pickImage.launch("image/*") }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    color = MochiTheme.colorScheme.primary,
                )
                if (hasImage) {
                    Text(
                        "移除",
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                deleteWallpaper(context, image)
                                vm.settings.setWallpaperImage(null)
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        color = MochiTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

/**
 * 预设选择器：横向一排缩略图。
 *
 * 缩略图不是截图也不是图片资源，就是拿 [drawBackgroundPreset] 现画的 ——
 * 和全屏那份是同一段代码、同一套比例（尺寸全按画布比例算，没有 dp），
 * 所以小图和大图长得一样，不会出现「选了以后和预览不是一个东西」。
 */
@Composable
private fun PresetPicker(selected: BackgroundPreset, onSelect: (BackgroundPreset) -> Unit) {
    val colors = MochiTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BackgroundPreset.entries.forEach { preset ->
            val active = preset == selected
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelect(preset) }
                    .padding(4.dp),
            ) {
                Box(
                    Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .then(
                            if (active) {
                                Modifier.border(2.dp, colors.primary, RoundedCornerShape(12.dp))
                            } else {
                                Modifier.border(1.dp, colors.onSurface.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                            },
                        ),
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawBackgroundPreset(preset, colors)
                    }
                }
                Text(
                    preset.label,
                    Modifier.padding(top = 6.dp),
                    color = if (active) colors.primary else colors.onSurfaceVariant,
                    style = TextStyle(fontSize = 12.sp),
                )
            }
        }
    }
}

/** 选图后按长边 2048 降采样存 JPEG，只保留最近一张 */
private suspend fun saveWallpaper(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val longest = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (longest > 0 && longest / sample > 2048) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return@runCatching null
        val dir = File(context.filesDir, "wallpaper").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "wallpaper_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bitmap.recycle()
        file.absolutePath
    }.getOrNull()
}

private fun deleteWallpaper(context: Context, path: String?) {
    if (path.isNullOrBlank()) return
    runCatching { File(path).delete() }
    runCatching { File(context.filesDir, "wallpaper").listFiles()?.forEach { it.delete() } }
}
