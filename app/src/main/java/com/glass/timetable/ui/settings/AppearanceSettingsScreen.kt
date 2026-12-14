package com.glass.timetable.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.glass.timetable.ui.components.GlassListCard
import com.glass.timetable.ui.components.GlassSection
import com.glass.timetable.ui.theme.ThemePalette
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold

/**
 * 「外观」二级页：主题色、深浅模式、液态玻璃档位、玻璃实验室入口，以及背景。
 *
 * 背景并进这里是因为它和上面三项是同一件事 —— 都作用于整个 App，都决定玻璃采样到什么。
 * 上一版把它单列一段，导致「课表」段尾巴上还得写一句小字解释「背景在下面」。
 */
@Composable
fun AppearanceSettingsScreen(
    vm: TimetableViewModel,
    onBack: () -> Unit,
    onOpenGlassLab: () -> Unit,
) {
    val themeIndex by vm.settings.themeIndex.collectAsState()
    val themeMode by vm.settings.themeMode.collectAsState()
    val glassStrength by vm.settings.glassStrength.collectAsState()
    val scope = rememberCoroutineScope()

    MochiLazyLargeTitleScaffold(
        background = Color.Transparent,
        title = "外观",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        item {
            GlassSection(
                header = "主题",
                footer = "主题色决定按钮、选中态、滑杆的强调色，也决定背景的基调。",
            ) {
                GlassListCard {
                    MochiListRow("主题色", value = ThemePalette.nameAt(themeIndex))
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ThemePalette.all.forEachIndexed { i, seed ->
                            Swatch(seed.color, selected = i == themeIndex) { vm.settings.setTheme(i) }
                        }
                    }
                    MochiListRow("深浅模式")
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        MochiSegmentedControl(
                            selectedIndex = themeMode,
                            onSelect = { vm.settings.setThemeMode(it) },
                            items = persistentListOf("跟随系统", "浅色", "深色"),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    MochiListRow(
                        "液态玻璃",
                        subtitle = when (glassStrength) {
                            0 -> "已关闭：卡片用实底，最省电"
                            1 -> "清晰：背景原样透出，只留折射和边光"
                            else -> "磨砂：背景做 8pt 模糊，像一块磨砂玻璃"
                        },
                    )
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        MochiSegmentedControl(
                            selectedIndex = glassStrength.coerceIn(0, 2),
                            onSelect = { target ->
                                // 换档 = 换一整套材质（MochiTheme 的 static 局部变量），全场几十块玻璃
                                // 会在同一帧重建。和分段动画挤在一帧就是「一点就顿一下」。
                                // 推后一帧：先让分段动起来，重建落在下一帧，两件事不抢同一帧。
                                scope.launch {
                                    withFrameNanos { }
                                    vm.settings.setGlassStrength(target)
                                }
                            },
                            items = persistentListOf("关", "清晰", "磨砂"),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    // 清晰档的观感参数单独占一页（实验室）。磨砂档是另一套配方，那些参数在那边
                    // 不参与计算，所以非清晰档这一行直接不显示 —— 卡片跟着变矮。
                    if (glassStrength == 1) {
                        MochiListRow(
                            "液态玻璃实验室",
                            subtitle = "材质预设 · 折射 · 色散 · 透镜 · 光源 · 涟漪",
                            chevron = true,
                            onClick = onOpenGlassLab,
                        )
                    }
                }
            }
        }

        // 背景：选图 / 五套预设。它自带 header 与 footer。
        item { WallpaperSection(vm) }

        item { Spacer(Modifier.height(32.dp)) }
    }
}
