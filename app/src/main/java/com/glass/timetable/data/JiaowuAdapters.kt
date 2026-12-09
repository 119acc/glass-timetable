package com.glass.timetable.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

/** 拾光适配仓库中的学校 / 通用工具。 */
data class JiaowuSchool(
    val id: String,
    val name: String,
    val resourceFolder: String,
)

/** 一个教务适配器（对应一份 JavaScript 脚本）。 */
data class JiaowuAdapter(
    val id: String,
    val name: String,
    val category: String,
    val assetJsPath: String,
    val importUrl: String,
    val maintainer: String,
    val description: String,
    val school: JiaowuSchool,
)

/**
 * 复用拾光课程表开源适配脚本（MIT）。
 * 仓库：https://github.com/ShiGuangSchedule/shiguang_warehouse
 */
object JiaowuRepository {

    /** 依次尝试的下载地址：优先 jsDelivr（国内可直连），失败再回退 GitHub 原站。 */
    private val bases = listOf(
        "https://cdn.jsdelivr.net/gh/ShiGuangSchedule/shiguang_warehouse@main/",
        "https://gcore.jsdelivr.net/gh/ShiGuangSchedule/shiguang_warehouse@main/",
        "https://raw.githubusercontent.com/ShiGuangSchedule/shiguang_warehouse/main/",
    )

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun loadSchools(): Result<List<JiaowuSchool>> =
        fetch("index/root_index.yaml").mapCatching { parseSchools(it) }

    suspend fun loadAdapters(school: JiaowuSchool): Result<List<JiaowuAdapter>> =
        fetch("resources/${school.resourceFolder}/adapters.yaml")
            .mapCatching { parseAdapters(it, school) }

    suspend fun loadScript(adapter: JiaowuAdapter): Result<String> =
        fetch("resources/${adapter.school.resourceFolder}/${adapter.assetJsPath}")

    /** 适配脚本通过 saveImportedCourses 交出的数据，字段与拾光 JSON 一致。 */
    fun parseCourses(text: String): List<ShiguangCourse> {
        val raw = text.trim()
        if (raw.isEmpty()) return emptyList()
        runCatching { json.decodeFromString<List<ShiguangCourse>>(raw) }
            .getOrNull()
            ?.let { return it }
        runCatching { json.decodeFromString<ShiguangFile>(raw) }
            .getOrNull()
            ?.let { return it.courses }
        return emptyList()
    }

    fun parseTimeSlots(text: String): List<ShiguangTimeSlot> =
        runCatching { json.decodeFromString<List<ShiguangTimeSlot>>(text.trim()) }.getOrDefault(emptyList())

    private suspend fun fetch(path: String): Result<String> = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        for (base in bases) {
            val result = runCatching {
                val connection = (URL(base + path).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    setRequestProperty("User-Agent", "GlassTimetable")
                }
                try {
                    if (connection.responseCode !in 200..299) {
                        error("HTTP ${connection.responseCode}")
                    }
                    connection.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    connection.disconnect()
                }
            }
            result.onSuccess { return@withContext Result.success(it) }
            lastError = result.exceptionOrNull()
        }
        Result.failure(lastError ?: error("网络请求失败"))
    }

    fun parseSchools(yaml: String): List<JiaowuSchool> {
        val result = mutableListOf<JiaowuSchool>()
        var id = ""
        var name = ""
        var folder = ""

        fun flush() {
            if (id.isNotBlank() && name.isNotBlank() && folder.isNotBlank()) {
                result += JiaowuSchool(id, name, folder)
            }
            id = ""
            name = ""
            folder = ""
        }

        yaml.lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.startsWith("- id:") -> {
                    flush()
                    id = yamlValue(line)
                }
                line.startsWith("name:") -> name = yamlValue(line)
                line.startsWith("resource_folder:") -> folder = yamlValue(line)
            }
        }
        flush()
        return result
    }

    fun parseAdapters(yaml: String, school: JiaowuSchool): List<JiaowuAdapter> {
        val result = mutableListOf<JiaowuAdapter>()
        var id = ""
        var name = ""
        var category = ""
        var jsPath = ""
        var importUrl = ""
        var maintainer = ""
        var description = ""

        fun flush() {
            if (id.isNotBlank() && jsPath.isNotBlank()) {
                result += JiaowuAdapter(
                    id = id,
                    name = name.ifBlank { id },
                    category = category,
                    assetJsPath = jsPath,
                    importUrl = importUrl,
                    maintainer = maintainer,
                    description = description,
                    school = school,
                )
            }
            id = ""
            name = ""
            category = ""
            jsPath = ""
            importUrl = ""
            maintainer = ""
            description = ""
        }

        yaml.lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.startsWith("- adapter_id:") -> {
                    flush()
                    id = yamlValue(line)
                }
                line.startsWith("adapter_name:") -> name = yamlValue(line)
                line.startsWith("category:") -> category = yamlValue(line)
                line.startsWith("asset_js_path:") -> jsPath = yamlValue(line)
                line.startsWith("import_url:") -> importUrl = yamlValue(line)
                line.startsWith("maintainer:") -> maintainer = yamlValue(line)
                line.startsWith("description:") -> description = yamlValue(line)
            }
        }
        flush()
        return result
    }

    private fun yamlValue(line: String): String {
        val raw = line.substringAfter(':').trim()
        if (raw.startsWith("\"")) {
            val end = raw.indexOf('"', 1)
            if (end > 0) return raw.substring(1, end)
        }
        if (raw.startsWith("'")) {
            val end = raw.indexOf('\'', 1)
            if (end > 0) return raw.substring(1, end)
        }
        // 去掉 YAML 行尾注释（如 ` # 名称`）
        return raw.substringBefore(" #").trim()
    }
}
