package com.glass.timetable.ui.imports

import com.glass.timetable.ui.components.GlassListCard
import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.glass.timetable.data.CourseImportResult
import com.glass.timetable.data.JiaowuAdapter
import com.glass.timetable.data.JiaowuRepository
import com.glass.timetable.data.JiaowuSchool
import com.glass.timetable.data.ShiguangFile
import com.glass.timetable.data.ShiguangJson
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Period
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogScrollContent
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.list.MochiListButton
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme
import org.json.JSONArray
import org.json.JSONObject

private data class ImportSession(val adapter: JiaowuAdapter, val url: String)

private data class JsAlert(
    val title: String,
    val message: String,
    val button: String,
    val onResult: (Boolean) -> Unit,
)

private data class JsPrompt(
    val title: String,
    val message: String,
    val defaultValue: String,
    val onResult: (String?) -> Unit,
)

private data class JsSelection(
    val title: String,
    val options: List<String>,
    val defaultIndex: Int,
    val onResult: (Int?) -> Unit,
)

private data class PendingScriptImport(
    val result: CourseImportResult,
    val onResult: (Boolean) -> Unit,
)

/**
 * 教务系统一键导入：直接复用拾光课程表的开源适配脚本（MIT）。
 * 适配脚本运行在 WebView 中，通过 shiguangBridge 把解析结果回传。
 */
@Composable
fun JiaowuImportScreen(vm: TimetableViewModel, onBack: () -> Unit) {
    var session by remember { mutableStateOf<ImportSession?>(null) }
    val current = session
    if (current != null) {
        JiaowuWebScreen(vm, current, onExit = { session = null })
    } else {
        JiaowuPicker(vm, onBack = onBack, onStart = { session = it })
    }
}

