package com.glass.timetable.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.glass.timetable.data.entity.Exam
import kotlinx.coroutines.flow.Flow

@Dao
interface ExamDao {
    @Query("SELECT * FROM exams ORDER BY date ASC, startTime ASC")
    fun observeExams(): Flow<List<Exam>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(exam: Exam): Long

    @Delete
    suspend fun delete(exam: Exam)

    @Query("DELETE FROM exams WHERE id = :id")
    suspend fun deleteById(id: Long)
}
