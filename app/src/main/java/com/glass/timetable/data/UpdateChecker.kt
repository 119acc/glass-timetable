package com.glass.timetable.data

import com.glass.timetable.BuildConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** 一次「检查更新」的结果。只有确实存在更新的版本时才会被创建。 */
data class UpdateInfo(
    /** 规范化后的版本号，例如 `1.0.1`（tag 的 `v` 前缀已去掉）。 */
    val version: String,
    /** Release 标题，可能为空。 */
    val title: String = "",
    /** Release 正文（Markdown，可能很长，展示时按需裁剪/滚动）。 */
    val notes: String,
    /** 直链下载地址；Release 里没挂 APK 时为 null。 */
    val apkUrl: String?,
    /** Release 页面地址，作为下载失败时的兜底。 */
    val pageUrl: String,
    /** 发布日期，`2026-12-20` 这种形式；解析不出来就是空串。 */
    val publishedAt: String = "",
    /** APK 字节数；Release 里没挂 APK 或没给 size 时为 0。 */
    val apkBytes: Long = 0L,
) {
    /** `3.1 MB` / `860 KB`，给弹窗里那行小字用。 */
    val apkSizeText: String
        get() = when {
            apkBytes <= 0L -> ""
            apkBytes >= 1024L * 1024L -> String.format("%.1f MB", apkBytes / 1024f / 1024f)
            else -> "${apkBytes / 1024L} KB"
        }
}

/** 检查结果三态。失败要跟「已是最新」分开，不然用户分不清是没更新还是没连上。 */
sealed interface UpdateCheck {
    data class Found(val info: UpdateInfo) : UpdateCheck
    data object UpToDate : UpdateCheck
    /** [reason] 是给人看的一句话，比如「网络不可用」「HTTP 403」。 */
    data class Failed(val reason: String) : UpdateCheck
}

/**
 * 检查更新。
 *
 * 这个 App 是本地优先的，除了教务导入之外不联网，所以更新检查只在两个时机请求一次：
 * **用户主动点「检查更新」**，以及**启动时静默查一次**（12 小时冷却，见 [SettingsManager.lastUpdateCheckAt]）。
 * 没有后台轮询、没有定时任务、没有统计上报。
 *
 * ## 为什么要多源
 * 仓库和 Release 都在 GitHub，但国内直连 `api.github.com` 经常是「连得上但一直不返回」，
 * 8 秒超时一到就报失败 —— 用户看到的就是「主动检查不顶用」。
 * 所以这里同时向直连 + 几个公共加速镜像发请求，**谁先给出合法 JSON 就用谁**，
 * 其余请求立刻取消。总耗时约等于最快那个源，而不是所有源串行相加。
 *
 * 镜像只是把同一个 URL 转发一遍，返回体和 GitHub 原样一致（仍然是 GitHub 的 Release 数据），
 * 不经过任何第三方加工，也不上传任何东西。镜像域名会失效，因此列表按「直连优先、镜像兜底」排，
 * 任何一个挂了都不影响其它源。
 */
object UpdateChecker {

    const val PageUrl = "https://github.com/119acc/glass-timetable/releases/latest"
    private const val Repo = "119acc/glass-timetable"
    private const val Api = "https://api.github.com/repos/$Repo/releases/latest"

    /** 直连在前；后面几个是常见的 GitHub 加速入口，只做转发。 */
    private val endpoints = listOf(
        Api,
        "https://gh-proxy.com/$Api",
        "https://ghfast.top/$Api",
        "https://api.kkgithub.com/repos/$Repo/releases/latest",
        "https://ghproxy.net/$Api",
    )

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** 单源超时。并发跑，所以这个是「最慢能忍多久」，不是「总共要等多久」。 */
    private const val TimeoutMs = 5000

    /**
     * 并发查所有源，第一个成功的结果（包括「已是最新」）就是最终结果。
     * 全部失败才返回 [UpdateCheck.Failed]。
     */
    suspend fun check(current: String = BuildConfig.VERSION_NAME): UpdateCheck = coroutineScope {
        val settled = CompletableDeferred<UpdateCheck>()
        val jobs = endpoints.map { url ->
            async(Dispatchers.IO) {
                runCatching { fetch(url, current) }.getOrNull()?.let {
                    // complete 返回 false 说明已经有更快的源抢先了，直接丢掉
                    settled.complete(it)
                }
            }
        }
        launch {
            jobs.awaitAll()
            if (!settled.isCompleted) {
                settled.complete(UpdateCheck.Failed("所有更新源都没有响应，请稍后再试"))
            }
        }
        val result = settled.await()
        jobs.forEach { it.cancel() }
        result
    }

    /** 单源请求。抛异常表示这个源不可用，交给 [check] 的竞速逻辑处理。 */
    private suspend fun fetch(url: String, current: String): UpdateCheck = withContext(Dispatchers.IO) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TimeoutMs
            readTimeout = TimeoutMs
            // GitHub API 要求带 UA，否则直接 403
            setRequestProperty("User-Agent", "GlassTimetable/${BuildConfig.VERSION_NAME}")
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        try {
            val code = conn.responseCode
            if (code == 404) return@withContext UpdateCheck.Failed("仓库还没有发布 Release")
            if (code !in 200..299) throw IOException("HTTP $code")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val root = json.parseToJsonElement(body).jsonObject
            val tag = root["tag_name"]?.jsonPrimitive?.contentOrNull ?: return@withContext UpdateCheck.Failed("Release 缺少版本号")
            val remote = normalize(tag)
            if (!isNewer(remote, normalize(current))) return@withContext UpdateCheck.UpToDate

            val asset = root["assets"]?.jsonArray
                ?.firstOrNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull?.endsWith(".apk") == true }
                ?.jsonObject
            UpdateCheck.Found(
                UpdateInfo(
                    version = remote,
                    title = root["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    notes = root["body"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    apkUrl = asset?.get("browser_download_url")?.jsonPrimitive?.contentOrNull,
                    pageUrl = root["html_url"]?.jsonPrimitive?.contentOrNull ?: PageUrl,
                    publishedAt = root["published_at"]?.jsonPrimitive?.contentOrNull?.take(10).orEmpty(),
                    apkBytes = asset?.get("size")?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L,
                ),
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
