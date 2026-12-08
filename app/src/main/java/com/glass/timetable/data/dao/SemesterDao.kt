package com.glass.timetable.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.glass.timetable.data.entity.Semester
import kotlinx.coroutines.flow.Flow

@Dao
interface SemesterDao {
    @Query("SELECT * FROM semesters ORDER BY id DESC LIMIT 1")
    fun observeCurrent(): Flow<Semester?>

    @Query("SELECT * FROM semesters ORDER BY id DESC LIMIT 1")
    suspend fun getCurrent(): Semester?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(semester: Semester): Long
}
