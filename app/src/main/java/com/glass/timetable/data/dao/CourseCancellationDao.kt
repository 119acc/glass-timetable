package com.glass.timetable.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.glass.timetable.data.entity.CourseCancellation
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseCancellationDao {
    @Query("SELECT * FROM course_cancellations WHERE semesterId = :semesterId ORDER BY week ASC")
    fun observeBySemester(semesterId: Long): Flow<List<CourseCancellation>>

    @Query("SELECT * FROM course_cancellations WHERE semesterId = :semesterId ORDER BY week ASC")
    suspend fun listBySemester(semesterId: Long): List<CourseCancellation>

    @Query("SELECT * FROM course_cancellations ORDER BY semesterId ASC, week ASC")
    suspend fun listAll(): List<CourseCancellation>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: CourseCancellation): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CourseCancellation>): List<Long>

    @Query("DELETE FROM course_cancellations WHERE courseId = :courseId AND week = :week")
    suspend fun deleteByCourseAndWeek(courseId: Long, week: Int)

    @Query("DELETE FROM course_cancellations WHERE semesterId = :semesterId AND week = :week")
    suspend fun deleteBySemesterAndWeek(semesterId: Long, week: Int)

    @Query("DELETE FROM course_cancellations WHERE courseId = :courseId")
    suspend fun deleteByCourse(courseId: Long)

    @Query("DELETE FROM course_cancellations WHERE semesterId = :semesterId")
    suspend fun deleteBySemester(semesterId: Long)

    @Query("DELETE FROM course_cancellations")
    suspend fun clear()
}