@Composable
private fun JiaowuPicker(
    vm: TimetableViewModel,
    onBack: () -> Unit,
    onStart: (ImportSession) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var schools by remember { mutableStateOf<List<JiaowuSchool>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var loadingSchool by remember { mutableStateOf<String?>(null) }
    var choices by remember { mutableStateOf<List<JiaowuAdapter>?>(null) }
    var urlPrompt by remember { mutableStateOf<JiaowuAdapter?>(null) }

    fun loadSchools() {
        scope.launch {
            loading = true
            error = null
            JiaowuRepository.loadSchools()
                .onSuccess { schools = it }
                .onFailure { error = it.message ?: "网络请求失败" }
            loading = false
        }
    }

    LaunchedEffect(Unit) { loadSchools() }

    fun openAdapter(adapter: JiaowuAdapter) {
        if (adapter.importUrl.isBlank()) {
            urlPrompt = adapter
        } else {
            onStart(ImportSession(adapter, adapter.importUrl))
        }
    }

    fun pickSchool(school: JiaowuSchool) {
        scope.launch {
            loadingSchool = school.id
            JiaowuRepository.loadAdapters(school)
                .onSuccess { list ->
                    when {
                        list.isEmpty() -> Toast.makeText(context, "该学校暂无可用适配器", Toast.LENGTH_SHORT).show()
                        list.size == 1 -> openAdapter(list.first())
                        else -> choices = list
                    }
                }
                .onFailure {
                    Toast.makeText(context, "拉取适配器失败：${it.message}", Toast.LENGTH_LONG).show()
                }
            loadingSchool = null
        }
    }

    val filtered = remember(schools, query) {
        if (query.isBlank()) schools
        else schools.filter { it.name.contains(query, true) || it.id.contains(query, true) }
    }

    MochiLazyLargeTitleScaffold(
        background = Color.Transparent,
        title = "教务一键导入",
        subtitle = "适配脚本来自拾光课程表开源仓库（MIT）",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        item {
            MochiTextField(
                query,
                { query = it },
                placeholder = "搜索学校名称 / 编号",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        when {
            loading -> item {
                Text("正在获取适配列表…", Modifier.padding(16.dp), color = MochiTheme.colorScheme.onSurfaceVariant)
            }
            error != null -> item {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("拉取失败：$error", color = MochiTheme.colorScheme.error)
                    MochiButton(onClick = { loadSchools() }) { Text("重试") }
                }
            }
            filtered.isEmpty() -> item {
                Text("没有匹配的学校", Modifier.padding(16.dp), color = MochiTheme.colorScheme.onSurfaceVariant)
            }
            else -> item {
                MochiListSection(
                    header = "选择学校",
                    footer = "首次使用请先在打开的教务网页中登录；通用教务需要手动填写网址",
                ) {
                    GlassListCard {
                        filtered.forEach { school ->
                            MochiListRow(
                                title = school.name,
                                value = school.id,
                                chevron = true,
                                loading = loadingSchool == school.id,
                                enabled = loadingSchool == null,
                                onClick = { pickSchool(school) },
                            )
                        }
                    }
                }
            }
        }
    }

    choices?.let { list ->
        MochiDialog(
            visible = true,
            onDismissRequest = { choices = null },
            title = "选择适配器",
            actions = persistentListOf(
                MochiDialogAction("取消", MochiDialogActionRole.Cancel) { choices = null },
            ),
        ) {
            MochiDialogScrollContent {
                list.forEach { adapter ->
                    MochiListRow(
                        title = adapter.name,
                        subtitle = adapter.description,
                        chevron = true,
                        onClick = {
                            choices = null
                            openAdapter(adapter)
                        },
                    )
                }
            }
        }
    }

    urlPrompt?.let { adapter ->
        var url by remember(adapter) { mutableStateOf("https://") }
        MochiDialog(
            visible = true,
            onDismissRequest = { urlPrompt = null },
            title = adapter.name,
            actions = persistentListOf(
                MochiDialogAction("取消", MochiDialogActionRole.Cancel) { urlPrompt = null },
                MochiDialogAction(
                    "打开",
                    MochiDialogActionRole.Primary,
                    enabled = url.isNotBlank(),
                ) {
                    urlPrompt = null
                    val target = url.trim()
                    val normalized = if (target.startsWith("http://") || target.startsWith("https://")) {
                        target
                    } else {
                        "https://$target"
                    }
                    onStart(ImportSession(adapter, normalized))
                },
            ),
        ) {
            MochiDialogScrollContent {
                Text(
                    "请输入教务系统登录页网址",
                    Modifier.padding(bottom = 8.dp),
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
                MochiTextField(url, { url = it }, placeholder = "https://jw.example.edu.cn")
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun JiaowuWebScreen(
    vm: TimetableViewModel,
    session: ImportSession,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var webView by remember { mutableStateOf<WebView?>(null) }
    var script by remember { mutableStateOf<String?>(null) }
    var scriptError by remember { mutableStateOf<String?>(null) }
    var ready by remember { mutableStateOf(false) }
    var alert by remember { mutableStateOf<JsAlert?>(null) }
    var prompt by remember { mutableStateOf<JsPrompt?>(null) }
    var selection by remember { mutableStateOf<JsSelection?>(null) }
    var pending by remember { mutableStateOf<PendingScriptImport?>(null) }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun resolve(id: Int, jsValue: String) {
        webView?.post { webView?.evaluateJavascript("window.__sgResolve($id, $jsValue)", null) }
    }

    val bridge = remember {
        object {
            @JavascriptInterface
            fun showToast(message: String?) {
                webView?.post { toast(message.orEmpty()) }
            }

            @JavascriptInterface
            fun notifyTaskCompletion() {
                webView?.post { toast("导入流程已结束") }
            }

            @JavascriptInterface
            fun showAlert(id: Int, title: String?, message: String?, button: String?) {
                webView?.post {
                    alert = JsAlert(
                        title = title.orEmpty(),
                        message = message.orEmpty(),
                        button = button?.ifBlank { "确定" } ?: "确定",
                    ) { confirmed -> resolve(id, if (confirmed) "true" else "false") }
                }
            }

            @JavascriptInterface
            fun showPrompt(
                id: Int,
                title: String?,
                message: String?,
                defaultValue: String?,
            ) {
                webView?.post {
                    prompt = JsPrompt(
                        title = title.orEmpty(),
                        message = message.orEmpty(),
                        defaultValue = defaultValue.orEmpty(),
                    ) { value -> resolve(id, value?.let { JSONObject.quote(it) } ?: "null") }
                }
            }

            @JavascriptInterface
            fun showSingleSelection(id: Int, title: String?, options: String?, defaultIndex: Int) {
                webView?.post {
                    val items = runCatching {
                        val array = JSONArray(options.orEmpty())
                        (0 until array.length()).map { array.optString(it) }
                    }.getOrDefault(emptyList())
                    selection = JsSelection(
                        title = title.orEmpty(),
                        options = items,
                        defaultIndex = defaultIndex.coerceAtLeast(0),
                    ) { index -> resolve(id, index?.toString() ?: "null") }
                }
            }

            @JavascriptInterface
            fun saveCourseConfig(id: Int, json: String?) {
                webView?.post {
                    val sem = vm.activeSemester.value
                    val obj = runCatching { JSONObject(json.orEmpty()) }.getOrNull()
                    if (sem != null && obj != null) {
                        val start = ShiguangJson.parseStartDate(obj.optString("semesterStartDate"))
                        val total = obj.optInt("semesterTotalWeeks", 0)
                        if (start != null || total in 1..52) {
                            vm.upsertSemester(
                                sem.copy(
                                    startDate = start?.let { WeekUtils.startOfWeek(it) } ?: sem.startDate,
                                    totalWeeks = if (total in 1..52) total else sem.totalWeeks,
                                    isActive = true,
                                )
                            )
                        }
                    }
                    resolve(id, "true")
                }
            }

            @JavascriptInterface
            fun savePresetTimeSlots(id: Int, json: String?) {
                webView?.post {
                    val periods = JiaowuRepository.parseTimeSlots(json.orEmpty())
                        .filter {
                            it.number > 0 &&
                                WeekUtils.parseTime(it.startTime) >= 0 &&
                                WeekUtils.parseTime(it.endTime) > WeekUtils.parseTime(it.startTime)
                        }
                        .sortedBy { it.number }
                        .map { Period(it.number, it.startTime, it.endTime, "") }
                    if (periods.isNotEmpty()) vm.replacePeriods(periods)
                    resolve(id, if (periods.isNotEmpty()) "true" else "false")
                }
            }

            /** 组合作息（按日期覆盖节次）暂不支持，返回失败让脚本跳过，不影响其它数据。 */
            @JavascriptInterface
            fun saveComboSchedule(id: Int, json: String?) {
                webView?.post { resolve(id, "false") }
            }

            @JavascriptInterface
            fun saveImportedCourses(id: Int, json: String?) {
                webView?.post {
                    val sem = vm.activeSemester.value
                    if (sem == null) {
                        toast("请先创建学期")
                        resolve(id, "false")
                        return@post
                    }
                    val parsed = JiaowuRepository.parseCourses(json.orEmpty())
                    val result = ShiguangJson.toCourses(
                        ShiguangFile(courses = parsed),
                        sem.id,
                        sem.totalWeeks,
                    )
                    if (result.courses.isEmpty()) {
                        toast("未识别到课程，请确认已登录并停留在课表页面")
                        resolve(id, "false")
                    } else {
                        pending = PendingScriptImport(result) { accepted ->
                            resolve(id, if (accepted) "true" else "false")
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(session.adapter.id) {
        JiaowuRepository.loadScript(session.adapter)
            .onSuccess { script = it }
            .onFailure { scriptError = it.message ?: "脚本加载失败" }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                stopLoading()
                loadUrl("about:blank")
                destroy()
            }
            webView = null
        }
    }

    Column(
        Modifier.fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MochiIconButton(onClick = onExit) {
                MochiIonicon("chevron-back", tint = MochiTheme.colorScheme.onSurface)
            }
            Column(Modifier.weight(1f)) {
                Text(session.adapter.name, color = MochiTheme.colorScheme.onSurface)
                Text(
                    when {
                        scriptError != null -> "脚本加载失败：$scriptError"
                        script == null -> "正在加载适配脚本…"
                        !ready -> "等待网页加载…"
                        else -> "已就绪，登录后点击底部按钮"
                    },
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String?) {
                            view.evaluateJavascript(SHIM_JS, null)
                            ready = true
                        }
                    }
                    addJavascriptInterface(bridge, "NativeBridge")
                    loadUrl(session.url)
                    webView = this
                }
            },
            update = { webView = it },
        )

        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MochiButton(
                enabled = ready && script != null,
                onClick = {
                    val js = script ?: return@MochiButton
                    webView?.evaluateJavascript(SHIM_JS + "\n" + js, null)
                },
            ) { Text("一键导入") }
            Text(
                "在网页中登录并打开课表后运行",
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    alert?.let { dialog ->
        MochiDialog(
            visible = true,
            onDismissRequest = {
                alert = null
                dialog.onResult(false)
            },
            title = dialog.title,
            actions = persistentListOf(
                MochiDialogAction(dialog.button, MochiDialogActionRole.Primary) {
                    alert = null
                    dialog.onResult(true)
                },
            ),
        ) {
            Text(dialog.message, Modifier.padding(16.dp))
        }
    }

    prompt?.let { dialog ->
        var text by remember(dialog) { mutableStateOf(dialog.defaultValue) }
        MochiDialog(
            visible = true,
            onDismissRequest = {
                prompt = null
                dialog.onResult(null)
            },
            title = dialog.title,
            actions = persistentListOf(
                MochiDialogAction("取消", MochiDialogActionRole.Cancel) {
                    prompt = null
                    dialog.onResult(null)
                },
                MochiDialogAction("确定", MochiDialogActionRole.Primary) {
                    prompt = null
                    dialog.onResult(text)
                },
            ),
        ) {
            MochiDialogScrollContent {
                Text(
                    dialog.message,
                    Modifier.padding(bottom = 8.dp),
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
                MochiTextField(text, { text = it })
            }
        }
    }

    selection?.let { dialog ->
        MochiDialog(
            visible = true,
            onDismissRequest = {
                selection = null
                dialog.onResult(null)
            },
            title = dialog.title,
            actions = persistentListOf(
                MochiDialogAction("取消", MochiDialogActionRole.Cancel) {
                    selection = null
                    dialog.onResult(null)
                },
            ),
        ) {
            MochiDialogScrollContent {
                dialog.options.forEachIndexed { index, label ->
                    MochiListRow(
                        title = label,
                        checked = index == dialog.defaultIndex,
                        onClick = {
                            selection = null
                            dialog.onResult(index)
                        },
                    )
                }
            }
        }
    }

    pending?.let { dialog ->
        val count = dialog.result.courses.size
        val skipped = dialog.result.skippedRows
        MochiDialog(
            visible = true,
            onDismissRequest = {
                pending = null
                dialog.onResult(false)
            },
            title = "确认导入",
            actions = persistentListOf(
                MochiDialogAction("取消", MochiDialogActionRole.Cancel) {
                    pending = null
                    dialog.onResult(false)
                },
                MochiDialogAction("合并导入", MochiDialogActionRole.Default) {
                    scope.launch {
                        val ok = vm.importCourses(dialog.result.courses, replaceExisting = false)
                        toast(if (ok) "已合并 $count 条排课" else "导入失败")
                        pending = null
                        dialog.onResult(ok)
                    }
                },
                MochiDialogAction("替换导入", MochiDialogActionRole.Primary) {
                    scope.launch {
                        val ok = vm.importCourses(dialog.result.courses, replaceExisting = true)
                        toast(if (ok) "已替换为 $count 条排课" else "导入失败")
                        pending = null
                        dialog.onResult(ok)
                    }
                },
            ),
        ) {
            Text(
                "识别到 $count 条排课" + if (skipped > 0) "，跳过 $skipped 条格式不完整的数据。" else "。",
                Modifier.padding(16.dp),
            )
        }
    }
}

private const val SHIM_JS = """
(function(){
  if (window.shiguangBridgePromise) return;
  var seq = 0;
  var pending = {};
  window.__sgResolve = function(id, value) {
    var cb = pending[id];
    if (!cb) return;
    delete pending[id];
    try { cb(value); } catch (e) { console.log(e); }
  };
  function call(method, args) {
    return new Promise(function(resolve) {
      var id = ++seq;
      pending[id] = resolve;
      try {
        NativeBridge[method].apply(NativeBridge, [id].concat(args));
      } catch (e) {
        delete pending[id];
        resolve(null);
      }
    });
  }
  window.shiguangBridgePromise = {
    showAlert: function(t, m, b) {
      return call('showAlert', [String(t == null ? '' : t), String(m == null ? '' : m), String(b == null ? '确定' : b)]);
    },
    showPrompt: function(t, m, d) {
      return call('showPrompt', [String(t == null ? '' : t), String(m == null ? '' : m), String(d == null ? '' : d)]);
    },
    showSingleSelection: function(t, o, d) {
      return call('showSingleSelection', [String(t == null ? '' : t), String(o == null ? '[]' : o), (d == null ? 0 : d)]);
    },
    saveCourseConfig: function(j) {
      return call('saveCourseConfig', [String(j == null ? '{}' : j)]);
    },
    savePresetTimeSlots: function(j) {
      return call('savePresetTimeSlots', [String(j == null ? '[]' : j)]);
    },
    saveComboSchedule: function(j) {
      return call('saveComboSchedule', [String(j == null ? '{}' : j)]);
    },
    saveImportedCourses: function(j) {
      return call('saveImportedCourses', [String(j == null ? '[]' : j)]);
    }
  };
  window.shiguangBridge = {
    showToast: function(m) { try { NativeBridge.showToast(String(m == null ? '' : m)); } catch (e) {} },
    notifyTaskCompletion: function() { try { NativeBridge.notifyTaskCompletion(); } catch (e) {} }
  };
})();
"""
