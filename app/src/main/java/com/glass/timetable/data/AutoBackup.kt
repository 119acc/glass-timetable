package com.glass.timetable.data

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 自动备份：往应用私有目录写完整备份，留最近几份。
 *
 * 这个 App 没有账号、没有云，数据只在本机一份 —— 换机前忘了点「导出备份」就全丢。
 * 所以宁可多占几百 KB：每天最多一份（节流 24h，不是每次启动都写），只留最近 [KEEP] 份，
 * 用户误删数据后还能退回昨天/前天。
 *
 * 不做「自动恢复到新设备」之外的花样：文件就在私有目录，卸载即消失，
 * 真要换机仍然建议手动导出一份到外面。
 */
object AutoBackup {
    private const val DIR = "auto_backup"
    private const val KEEP = 5
    private const val INTERVAL_MS = 24L * 60 * 60 * 1000
    private const val TAG = "AutoBackup"

    fun dir(context: Context): File {
        val d = File(context.applicationContext.filesDir, DIR)
        if (!d.exists()) d.mkdirs()
        return d
    }

    /** 新 → 旧。 */
    fun list(context: Context): List<File> =
        dir(context).listFiles { f -> f.isFile && f.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()

    fun lastAt(context: Context): Long = list(context).firstOrNull()?.lastModified() ?: 0L

    /**
     * 距上一份不到 24 小时就跳过；[writer] 返回空串（没有学期、序列化失败）也不写，
     * 免得留下一堆「空备份」把真正能用的 5 份挤掉。
     */
    suspend fun runIfDue(context: Context, writer: suspend () -> String): File? {
        val last = lastAt(context)
        if (last > 0 && System.currentTimeMillis() - last < INTERVAL_MS) return null
        val text = runCatching { writer() }.getOrNull()
        if (text.isNullOrBlank()) return null
        return runCatching {
            val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.CHINA).format(Date())
            val file = File(dir(context), "auto-backup-$stamp.json")
            file.writeText(text)
            list(context).drop(KEEP).forEach { runCatching { it.delete() } }
            file
        }.onFailure { Log.e(TAG, "自动备份失败", it) }.getOrNull()
    }

    fun read(file: File): String = runCatching { file.readText() }.getOrDefault("")

    fun label(file: File): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(file.lastModified()))

    fun sizeText(file: File): String {
        val bytes = file.length()
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        return if (kb >= 1024) "%.1f MB".format(kb / 1024.0) else "%.1f KB".format(kb)
    }
}
