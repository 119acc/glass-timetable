package com.glass.timetable.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.BuildConfig
import com.glass.timetable.data.UpdateCheck
import com.glass.timetable.data.UpdateChecker
import com.glass.timetable.data.UpdateInfo
import com.glass.timetable.ui.components.GlassListCard
import com.glass.timetable.ui.components.GlassSection
import com.glass.timetable.ui.components.UpdateDialog
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

/**
 * 「关于」二级页。
 *
 * 上一版这里摆着八行只读信息（应用名称、UI 组件、历法、数据存储…），占掉整屏最底部一大块；
 * 全是看一次就够的东西，却和「检查更新」这种偶尔要点的动作同等重量。
 * 现在只留版本、检查更新、技术栈、开源说明四行，技术栈收进一个弹窗。
 */
@Composable
fun AboutSettingsScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    var showStack by remember { mutableStateOf(false) }

    MochiLazyLargeTitleScaffold(
        background = Color.Transparent,
        title = "关于",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        item {
            // 页面大标题已经是「关于」，卡片不再重复一个同名小标题
            GlassSection(footer = null) {
                GlassListCard {
                    MochiListRow("应用名称", value = "液态玻璃课程表")
                    MochiListRow("版本", value = BuildConfig.VERSION_NAME)
                    // 只在用户点的时候请求一次 GitHub Releases，不做后台轮询
                    MochiListRow(
                        "检查更新",
                        value = if (checkingUpdate) "检查中…" else null,
                        subtitle = "多源并发查询，不后台联网、不轮询",
                        chevron = true,
                        onClick = {
                            if (!checkingUpdate) {
                                checkingUpdate = true
                                scope.launch {
                                    when (val r = runCatching { UpdateChecker.check() }.getOrNull()) {
                                        is UpdateCheck.Found -> updateInfo = r.info
                                        UpdateCheck.UpToDate ->
                                            toast(context, "已是最新版 ${BuildConfig.VERSION_NAME}")
                                        is UpdateCheck.Failed -> toast(context, "检查失败：${r.reason}")
                                        null -> toast(context, "检查失败，请检查网络")
                                    }
                                    checkingUpdate = false
                                }
                            }
                        },
                    )
                    MochiListRow(
                        "技术栈",
                        subtitle = "Mochi Compose · 6tail Lunar · Room",
                        chevron = true,
                        onClick = { showStack = true },
                    )
                    MochiListRow(
                        "开源说明",
                        subtitle = "本项目 MIT · 第三方 Apache-2.0 / MIT",
                        chevron = true,
                        onClick = { showLicenses = true },
                    )
                }
            }
        }

        // 作者与反馈：一行小字，不再各占一个整行 —— QQ 号本身只有 10 个字符，
        // 给它一条两行的列表行，信息密度和视觉重量完全不对等。
        item {
            Column(
                Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "作者 119acc",
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { openUrl(context, "https://github.com/119acc") }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        color = MochiTheme.colorScheme.primary,
                        style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    )
                    Text(
                        "·",
                        Modifier.padding(horizontal = 7.dp),
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                        style = TextStyle(fontSize = 13.sp),
                    )
                    Text(
                        "QQ 2062159055",
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                copyToClipboard(context, "2062159055")
                                toast(context, "QQ 号已复制")
                            }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        color = MochiTheme.colorScheme.primary,
                        style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    )
                }
                Text(
                    "点作者名打开 GitHub，点 QQ 号复制",
                    Modifier.padding(top = 3.dp),
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                    style = TextStyle(fontSize = 11.sp),
                )
            }
        }
        item {
            Text(
                "Made with Liquid Glass ✦ 本地优先 · 无账号 · 无广告",
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                color = MochiTheme.colorScheme.onSurfaceVariant,
                style = TextStyle(fontSize = 12.sp, textAlign = TextAlign.Center),
            )
        }
        item { Spacer(Modifier.height(32.dp)) }
    }

    if (showStack) {
        val actions = persistentListOf(
            MochiDialogAction("关闭", MochiDialogActionRole.Cancel) { showStack = false },
        )
        ui.feice.mochi.basic.MochiDialog(true, { showStack = false }, "技术栈", actions) {
            LicenseLine("UI 组件", "Mochi Compose")
            Text(
                "iOS 26 风格：液态玻璃、弹簧动效、G2 圆角",
                Modifier.padding(top = 2.dp, bottom = 8.dp),
                color = MochiTheme.colorScheme.onSurfaceVariant,
                style = TextStyle(fontSize = 12.sp),
            )
            LicenseLine("历法", "6tail Lunar")
            Text(
                "农历 / 节气 / 传统节日按天文历法实时推算，不联网、不内置年表",
                Modifier.padding(top = 2.dp, bottom = 8.dp),
                color = MochiTheme.colorScheme.onSurfaceVariant,
                style = TextStyle(fontSize = 12.sp),
            )
            LicenseLine("数据存储", "Room (本地 SQLite)")
        }
    }

    if (showLicenses) {
        val actions = persistentListOf(
            MochiDialogAction("关闭", MochiDialogActionRole.Cancel) { showLicenses = false },
            MochiDialogAction("完整说明", MochiDialogActionRole.Primary) {
                showLicenses = false
                openUrl(context, "https://github.com/119acc/glass-timetable/blob/main/THIRD-PARTY-NOTICES.md")
            },
        )
        ui.feice.mochi.basic.MochiDialog(true, { showLicenses = false }, "开源说明", actions) {
            LicenseLine("本应用", "MIT")
            LicenseLine("6tail Lunar（农历 / 节气 / 节日）", "MIT")
            LicenseLine("Mochi Compose / Icons", "Apache-2.0")
            LicenseLine("Capsule · Backdrop · Shapes", "Apache-2.0")
            LicenseLine("AndroidX Compose / Room / Glance", "Apache-2.0")
            LicenseLine("kotlinx-serialization", "Apache-2.0")
            LicenseLine("Ionicons 8.1.0", "MIT")
            LicenseLine("拾光课程表", "Apache-2.0 参照")
            LicenseLine("拾光教务适配脚本", "MIT 运行期拉取")
            Text(
                "致敬：Mochi Compose（feice11）提供了整套液态玻璃与动效；6tail Lunar（6tail）承担了全部农历、节气与传统节日的推算；拾光课程表（ShiGuangSchedule）公开了课程表样式体系与数据格式。没有这些开源项目，就没有这个 App。",
                Modifier.padding(top = 10.dp),
                color = MochiTheme.colorScheme.onSurfaceVariant,
                style = TextStyle(fontSize = 12.sp),
            )
            Text(
                "与 Apple Inc.、拾光课程表均无隶属关系，未使用 Apple 素材与字体。",
                Modifier.padding(top = 10.dp),
                color = MochiTheme.colorScheme.onSurfaceVariant,
                style = TextStyle(fontSize = 12.sp),
            )
        }
    }

    updateInfo?.let { info ->
        UpdateDialog(
            info = info,
            currentVersion = BuildConfig.VERSION_NAME,
            // 手动检查是用户自己要看的，关掉就是关掉，不记「别再提示」
            dismissLabel = "关闭",
            onDismiss = { updateInfo = null },
            onDownload = {
                updateInfo = null
                // 有直链就直下 APK，没有就打开 Release 页面
                openUrl(context, info.apkUrl ?: info.pageUrl)
            },
        )
    }
}
