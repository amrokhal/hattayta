package com.wainhattayta.app.data

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * One stored thing: a photo, what it is, and where it went.
 *
 * [tags] is a comma-separated, normalized keyword list (AI-suggested + user-edited);
 * always read and write it through [Tags] / [tagList].
 * [lentTo] is non-null when the item is currently lent out to someone.
 * [placePhotoPath] is an optional second photo: where the item is (the shelf, the box).
 * [checkedAt] is when someone last confirmed "still there" (see [CheckIns]); null = never.
 * [place] is the full location path, e.g. "البيت › غرفة النوم › الدولاب › الدرج العلوي".
 * [normalizedName] is [name] through [com.wainhattayta.app.search.ArabicText.normalize],
 * kept in sync on every save so search can match without re-normalizing rows.
 * [favorite] marks frequently searched items; [categoryId] links to [Category].
 */
@Entity(
    tableName = "items",
    foreignKeys = [
        ForeignKey(
            entity = Category::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("categoryId")],
)
data class Item(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val normalizedName: String = "",
    val place: String,
    val tags: String = "",
    val note: String = "",
    val photoPath: String? = null,
    val lentTo: String? = null,
    val placePhotoPath: String? = null,
    val categoryId: Long? = null,
    val favorite: Boolean = false,
    val checkedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val isLent: Boolean get() = !lentTo.isNullOrBlank()
    val tagList: List<String> get() = Tags.split(tags)
}
