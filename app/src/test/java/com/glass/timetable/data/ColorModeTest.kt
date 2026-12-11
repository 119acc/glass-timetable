package com.glass.timetable.data

import androidx.compose.ui.graphics.Color
import com.glass.timetable.data.entity.Course
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 配色模式三档必须真的能看出差别。
 *
 * 背景：旧实现里「鲜明」只把染色层的 alpha 乘 1.25（而 alpha 早就封顶在 1.0），
 * 「柔和」只往白里 lerp 0.45、不降饱和 —— 三档放在一起几乎一样，
 * 用户反馈「没有特别明显的变化」。这里把「一眼能分辨」写成断言：
 * 柔和必须明显更淡更灰，鲜明必须明显更艳。
 */
class ColorModeTest {

    private fun course(index: Int) = Course(
        name = "课程$index",
        weekday = 1,
        startPeriod = 1,
        endPeriod = 2,
        colorIndex = index,
    )

    /** HSV 的饱和度，独立于被测实现算一遍，避免用同一套公式自证 */
    private fun saturation(c: Color): Float {
        val max = maxOf(c.red, c.green, c.blue)
        val min = minOf(c.red, c.green, c.blue)
        return if (max <= 0f) 0f else (max - min) / max
    }

    /** 感知亮度（Rec. 601 近似），用来判断「柔和」是不是更淡 */
    private fun luma(c: Color): Float = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue

    @Test
    fun `soft is clearly paler and greyer than original`() {
        val original = GridStyle(colorMode = 0)
        val soft = GridStyle(colorMode = 1)
        // 取前 6 个彩色（末位石墨本身没饱和度，不参与）
        for (i in 0 until 6) {
            val c = course(i)
            val raw = CourseColors.displayTint(c, original, isDark = false)
            val softened = CourseColors.displayTint(c, soft, isDark = false)
            assertTrue(
                "色 $i 的柔和应当明显更低饱和：${saturation(softened)} vs ${saturation(raw)}",
                saturation(softened) < saturation(raw) - 0.10f,
            )
            assertTrue(
                "色 $i 的柔和应当更亮（往白里退）：${luma(softened)} vs ${luma(raw)}",
                luma(softened) > luma(raw) - 0.02f,
            )
        }
    }

    @Test
    fun `vivid is clearly more saturated than original`() {
        val original = GridStyle(colorMode = 0)
        val vivid = GridStyle(colorMode = 2)
        for (i in 0 until 6) {
            val c = course(i)
            val raw = CourseColors.displayTint(c, original, isDark = false)
            val punched = CourseColors.displayTint(c, vivid, isDark = false)
            assertTrue(
                "色 $i 的鲜明应当明显更高饱和：${saturation(punched)} vs ${saturation(raw)}",
                saturation(punched) > saturation(raw) + 0.10f || saturation(punched) >= 0.99f,
            )
        }
    }

    @Test
    fun `three modes are mutually different colors`() {
        val modes = listOf(0, 1, 2).map { m ->
            CourseColors.displayTint(course(0), GridStyle(colorMode = m), isDark = false)
        }
        assertTrue("三档不能出现同色", modes.distinct().size == 3)
    }

    @Test
    fun `mono mode collapses every course to the same color`() {
        val mono = GridStyle(colorMode = 3)
        val tint = Color(0xFF8E8E93)
        for (i in 0 until 6) {
            assertTrue(CourseColors.displayTint(course(i), mono, isDark = false) == tint)
        }
    }
}
