package com.sym.bookkeeping.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LessonLogDao {
    @Query("SELECT * FROM lesson_logs ORDER BY lessonDate DESC, id DESC")
    fun observeAll(): Flow<List<LessonLog>>

    @Query("SELECT * FROM lesson_logs WHERE id = :id")
    fun observeById(id: Long): Flow<LessonLog?>

    @Query("SELECT * FROM lesson_logs WHERE id = :id")
    suspend fun getById(id: Long): LessonLog?

    @Query("SELECT * FROM lesson_logs ORDER BY lessonDate DESC, id DESC")
    suspend fun getAll(): List<LessonLog>

    @Query("SELECT COUNT(*) FROM lesson_logs WHERE title = :title")
    suspend fun countByTitle(title: String): Int

    @Query("DELETE FROM lesson_logs WHERE title = :title")
    suspend fun deleteByTitle(title: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: LessonLog): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(logs: List<LessonLog>)

    @Update
    suspend fun update(log: LessonLog)

    @Delete
    suspend fun delete(log: LessonLog)

    @Query("DELETE FROM lesson_logs")
    suspend fun deleteAll()
}
