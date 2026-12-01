package com.wainhattayta.app.data

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** One search the user ran. [matchedItemId] is set when a result was opened. */
@Entity(tableName = "search_history")
data class SearchHistory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val query: String,
    val timestamp: Long = System.currentTimeMillis(),
    val matchedItemId: Long? = null,
)
