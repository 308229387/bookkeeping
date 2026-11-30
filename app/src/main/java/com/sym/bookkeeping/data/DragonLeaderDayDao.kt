package com.sym.bookkeeping.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DragonLeaderDayDao {
    @Query("SELECT * FROM dragon_leader_days ORDER BY tradeDate DESC")
    fun observeAll(): Flow<List<DragonLeaderDay>>

    @Query("SELECT * FROM dragon_leader_days WHERE tradeDate = :tradeDate LIMIT 1")
    suspend fun getByDate(tradeDate: String): DragonLeaderDay?

    @Insert
    suspend fun insert(day: DragonLeaderDay): Long

    @Update
    suspend fun update(day: DragonLeaderDay)
}
