package com.glass.timetable.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun `normalize 去掉 v 前缀与预发布后缀`() {
        assertEquals("1.0.0", UpdateChecker.normalize("v1.0.0"))
        assertEquals("1.0.0", UpdateChecker.normalize("V1.0.0"))
        assertEquals("1.0.1", UpdateChecker.normalize(" v1.0.1 "))
        assertEquals("1.2.0", UpdateChecker.normalize("v1.2.0-rc1"))
        assertEquals("1.2.0", UpdateChecker.normalize("1.2.0+build5"))
    }

    @Test
    fun `远端更高才是新版`() {
        assertTrue(UpdateChecker.isNewer("1.0.1", "1.0.0"))
        assertTrue(UpdateChecker.isNewer("1.1.0", "1.0.9"))
        assertTrue(UpdateChecker.isNewer("2.0.0", "1.9.9"))
        assertFalse(UpdateChecker.isNewer("1.0.0", "1.0.0"))
        assertFalse(UpdateChecker.isNewer("1.0.0", "1.0.1"))
    }

    @Test
    fun `缺的段按 0 处理，不因为位数不同误判`() {
        assertFalse(UpdateChecker.isNewer("1.0", "1.0.0"))
        assertTrue(UpdateChecker.isNewer("1.0.1", "1.0"))
        assertTrue(UpdateChecker.isNewer("1.1", "1.0.9"))
    }

    @Test
    fun `解析不出数字时一律不提示更新`() {
        assertFalse(UpdateChecker.isNewer("debug", "1.0.0"))
        assertFalse(UpdateChecker.isNewer("1.0.1", "1.9.9-dev"))
        assertFalse(UpdateChecker.isNewer("", "1.0.0"))
    }

    @Test
    fun `本地开发版号更大时不会误报有新版本`() {
        // 本地流水号 1.9.9 与公开版本 1.0.x 并行，检查更新不能把本地版判成"旧"
        assertFalse(UpdateChecker.isNewer("1.0.1", "1.9.9"))
    }
}
