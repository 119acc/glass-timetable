package com.glass.timetable.data

import androidx.room.migration.Migration
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 升级链路回归测试：从最老的 v1 建库，塞进真实数据，逐级迁移到 v5。
 *
 * 这个 App 的数据全在本机，跨版本升级一旦丢数据就找不回来。Room 的 AutoMigration
 * 是编译期生成的，只有真正跑一遍 1→2→3→4→5 才能确认：
 *   - 老表（courses / homework / exams）的行和字段都还在；
 *   - 新表（grades / 停课 / 调课）都建好了；
 *   - v5 新增的 colorIndex 有默认值 -1，老课程不会因为新增非空列而读不出来。
 *
 * 迁移对象照抄 KSP 生成的 AppDatabase_AutoMigration_*_Impl，保证测的就是真实链路。
 * 校验走原生 SQL，不依赖 DAO 的 Flow/suspend API，让测试只回答一个问题：数据还在不在。
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val dbName = "migration_test.db"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
    )

    private val migrations = arrayOf(
        MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
    )

    private fun migrateToV5(): SupportSQLiteDatabase {
        var finalDb: SupportSQLiteDatabase? = null
        for (target in 2..5) {
            val step = helper.runMigrationsAndValidate(dbName, target, true, *migrations)
            if (target == 5) finalDb = step else step.close()
        }
        return finalDb!!
    }

    @Test
    fun migrate_1_to_5_keeps_course_and_adds_default_colorIndex() {
        helper.createDatabase(dbName, 1).use { db ->
            db.execSQL(
                "INSERT INTO semesters (id, name, startDate, totalWeeks, isActive) " +
                    "VALUES (1, '测试学期', 0, 20, 1)",
            )
            db.execSQL(
                "INSERT INTO courses (id, semesterId, name, teacher, classroom, weekday, " +
                    "startPeriod, endPeriod, weekStart, weekEnd, weekParity, extraWeeks, " +
                    "note, color, credits, createdAt) VALUES " +
                    "(1, 1, '高等数学', '张老师', '教三-201', 1, 1, 2, 1, 20, 0, '', '备注', 0, 4.0, 0)",
            )
        }

        migrateToV5().use { db ->
            db.query("SELECT name, teacher, classroom, weekday, endPeriod, colorIndex FROM courses WHERE id = 1").use { c ->
                assertTrue("老课程应保留", c.moveToFirst())
                assertEquals("高等数学", c.getString(0))
                assertEquals("张老师", c.getString(1))
                assertEquals("教三-201", c.getString(2))
                assertEquals(1, c.getInt(3))
                assertEquals(2, c.getInt(4))
                // v5 新增非空列给老课程的默认值（-1 = 未选配色，运行时按 color 回退）
                assertEquals(-1, c.getInt(5))
            }
            assertTableExists(db, "grades")
            assertTableExists(db, "course_cancellations")
            assertTableExists(db, "course_reschedules")
        }
    }

    @Test
    fun migrate_1_to_5_keeps_homework_and_exam() {
        helper.createDatabase(dbName, 1).use { db ->
            db.execSQL(
                "INSERT INTO homework (id, title, courseId, dueAt, note, done, priority, createdAt) " +
                    "VALUES (1, '作业一', 0, 0, '', 0, 1, 0)",
            )
            db.execSQL(
                "INSERT INTO exams (id, title, courseId, classroom, date, startTime, endTime, note) " +
                    "VALUES (1, '期中考试', 0, '教三-201', 0, '09:00', '11:00', '')",
            )
        }

        migrateToV5().use { db ->
            db.query("SELECT title FROM homework WHERE id = 1").use { c ->
                assertTrue("老作业应保留", c.moveToFirst())
                assertEquals("作业一", c.getString(0))
            }
            db.query("SELECT title FROM exams WHERE id = 1").use { c ->
                assertTrue("老考试应保留", c.moveToFirst())
                assertEquals("期中考试", c.getString(0))
            }
        }
    }

    private fun assertTableExists(db: SupportSQLiteDatabase, table: String) {
        db.query(
            "SELECT count(*) FROM sqlite_master WHERE type = 'table' AND name = ?",
            arrayOf(table),
        ).use { c ->
            assertTrue("升级后应有表 $table", c.moveToFirst() && c.getInt(0) == 1)
        }
    }
}

// 与 KSP 生成的 AppDatabase_AutoMigration_*_Impl 完全等价的 SQL。
// 那些生成类是 internal，跨 androidTest compilation 不可见，故在此照抄。
private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `grades` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `semesterId` INTEGER NOT NULL, `courseName` TEXT NOT NULL, `credits` REAL NOT NULL, `score` REAL NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_grades_semesterId` ON `grades` (`semesterId`)")
    }
}

private val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `course_cancellations` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `semesterId` INTEGER NOT NULL, `courseId` INTEGER NOT NULL, `week` INTEGER NOT NULL)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_course_cancellations_courseId_week` ON `course_cancellations` (`courseId`, `week`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_course_cancellations_semesterId` ON `course_cancellations` (`semesterId`)")
    }
}

private val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `course_reschedules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `semesterId` INTEGER NOT NULL, `courseId` INTEGER NOT NULL, `week` INTEGER NOT NULL, `weekday` INTEGER NOT NULL, `startPeriod` INTEGER NOT NULL, `endPeriod` INTEGER NOT NULL, `classroom` TEXT NOT NULL)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_course_reschedules_courseId_week` ON `course_reschedules` (`courseId`, `week`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_course_reschedules_semesterId` ON `course_reschedules` (`semesterId`)")
    }
}

private val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `courses` ADD COLUMN `colorIndex` INTEGER NOT NULL DEFAULT -1")
    }
}
