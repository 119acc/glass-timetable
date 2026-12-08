package com.glass.timetable.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.glass.timetable.data.entity.Period
import kotlinx.coroutines.flow.Flow

@Dao
interface PeriodDao {
    @Query("SELECT * FROM periods ORDER BY `index`")
    fun observePeriods(): Flow<List<Period>>

    @Query("SELECT COUNT(*) FROM periods")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun seed(periods: List<Period>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(period: Period): Long

    @Query("DELETE FROM periods WHERE id = :id")
    suspend fun deleteById(id: Long)
}
