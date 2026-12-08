package com.glass.timetable.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.glass.timetable.data.entity.Semester
import kotlinx.coroutines.flow.Flow

@Dao
interface SemesterDao {
    @Query("SELECT * FROM semesters ORDER BY id DESC")
    fun observeAll(): Flow<List<Semester>>

    @Query("SELECT * FROM semesters WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<Semester?>

    @Query("SELECT * FROM semesters WHERE isActive = 1 LIMIT 1")
    suspend fun getActive(): Semester?

    @Query("SELECT * FROM semesters WHERE id = :id")
    suspend fun getById(id: Long): Semester?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(semester: Semester): Long

    @Update
    suspend fun update(semester: Semester)

    @Query("UPDATE semesters SET isActive = 0")
    suspend fun clearActive()

    @Query("UPDATE semesters SET isActive = 1 WHERE id = :id")
    suspend fun setActive(id: Long)
}
