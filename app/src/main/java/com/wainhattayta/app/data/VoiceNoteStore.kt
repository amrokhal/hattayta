package com.wainhattayta.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Voice notes live in app-private storage: never uploaded, never in the gallery. */
class VoiceNoteStore(context: Context) {

    private val dir = File(context.filesDir, "voice_notes").apply { mkdirs() }

    fun newVoiceFile(): File = File(dir, "${UUID.randomUUID()}.m4a")

    /** The voice file for [path] if it exists and belongs to us; null otherwise. */
    fun existing(path: String?): File? =
        path?.let(::File)?.takeIf { it.parentFile == dir && it.isFile }

    /** Moves a restored voice note into the voice folder under a fresh name. */
    suspend fun adopt(staged: File): File = withContext(Dispatchers.IO) {
        val target = newVoiceFile()
        // Same filesystem in practice (app-private storage), so this is a cheap rename.
        if (!staged.renameTo(target)) {
            staged.copyTo(target)
            staged.delete()
        }
        target
    }

    suspend fun delete(path: String?) = withContext(Dispatchers.IO) {
        if (path != null) File(path).takeIf { it.parentFile == dir }?.delete()
    }
}
