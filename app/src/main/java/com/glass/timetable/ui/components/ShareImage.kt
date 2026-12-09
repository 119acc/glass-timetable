package com.glass.timetable.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.core.content.FileProvider
import com.glass.timetable.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/** 把当前周课表图层导出为 PNG，并通过系统分享面板发送。 */
suspend fun shareTimetableImage(context: Context, layer: GraphicsLayer) {
    runCatching {
        val bitmap = withContext(Dispatchers.Main) { layer.toImageBitmap().asAndroidBitmap() }
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "timetable-${System.currentTimeMillis()}.png")
        withContext(Dispatchers.IO) {
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        val uri = FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "分享课表").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure {
        Toast.makeText(context, "课表图片生成失败", Toast.LENGTH_SHORT).show()
    }
}
