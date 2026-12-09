package com.glass.timetable.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.glass.timetable.data.entity.Course
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseDao {
    @Query("SELECT * FROM courses WHERE semesterId = :semesterId ORDER BY weekday, startPeriod")
    fun observeBySemester(semesterId: Long): Flow<List<Course>>

    @Query("SELECT * FROM courses WHERE semesterId = :semesterId AND weekday = :weekday ORDER BY startPeriod")
    fun observeByDay(semesterId: Long, weekday: Int): Flow<List<Course>>

    @Query("SELECT * FROM courses ORDER BY semesterId, weekday, startPeriod")
    suspend fun listAll(): List<Course>

    @Query("SELECT * FROM courses WHERE semesterId = :semesterId ORDER BY weekday, startPeriod")
    suspend fun listBySemester(semesterId: Long): List<Course>

    @Query("SELECT COUNT(*) FROM courses WHERE startPeriod <= :number AND endPeriod >= :number")
    suspend fun countUsingPeriod(number: Int): Int

    @Query("SELECT * FROM courses WHERE id = :id")
    suspend fun getById(id: Long): Course?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(course: Course): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(courses: List<Course>): List<Long>

    @Update
    suspend fun update(course: Course)

    @Delete
    suspend fun delete(course: Course)

    @Query("DELETE FROM courses WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM courses WHERE semesterId = :semesterId")
    suspend fun deleteBySemester(semesterId: Long)

    @Query("SELECT COUNT(*) FROM courses WHERE semesterId = :semesterId")
    suspend fun countBySemester(semesterId: Long): Int

    @Query("DELETE FROM courses")
    suspend fun clear()
}
