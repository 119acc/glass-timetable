package com.glass.timetable.data

/**
 * 绩点换算规则。
 *
 * 原来 `GradeCalculator.gradePoint` 里写死了一套 90/85/82/78/75/72/68/64/60 的分段
 * （北大式 4.0），成绩页还把这张表当工作表明文列出来 —— 换一所学校就整套算错，
 * 而且用户没法改，只能改代码。
 *
 * 这里把「规则」变成数据：每种规则自己给出 [maxPoint]、分数 → 绩点、以及给界面用的分档表。
 * 只放三套最常见的，不再往 UI 里堆更多选项。
 */
enum class GpaScheme(val label: String) {
    /** 标准 4.0（北大式细分段），本项目的默认规则。 */
    Standard4("标准 4.0"),

    /** 五档制：90 / 80 / 70 / 60 四刀。 */
    Five("五分制"),

    /** 4.3 制：在标准 4.0 之上多给一档 A+（95 起）。 */
    FourThree("4.3 制");

    val maxPoint: Double
        get() = when (this) {
            Standard4 -> 4.0
            Five -> 5.0
            FourThree -> 4.3
        }

    fun gradePoint(score: Float): Double = when (this) {
        Standard4 -> when {
            score >= 90f -> 4.0
            score >= 85f -> 3.7
            score >= 82f -> 3.3
            score >= 78f -> 3.0
            score >= 75f -> 2.7
            score >= 72f -> 2.3
            score >= 68f -> 2.0
            score >= 64f -> 1.5
            score >= 60f -> 1.0
            else -> 0.0
        }
        Five -> when {
            score >= 90f -> 5.0
            score >= 80f -> 4.0
            score >= 70f -> 3.0
            score >= 60f -> 2.0
            else -> 0.0
        }
        FourThree -> when {
            score >= 95f -> 4.3
            score >= 90f -> 4.0
            score >= 85f -> 3.7
            score >= 82f -> 3.3
            score >= 78f -> 3.0
            score >= 75f -> 2.7
            score >= 72f -> 2.3
            score >= 68f -> 2.0
            score >= 64f -> 1.5
            score >= 60f -> 1.0
            else -> 0.0
        }
    }

    /** 成绩页展示的分档表：分数区间 → 绩点。 */
    fun table(): List<Pair<String, String>> = when (this) {
        Standard4 -> listOf(
            "90 – 100" to "4.0",
            "85 – 89" to "3.7",
            "82 – 84" to "3.3",
            "78 – 81" to "3.0",
            "75 – 77" to "2.7",
            "72 – 74" to "2.3",
            "68 – 71" to "2.0",
            "64 – 67" to "1.5",
            "60 – 63" to "1.0",
            "60 以下" to "0",
        )
        Five -> listOf(
            "90 – 100" to "5.0",
            "80 – 89" to "4.0",
            "70 – 79" to "3.0",
            "60 – 69" to "2.0",
            "60 以下" to "0",
        )
        FourThree -> listOf(
            "95 – 100" to "4.3",
            "90 – 94" to "4.0",
            "85 – 89" to "3.7",
            "82 – 84" to "3.3",
            "78 – 81" to "3.0",
            "75 – 77" to "2.7",
            "72 – 74" to "2.3",
            "68 – 71" to "2.0",
            "64 – 67" to "1.5",
            "60 – 63" to "1.0",
            "60 以下" to "0",
        )
    }
}
