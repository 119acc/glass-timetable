package com.glass.timetable.data

import com.glass.timetable.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

/** 一次「检查更新」的结果。只有确实存在更新的版本时才会被创建。 */
data class UpdateInfo(
    /** 规范化后的版本号，例如 `1.0.1`（tag 的 `v` 前缀已去掉）。 */
    val version: String,
    /** Release 正文（可能很长，展示时按需截断）。 */
    val notes: String,
    /** 直链下载地址；Release 里没挂 APK 时为 null。 */
    val apkUrl: String?,
    /** Release 页面地址，作为下载失败时的兜底。 */
    val pageUrl: String,
)

/**
 * 检查更新。
 *
 * 这个 App 是本地优先的，除了教务导入之外不联网，所以更新检查只在两个时机请求一次
 * GitHub Releases API：**用户主动点「检查更新」**，以及**启动时静默查一次**
 * （12 小时冷却，见 [SettingsManager.lastUpdateCheckAt]）。
 * 没有后台轮询、没有定时任务、没有统计上报。
 * 请求失败（没网、被墙、限流）一律按「查不到」处理，由调用方提示，不影响任何本地功能。
 */
object UpdateChecker {

    const val PageUrl = "https://github.com/119acc/glass-timetable/releases/latest"
    private const val LatestApi = "https://api.github.com/repos/119acc/glass-timetable/releases/latest"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** 返回 null 表示已是最新（或版本号解析不出来）。异常交给调用方兜住。 */
    suspend fun check(current: String = BuildConfig.VERSION_NAME): UpdateInfo? =
        withContext(Dispatchers.IO) {
            val conn = (URL(LatestApi).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                // GitHub API 要求带 UA，否则直接 403
                setRequestProperty("User-Agent", "GlassTimetable/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            try {
                if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val root = json.parseToJsonElement(body).jsonObject
                val tag = root["tag_name"]?.jsonPrimitive?.contentOrNull ?: return@withContext null
                val remote = normalize(tag)
                if (!isNewer(remote, normalize(current))) return@withContext null
                // 优先直链 APK：用户点一下就能下，不用在 Release 页面里翻附件
                val apkUrl = root["assets"]?.jsonArray
                    ?.firstOrNull {
                        it.jsonObject["name"]?.jsonPrimitive?.contentOrNull?.endsWith(".apk") == true
                    }
                    ?.jsonObject?.get("browser_download_url")?.jsonPrimitive?.contentOrNull
                UpdateInfo(
                    version = remote,
                    notes = root["body"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    apkUrl = apkUrl,
                    pageUrl = root["html_url"]?.jsonPrimitive?.contentOrNull ?: PageUrl,
                )
            } finally {
                conn.disconnect()
            }
        }

    /** `v1.0.0` / `1.0.0-beta` / `V1.0` → `1.0.0` / `1.0.0` / `1.0` */
    internal fun normalize(version: String): String =
        version.trim()
            .removePrefix("v").removePrefix("V")
            .substringBefore('-').substringBefore('+')
            .trim()

    /**
     * `remote` 是否比 `local` 新。按点分段比大小，缺的段按 0 处理
     * （`1.0` 与 `1.0.0` 视为同一个版本）。任何一边解析不出数字就当「不是新版」，
     * 宁可漏提示也不要误报一个装不上的包。
     */
    internal fun isNewer(remote: String, local: String): Boolean {
        val a = remote.split('.').map { it.toIntOrNull() } 
        val b = local.split('.').map { it.toIntOrNull() }
        if (a.isEmpty() || b.isEmpty() || a.contains(null) || b.contains(null)) return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrNull(i) ?: 0
            val y = b.getOrNull(i) ?: 0
            if (x != y) return x!! > y!!
        }
        return false
    }
}
