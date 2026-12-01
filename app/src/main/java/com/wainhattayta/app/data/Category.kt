package com.wainhattayta.app.data

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/**
 * A category an item can belong to (e.g. مستندات، مفاتيح، إلكترونيات).
 * [icon] is an emoji shown next to the name; keep it short and visual.
 */
@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val icon: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)
