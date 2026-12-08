package com.glass.timetable.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.glass.timetable.data.entity.Exam
import kotlinx.coroutines.flow.Flow

@Dao
interface ExamDao {
    @Query("SELECT * FROM exams ORDER BY date ASC, startTime ASC")
    fun observeAll(): Flow<List<Exam>>

    @Query("SELECT * FROM exams WHERE date >= :from ORDER BY date ASC, startTime ASC")
    fun observeFrom(from: Long): Flow<List<Exam>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(exam: Exam): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<Exam>): List<Long>

    @Update
    suspend fun update(exam: Exam)

    @Delete
    suspend fun delete(exam: Exam)

    @Query("DELETE FROM exams WHERE id = :id")
    suspend fun deleteById(id: Long)
}
