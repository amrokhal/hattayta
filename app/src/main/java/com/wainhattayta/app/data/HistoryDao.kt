package com.wainhattayta.app.data

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {

    @Query("SELECT * FROM history ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<History>>

    @Query("SELECT * FROM history WHERE itemId = :itemId ORDER BY timestamp DESC")
    fun observeForItem(itemId: Long): Flow<List<History>>

    @Insert
    suspend fun insert(entry: History)

    @Query("DELETE FROM history")
    suspend fun clearAll()
}
