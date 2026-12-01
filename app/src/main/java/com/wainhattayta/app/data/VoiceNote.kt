package com.wainhattayta.app.data

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * One voice recording attached to an item. The audio file lives in app-private
 * storage (see VoiceNoteStore); this row only keeps the reference.
 * [transcript] holds offline speech-to-text output when the device could
 * produce it; null means "audio only, no transcript available".
 */
@Entity(
    tableName = "voice_notes",
    foreignKeys = [
        ForeignKey(
            entity = Item::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("itemId")],
)
data class VoiceNote(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: Long,
    val filePath: String,
    val durationMs: Long = 0,
    val transcript: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)
