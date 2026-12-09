package com.glass.timetable.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.glass.timetable.data.entity.Grade
import kotlinx.coroutines.flow.Flow

@Dao
interface GradeDao {
    @Query("SELECT * FROM grades WHERE semesterId = :semesterId ORDER BY courseName ASC")
    fun observeBySemester(semesterId: Long): Flow<List<Grade>>

    @Query("SELECT * FROM grades WHERE semesterId = :semesterId ORDER BY courseName ASC")
    suspend fun listBySemester(semesterId: Long): List<Grade>

    @Query("SELECT * FROM grades ORDER BY semesterId ASC, courseName ASC")
    suspend fun listAll(): List<Grade>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(grade: Grade): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<Grade>): List<Long>

    @Update
    suspend fun update(grade: Grade)

    @Delete
    suspend fun delete(grade: Grade)

    @Query("DELETE FROM grades WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM grades WHERE semesterId = :semesterId")
    suspend fun deleteBySemester(semesterId: Long)

    @Query("DELETE FROM grades")
    suspend fun clear()
}
