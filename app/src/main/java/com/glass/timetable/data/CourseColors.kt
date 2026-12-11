package com.glass.timetable.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.glass.timetable.data.entity.Course
import kotlin.math.absoluteValue

/**
 * 课程配色解析，参照拾光的「颜色池 + 课程存索引」方案：
 * - [Course.colorIndex] >= 0：直接取颜色池里的那一组（改池子即时换色）
 * - [Course.color] != 0：用户在编辑器里挑的自定义色，优先级最高
 * - 都没有：按课程名稳定散列到颜色池
 */
object CourseColors {

    fun autoIndexFor(name: String): Int {
        // 末位是中性石墨色，留给用户手动挑；自动配色只用前面这些彩色，
        // 否则碰巧落到石墨上的课会是一块灰白块，看着像没上色。
        val size = (GridStyle.DefaultPalette.size - 1).coerceAtLeast(1)
        val key = name.trim()
        if (key.isEmpty()) return 0
        // FNV-1a：比 String.hashCode 分布更均匀，中文课程名不会挤在同一两个色上
        var hash = 0x811C9DC5.toInt()
        for (ch in key) {
            hash = hash xor ch.code
            hash *= 0x01000193
        }
        return (hash.absoluteValue) % size
    }

    /**
     * 给一批课程分配颜色池下标，用于导入后的自动配色。
     *
     * 规则：
     * - 同名课程（同一门课排在多个时间段）共用一种颜色；
     * - 用户已经指定过 colorIndex 的课程保持原样；
     * - 其余课程优先挑「当前用得最少」的色，并且避开上一门课刚用过的色，
     *   使相邻课程在视觉上能区分开，不会出现半屏都是同一种颜色。
     */
    fun assignPalette(
        courses: List<Course>,
        size: Int = GridStyle.DefaultPalette.size,
    ): List<Course> {
        if (size <= 0) return courses
        val byName = HashMap<String, Int>()
        val counts = IntArray(size)
        var last = -1

        // 第一遍：先登记课程自己带的下标，统计各自用量
        courses.forEach { c ->
            val key = c.name.trim()
            if (c.colorIndex in 0 until size) {
                counts[c.colorIndex]++
                byName.putIfAbsent(key, c.colorIndex)
            }
        }

        return courses.map { c ->
            val key = c.name.trim()
            if (c.colorIndex in 0 until size) {
                last = c.colorIndex
                return@map c
            }
            byName[key]?.let { shared ->
                counts[shared]++
                last = shared
                return@map c.copy(colorIndex = shared)
            }
            val picked = pickIndex(counts, last)
            counts[picked]++
            byName[key] = picked
            last = picked
            c.copy(colorIndex = picked)
        }
    }

    /** 用量最少的候选里，优先挑离上一门课最远的色相，避免相邻同色。 */
    private fun pickIndex(counts: IntArray, last: Int): Int {
        val min = counts.min()
        val candidates = counts.indices.filter { counts[it] == min }
        if (last < 0 || candidates.size == 1) return candidates.first()
        return candidates.maxByOrNull { candidate ->
            val gap = (candidate - last + counts.size) % counts.size
            minOf(gap, counts.size - gap)
        } ?: candidates.first()
    }

    fun indexOf(course: Course): Int =
        if (course.colorIndex >= 0) course.colorIndex else autoIndexFor(course.name)

    /** 未叠加 colorMode 的原始色 */
    fun tintOf(course: Course, style: GridStyle, isDark: Boolean): Color {
        if (course.color != 0) return Color(course.color)
        val tone = style.paletteTone(indexOf(course))
        return Color(if (isDark) tone.dark else tone.light)
    }

    /** 叠加「原色 / 柔和 / 鲜明 / 单色」后的最终块底色 */
    fun displayTint(
        course: Course,
        style: GridStyle,
        isDark: Boolean,
        mono: Color = Color(0xFF8E8E93),
    ): Color {
        val raw = tintOf(course, style, isDark)
        return when (style.colorMode) {
            1 -> soft(raw, isDark)
            2 -> vivid(raw, isDark)
            3 -> mono
            else -> raw
        }
    }

