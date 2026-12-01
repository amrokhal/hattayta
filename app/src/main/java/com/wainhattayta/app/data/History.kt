package com.wainhattayta.app.data

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/**
 * One entry in the activity history: something was added, edited, moved,
 * deleted or confirmed. [itemId] is null when the item itself is gone
 * (e.g. after deletion); [itemName] is kept so the entry stays readable.
 * [oldValue]/[newValue] hold the previous/new location for moves, or a
 * short description for other actions.
 */
@Entity(tableName = "history")
data class History(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: Long?,
    val itemName: String,
    val actionType: String,
    val oldValue: String? = null,
    val newValue: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
) {
    companion object {
        const val ADD = "add"
        const val EDIT = "edit"
        const val MOVE = "move"
        const val DELETE = "delete"
        const val CHECK = "check"
        const val RESTORE = "restore"
    }
}
