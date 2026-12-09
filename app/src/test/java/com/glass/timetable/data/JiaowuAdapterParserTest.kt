package com.glass.timetable.data

import org.junit.Assert.assertEquals
import org.junit.Test

class JiaowuAdapterParserTest {
    @Test
    fun parseSchoolsStripsInlineComments() {
        val yaml = """
            schools:
              - id: "GLOBAL_TOOLS" # id 唯一值
                name: "通用工具与服务" # 名称
                initial: "T"
                resource_folder: "GLOBAL_TOOLS" # 资源文件夹名称
              - id: "BUPT"
                name: "北京邮电大学"
                initial: "B"
                resource_folder: "BUPT"
        """.trimIndent()

        val schools = JiaowuRepository.parseSchools(yaml)

        assertEquals(2, schools.size)
        assertEquals("GLOBAL_TOOLS", schools[0].id)
        assertEquals("通用工具与服务", schools[0].name)
        assertEquals("GLOBAL_TOOLS", schools[0].resourceFolder)
        assertEquals("北京邮电大学", schools[1].name)
    }

    @Test
    fun parseAdaptersKeepsFields() {
        val yaml = """
            adapters:
              - adapter_id: "zhengfang_01"
                adapter_name: "正方教务html通用获取"
                category: "GENERAL_TOOL"
                asset_js_path: "zhengfang_01.js"
                import_url: ""
                maintainer: "星河欲转"
                description: "输入教务网址，登录，切换到个人课表页面点击执行导入"
        """.trimIndent()

        val school = JiaowuSchool("zhengfang_jiaowu", "正方教务-通用教务", "zhengfang_jiaowu")
        val adapters = JiaowuRepository.parseAdapters(yaml, school)

        assertEquals(1, adapters.size)
        assertEquals("zhengfang_01", adapters[0].id)
        assertEquals("zhengfang_01.js", adapters[0].assetJsPath)
        assertEquals("", adapters[0].importUrl)
        assertEquals(school, adapters[0].school)
    }
}
