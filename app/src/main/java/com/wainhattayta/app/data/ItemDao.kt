package com.wainhattayta.app.data

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

// Room 3 DAOs are async-only: every function is either `suspend` or returns a Flow.
@Dao
interface ItemDao {

    @Query("SELECT * FROM items ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<Item>>

    @Query("SELECT * FROM items WHERE favorite = 1 ORDER BY updatedAt DESC")
    fun observeFavorites(): Flow<List<Item>>

    @Query("SELECT * FROM items WHERE categoryId = :categoryId ORDER BY updatedAt DESC")
    fun observeByCategory(categoryId: Long): Flow<List<Item>>

    @Query("SELECT COUNT(*) FROM items")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM items WHERE id = :id")
    suspend fun get(id: Long): Item?

    /** Snapshot of every item, oldest first (backup order). */
    @Query("SELECT * FROM items ORDER BY createdAt")
    suspend fun getAll(): List<Item>

    /** Most recently used places, so the "Where?" field can be filled with one tap. */
    @Query("SELECT place FROM items GROUP BY place ORDER BY MAX(updatedAt) DESC LIMIT :limit")
    fun observeRecentPlaces(limit: Int): Flow<List<String>>

    @Upsert
    suspend fun upsert(item: Item): Long

    @Query("DELETE FROM items WHERE id = :id")
    suspend fun delete(id: Long)

    /** "Still there": records the check without counting as a change. */
    @Query("UPDATE items SET checkedAt = :now WHERE id = :id")
    suspend fun setCheckedAt(id: Long, now: Long)

    /** Moves the given items to [place] in one statement. */
    @Query("UPDATE items SET place = :place, updatedAt = :now WHERE id IN (:ids)")
    suspend fun setPlace(ids: List<Long>, place: String, now: Long): Int

    @Query("DELETE FROM items WHERE id IN (:ids)")
    suspend fun deleteAll(ids: List<Long>)
}
