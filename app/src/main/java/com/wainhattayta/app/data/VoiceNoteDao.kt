package com.wainhattayta.app.data

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface VoiceNoteDao {

    @Query("SELECT * FROM voice_notes ORDER BY createdAt")
    fun observeAll(): Flow<List<VoiceNote>>

    @Query("SELECT * FROM voice_notes WHERE itemId = :itemId ORDER BY createdAt")
    fun observeForItem(itemId: Long): Flow<List<VoiceNote>>

    @Query("SELECT * FROM voice_notes WHERE itemId = :itemId ORDER BY createdAt")
    suspend fun getForItem(itemId: Long): List<VoiceNote>

    @Upsert
    suspend fun upsert(note: VoiceNote): Long

    @Query("DELETE FROM voice_notes WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM voice_notes WHERE itemId = :itemId")
    suspend fun deleteForItem(itemId: Long)
}
