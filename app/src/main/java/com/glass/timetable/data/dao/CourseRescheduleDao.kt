package com.glass.timetable.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.glass.timetable.data.entity.CourseReschedule
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseRescheduleDao {
    @Query("SELECT * FROM course_reschedules WHERE semesterId = :semesterId ORDER BY week ASC")
    fun observeBySemester(semesterId: Long): Flow<List<CourseReschedule>>

    @Query("SELECT * FROM course_reschedules WHERE semesterId = :semesterId ORDER BY week ASC")
    suspend fun listBySemester(semesterId: Long): List<CourseReschedule>

    @Query("SELECT * FROM course_reschedules ORDER BY semesterId ASC, week ASC")
    suspend fun listAll(): List<CourseReschedule>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: CourseReschedule): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CourseReschedule>): List<Long>

    @Query("DELETE FROM course_reschedules WHERE courseId = :courseId AND week = :week")
    suspend fun deleteByCourseAndWeek(courseId: Long, week: Int)

    @Query("DELETE FROM course_reschedules WHERE courseId = :courseId")
    suspend fun deleteByCourse(courseId: Long)

    @Query("DELETE FROM course_reschedules WHERE semesterId = :semesterId")
    suspend fun deleteBySemester(semesterId: Long)

    @Query("DELETE FROM course_reschedules")
    suspend fun clear()
}
