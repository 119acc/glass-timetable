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
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiTheme
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/**
 * 「背景」分组：只有一件事 —— 换不换图。
 *
 * 原来这里还有「氛围预设」（极光/暖霞/冷海/纯色）和「背景压暗」滑杆，
 * 前者是四套写死的配色，和「主题色」互相打架（选暖霞 + 翠绿主题 = 一坨脏橙绿）；
 * 后者在多数照片上看不出差别。两样都删了：
 * 不选图时背景直接由主题色生成，选图时按明暗自动压一层遮罩，够用且不会互相矛盾。
 */
@Composable
fun WallpaperSection(vm: TimetableViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val image by vm.settings.wallpaperImage.collectAsState()
    val solid by vm.settings.bgSolid.collectAsState()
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
        footer = "背景作用于整个 App：课表、设置页、弹窗里的玻璃采样的都是这一层。不选图时由主题色生成，换主题色会一起变。",
    ) {
        GlassListCard {
            MochiListRow(
                "背景图片",
                value = if (hasImage) "已设置" else "跟随主题色",
                subtitle = if (hasImage) "铺满全屏，按明暗自动压一层遮罩保证文字可读" else "从相册选一张图，自动居中裁切铺满",
            )
            // 纯色只在没有图片时才有意义（图片会整张盖住底色），有图就隐藏
            if (!hasImage) {
                MochiListRow(
                    "纯色背景",
                    subtitle = if (solid) "只有一层底色，没有渐变光斑" else "主题色 + 柔光渐变",
                    trailing = {
                        MochiSwitch(checked = solid, onCheckedChange = { vm.settings.setBgSolid(it) })
                    },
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
