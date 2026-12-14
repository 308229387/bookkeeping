package com.sym.bookkeeping.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TradeDao {
    /**
     * 同花顺已清仓「按时间」：交易日新的在前，同一天按代码从小到大。
     */
    companion object {
        const val ORDER_BY =
            "date(tradeDate / 1000, 'unixepoch', 'localtime') DESC, " +
                "CASE WHEN substr(symbol, -6) GLOB '[0-9][0-9][0-9][0-9][0-9][0-9]' " +
                "THEN substr(symbol, -6) ELSE symbol END ASC, id ASC"
        const val LIST_SQL = "SELECT * FROM trade_records ORDER BY $ORDER_BY"
        const val JOURNAL_SQL =
            "SELECT * FROM trade_records WHERE journal IS NOT NULL AND TRIM(journal) != '' " +
                "AND method != '盘面复盘' AND symbol != 'A股盘面' ORDER BY $ORDER_BY"
    }

    @Query(LIST_SQL)
    fun observeAll(): Flow<List<TradeRecord>>

    @Query(LIST_SQL)
    suspend fun getAll(): List<TradeRecord>

    @Query("SELECT * FROM trade_records WHERE id = :id")
    fun observeById(id: Long): Flow<TradeRecord?>

    @Query("SELECT * FROM trade_records WHERE id = :id")
    suspend fun getById(id: Long): TradeRecord?

    @Query(JOURNAL_SQL)
    fun observeWithJournal(): Flow<List<TradeRecord>>

    @Query("SELECT DISTINCT method FROM trade_records WHERE TRIM(method) != '' ORDER BY method ASC")
    fun observeMethods(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: TradeRecord): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(records: List<TradeRecord>)

    @Update
    suspend fun update(record: TradeRecord)

    @Delete
    suspend fun delete(record: TradeRecord)

    @Query("DELETE FROM trade_records")
    suspend fun deleteAll()
}
