package com.glass.timetable.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.glass.timetable.data.entity.ScheduleEvent
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleEventDao {
    @Query("SELECT * FROM schedule_events ORDER BY date ASC, startTime ASC, id ASC")
    fun observeAll(): Flow<List<ScheduleEvent>>

    @Query("SELECT * FROM schedule_events ORDER BY date ASC, startTime ASC, id ASC")
    suspend fun listAll(): List<ScheduleEvent>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: ScheduleEvent): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ScheduleEvent>): List<Long>

    @Update
    suspend fun update(event: ScheduleEvent)

    @Delete
    suspend fun delete(event: ScheduleEvent)

    @Query("DELETE FROM schedule_events WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM schedule_events")
    suspend fun clear()
}