    /**
     * 柔和：降饱和 + 往白/黑里混，做成粉彩。
     *
     * 旧实现只是 `lerp(raw, white, 0.45)` —— 只提亮不降饱和，出来的还是一块「发白的饱和色」，
     * 和原色放一起只有明度差、没有质感差，用户根本分不出这两档。
     * 这里先在 HSV 里把饱和度压到 55%，再混 30% 的白（深色模式混 20% 的深灰），
     * 才是真的「柔和」：颜色变淡、变灰，像水彩而不是被冲淡的马克笔。
     */
    private fun soft(raw: Color, isDark: Boolean): Color {
        val desaturated = withSaturation(raw, 0.55f)
        return lerp(desaturated, if (isDark) Color(0xFF16161A) else Color.White, if (isDark) 0.20f else 0.30f)
    }

    /**
     * 鲜明：提饱和，深色模式再提一点亮度。
     *
     * 旧实现「鲜明」只靠 alphaFactor 1.25（染色层厚 25%），可 tint alpha 早就封顶在 1.0，
     * 实际几乎没变 —— 这是「原色/柔和/鲜明都一样」的另一半原因。
     * 现在把饱和度拉到 1.55 倍（颜色池本来在 0.45~0.55 的中间饱和度，乘完约 0.75~0.85），
     * 深色模式再提 10% 明度保持发光感，浅色模式保持原明度不压暗，黑字对比度不受影响。
     */
    private fun vivid(raw: Color, isDark: Boolean): Color {
        val saturated = withSaturation(raw, 1.55f)
        return if (isDark) lighten(saturated, 0.10f) else saturated
    }

    /** 只改饱和度，色相与明度不动（HSV 空间，sRGB 分量直接算，不引入 android.graphics 以保持单测可跑） */
    private fun withSaturation(color: Color, factor: Float): Color {
        val hsv = toHsv(color)
        return fromHsv(hsv[0], (hsv[1] * factor).coerceIn(0f, 1f), hsv[2], color.alpha)
    }

    /** 往白里混，保持色相和饱和度（HSV 的 value 提升），比 RGB lerp 更不容易洗成灰 */
    private fun lighten(color: Color, amount: Float): Color {
        val hsv = toHsv(color)
        return fromHsv(hsv[0], hsv[1], (hsv[2] + (1f - hsv[2]) * amount).coerceIn(0f, 1f), color.alpha)
    }

    private fun toHsv(color: Color): FloatArray {
        val r = color.red
        val g = color.green
        val b = color.blue
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val d = max - min
        val h = when {
            d < 1e-6f -> 0f
            max == r -> 60f * (((g - b) / d) % 6f)
            max == g -> 60f * ((b - r) / d + 2f)
            else -> 60f * ((r - g) / d + 4f)
        }
        val s = if (max <= 0f) 0f else d / max
        return floatArrayOf(if (h < 0f) h + 360f else h, s, max)
    }

    private fun fromHsv(h: Float, s: Float, v: Float, alpha: Float): Color {
        val c = v * s
        val hp = ((h % 360f) + 360f) % 360f / 60f
        val x = c * (1f - kotlin.math.abs(hp % 2f - 1f))
        val (r1, g1, b1) = when (hp.toInt()) {
            0 -> Triple(c, x, 0f)
            1 -> Triple(x, c, 0f)
            2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c)
            4 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val m = v - c
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
            alpha = alpha.coerceIn(0f, 1f),
        )
    }

    /**
     * 不透明度的倍率。
     *
     * 三档的区别不该只靠这个倍率表达（那正是「三档看着一样」的原因），
     * 它只做小幅微调：柔和稍淡、鲜明稍实。
     */
    fun alphaFactor(style: GridStyle): Float = when (style.colorMode) {
        1 -> 0.88f
        2 -> 1.10f
        else -> 1f
    }
}
