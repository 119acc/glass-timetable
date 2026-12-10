package com.glass.timetable.ui.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.glass.timetable.ui.components.GlassListCard
import com.glass.timetable.ui.components.StyleSliderRow
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiTheme
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/**
 * 「背景」分组。
 *
 * 背景是**全局**的一层：课表、设置、各页卡片、弹窗里的玻璃采样的都是同一张壁纸。
 * 所以它不放在「课程表外观」里（那里只管课表本身怎么排、块长什么样），
 * 而是和主题色、玻璃强度一起归到外观层，避免出现「改了背景只有课表变、别的页没变」的误解。
 */
@Composable
fun WallpaperSection(vm: TimetableViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val wallpaper by vm.settings.wallpaper.collectAsState()
    val image by vm.settings.wallpaperImage.collectAsState()
    val dim by vm.settings.wallpaperDim.collectAsState()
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

    MochiListSection(
        header = "背景",
        footer = "背景作用于整个 App：课表、设置页、弹窗里的玻璃采样的都是这一层。选图优先于氛围预设。",
    ) {
        GlassListCard {
            MochiListRow(
                "自定义背景图",
                value = if (hasImage) "已设置" else "未设置",
                subtitle = if (hasImage) "已铺满全屏，可调压暗保证文字可读" else "从相册选一张图，自动居中裁切铺满",
            )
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
            if (!hasImage) {
                MochiListRow(
                    "氛围预设",
                    subtitle = listOf("极光", "暖霞", "冷海", "纯色")[wallpaper.coerceIn(0, 3)],
                )
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    MochiSegmentedControl(
                        selectedIndex = wallpaper.coerceIn(0, 3),
                        onSelect = { vm.settings.setWallpaper(it) },
                        items = persistentListOf("极光", "暖霞", "冷海", "纯色"),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            StyleSliderRow(
                title = "背景压暗",
                value = dim.toFloat(),
                valueRange = 0f..70f,
                steps = 6,
                valueText = "$dim%",
                onValueChange = { vm.settings.setWallpaperDim(it.toInt()) },
            )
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
