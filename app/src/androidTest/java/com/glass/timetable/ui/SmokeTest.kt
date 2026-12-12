package com.glass.timetable.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.glass.timetable.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * UI 冒烟：回答一个最低限度的问题——冷启动后四个主页能不能正常打开、切换时不崩。
 *
 * 不复刻视觉、不测像素，只锁住这几条最容易在重构里被打断的路径：
 *   - 首帧门之后底部 TabBar 的四个标签都出现；
 *   - 四个 Tab 逐个能点、切过去后各自页面的标志性文案能组合出来；
 *   - 连续来回切换不抛异常（页面转场 / 玻璃作用域没有在切换时炸掉）。
 *
 * 用 rule.waitUntil 而不是直接断言：冷启动有一帧可见门 + 页面淡入动画，直接断言会撞上
 * 「还没组合好」的时序；等节点出现才是稳定判定。玻璃动画常驻，所以断言一律走 waitUntil
 * 包裹，不依赖 waitForIdle（常驻动画会让它一直等）。
 */
@RunWith(AndroidJUnit4::class)
class SmokeTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    /** 等到某个 contentDescription 的节点出现 */
    private fun waitTab(label: String) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** 等到某段文字出现（模糊匹配，容忍标点/后缀差异） */
    private fun waitText(text: String) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** 点一个 Tab，不等动画 idle：waitTab 已经保证节点在树里 */
    private fun switchTab(label: String) {
        waitTab(label)
        compose.onNodeWithContentDescription(label).performClick()
    }

    @Test
    fun cold_start_shows_all_four_tabs() {
        // 冷启动后主导航至少把四个 Tab 都摆出来
        for (label in listOf("课表", "今日", "任务", "统计")) {
            compose.waitUntil(timeoutMillis = 10_000) {
                compose.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isNotEmpty()
            }
        }
        compose.onNodeWithContentDescription("课表").assertIsDisplayed()
    }

    @Test
    fun switch_tabs_each_page_renders() {
        // 断言用各页固定的大标题（"今日"/"任务"/"统计"），不受设备上是否有课 / 作业影响。
        // onNodeWithText 找的是文本节点，Tab 用的是 contentDescription，两者不冲突。
        waitTab("课表")

        switchTab("今日")
        waitText("今日")
        waitTab("今日")

        switchTab("任务")
        waitText("作业")
        waitTab("任务")

        switchTab("统计")
        waitText("统计")

        // 切回课表，确认来回切换后 TabBar 仍在
        switchTab("课表")
        waitTab("课表")
        compose.onNodeWithContentDescription("课表").assertIsDisplayed()
    }

    @Test
    fun rapid_tab_switching_does_not_crash() {
        waitTab("课表")
        // 连续来回切三轮，验证转场 / 玻璃作用域不会在快速切换里抛异常
        repeat(3) {
            for (label in listOf("今日", "任务", "统计", "课表")) {
                switchTab(label)
            }
        }
        // 走完仍能找到 TabBar 即视为没崩
        waitTab("课表")
        compose.onNodeWithContentDescription("课表").assertIsDisplayed()
    }
}
