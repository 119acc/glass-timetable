package com.glass.timetable.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.glass.timetable.data.entity.Homework
import kotlinx.coroutines.flow.Flow

@Dao
interface HomeworkDao {
    @Query("SELECT * FROM homework ORDER BY done ASC, CASE WHEN dueAt = 0 THEN 1 ELSE 0 END, dueAt ASC, priority DESC")
    fun observeAll(): Flow<List<Homework>>

    @Query("SELECT * FROM homework WHERE done = 0 AND dueAt > 0 ORDER BY dueAt ASC")
    fun observeUpcoming(): Flow<List<Homework>>

    @Query("SELECT * FROM homework ORDER BY id")
    suspend fun listAll(): List<Homework>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(homework: Homework): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<Homework>): List<Long>

    @Update
    suspend fun update(homework: Homework)

    @Delete
    suspend fun delete(homework: Homework)

    @Query("DELETE FROM homework WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE homework SET courseId = NULL WHERE courseId = :courseId")
    suspend fun clearCourseReference(courseId: Long)

    @Query("UPDATE homework SET courseId = NULL WHERE courseId IN (SELECT id FROM courses WHERE semesterId = :semesterId)")
    suspend fun clearCourseReferencesBySemester(semesterId: Long)

    @Query("DELETE FROM homework")
    suspend fun clear()
}
