package com.glass.timetable.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.glass.timetable.data.entity.Period
import kotlinx.coroutines.flow.Flow

@Dao
interface PeriodDao {
    @Query("SELECT * FROM periods ORDER BY number")
    fun observeAll(): Flow<List<Period>>

    @Query("SELECT * FROM periods ORDER BY number")
    suspend fun listAll(): List<Period>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(periods: List<Period>)

    @Query("DELETE FROM periods")
    suspend fun clear()
}
