package com.wainhattayta.app.data.backup

import android.content.Context
import android.net.Uri
import com.wainhattayta.app.data.History
import com.wainhattayta.app.data.ItemRepository
import com.wainhattayta.app.data.PhotoStore
import com.wainhattayta.app.data.SearchHistory
import com.wainhattayta.app.data.VoiceNote
import com.wainhattayta.app.data.VoiceNoteStore
import com.wainhattayta.app.search.ArabicText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.util.UUID

data class ExportResult(val items: Int, val photos: Int, val voiceNotes: Int = 0)

data class RestoreResult(val added: Int, val alreadyOnPhone: Int, val voiceNotes: Int = 0, val categories: Int = 0)

/**
 * Backs the stash up to, and merges it back from, a file the user picked with the
 * system file picker (Storage Access Framework). Where the file goes (Downloads,
 * a USB stick, a cloud drive's picker entry) is the user's choice; WainHattayta itself
 * still has no INTERNET permission, and the file is encrypted before it leaves.
 *
 * Format 3 backs up everything: items with photos, voice notes (audio + transcript),
 * categories, activity history and recent searches. Restoring merges: items already
 * on the phone are left alone, history/search rows are skipped when an identical
 * one (same timestamp) is already there, so restoring the same file twice changes
 * nothing the second time.
 */
class BackupManager(
    context: Context,
    private val repository: ItemRepository,
    private val photos: PhotoStore,
    private val voiceNotes: VoiceNoteStore,
    private val status: BackupStatusStore,
) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver

    suspend fun export(target: Uri, password: CharArray): ExportResult = withContext(Dispatchers.IO) {
        val items = repository.getAllItems()
        val categories = repository.getAllCategories()
        val photoFiles = linkedMapOf<String, File>()
        val voiceFiles = linkedMapOf<String, File>()
        fun photoEntryFor(path: String?): String? {
            val photo = photos.existing(path) ?: return null
            return BackupArchive.photoEntryName(photo).also { photoFiles[it] = photo }
        }
        fun voiceEntryFor(note: VoiceNote): String? {
            val file = voiceNotes.existing(note.filePath) ?: return null
            return BackupArchive.voiceEntryName(file).also { voiceFiles[it] = file }
        }
        val categoryNames = categories.associateBy({ it.id }, { it.name })
        val backupItems = items.map { item ->
            val notes = repository.getVoiceNotesFor(item.id).map { note ->
                BackupVoiceNote(
                    file = voiceEntryFor(note),
                    durationMs = note.durationMs,
                    transcript = note.transcript,
                )
            }
            item.toBackupItem(
                photoEntryFor(item.photoPath),
                photoEntryFor(item.placePhotoPath),
                category = item.categoryId?.let(categoryNames::get),
                favorite = item.favorite,
                voiceNotes = notes,
            )
        }
        val manifest = BackupManifest(
            exportedAt = System.currentTimeMillis(),
            items = backupItems,
            categories = categories.map { BackupCategory(it.name, it.icon) },
            history = repository.getHistory(HISTORY_LIMIT).map {
                BackupHistoryEntry(it.itemName, it.actionType, it.oldValue, it.newValue, it.timestamp)
            },
            searches = repository.getRecentSearches(SEARCH_LIMIT).map {
                BackupSearchEntry(it.query, it.timestamp)
            },
        )
        // "wt" = write + truncate, so overwriting an older backup can't leave its tail behind.
        val out = resolver.openOutputStream(target, "wt") ?: throw FileNotFoundException(target.toString())
        BackupFile.write(out.buffered(), password, manifest, photoFiles, voiceFiles) // closes the stream
        status.markBackedUp(manifest.exportedAt) // only after the file is complete
        ExportResult(items = items.size, photos = photoFiles.size, voiceNotes = voiceFiles.size)
    }

    /**
     * Merges a backup into the stash (see [BackupMerge]). The file is fully
     * decrypted and authenticated into a private staging folder first; only then is
     * anything added, so a wrong password or a damaged file changes nothing.
     */
    suspend fun restore(source: Uri, password: CharArray): RestoreResult = withContext(Dispatchers.IO) {
        // Leftovers from a restore that was killed midway.
        appContext.cacheDir.listFiles { f -> f.name.startsWith(STAGING_PREFIX) }?.forEach { it.deleteRecursively() }
        val staging = File(appContext.cacheDir, STAGING_PREFIX + UUID.randomUUID()).apply { mkdirs() }
        try {
            val contents = (resolver.openInputStream(source) ?: throw FileNotFoundException(source.toString()))
                .buffered()
                .use { BackupFile.read(it, password, staging) }

            // Categories first: items below link to them by name.
            val existingCategoryNames = repository.getAllCategories().mapTo(HashSet()) { ArabicText.normalize(it.name) }
            val categoryIds = mutableMapOf<String, Long>()
            var newCategories = 0
            contents.manifest.categories.forEach { cat ->
                val key = ArabicText.normalize(cat.name)
                val id = repository.ensureCategory(cat.name, cat.icon)
                categoryIds[key] = id
                if (existingCategoryNames.add(key)) newCategories++
            }

            var addedVoices = 0
            val toAdd = BackupMerge.itemsToAdd(repository.getAllItems(), contents.manifest.items)
            for (item in toAdd) {
                suspend fun adoptPhoto(entry: String?) =
                    entry?.let(contents.photos::get)?.let { photos.adopt(it).absolutePath }
                suspend fun adoptVoice(entry: String?) =
                    entry?.let(contents.voices::get)?.let { voiceNotes.adopt(it).absolutePath }
                val categoryId = item.category?.let { categoryIds[ArabicText.normalize(it)] }
                val newId = repository.insertRestored(
                    item.toItem(adoptPhoto(item.photo), adoptPhoto(item.placePhoto), categoryId),
                )
                item.voiceNotes.forEach { note ->
                    // Audio missing: a row without a file is broken, so skip the note.
                    val path = adoptVoice(note.file) ?: return@forEach
                    repository.insertRestoredVoiceNote(
                        VoiceNote(itemId = newId, filePath = path, durationMs = note.durationMs, transcript = note.transcript),
                    )
                    addedVoices++
                }
            }

            // History and recent searches come back as they were; item links can't
            // survive (ids change), so entries keep their item-name snapshot, and an
            // identical row (same timestamp) is skipped, so a second restore adds nothing.
            val existingHistory = repository.getHistory(HISTORY_LIMIT)
                .mapTo(HashSet()) { Triple(it.timestamp, it.itemName, it.actionType) }
            contents.manifest.history.forEach { entry ->
                if (existingHistory.add(Triple(entry.timestamp, entry.itemName, entry.action))) {
                    repository.insertRestoredHistory(
                        History(
                            itemId = null,
                            itemName = entry.itemName,
                            actionType = entry.action,
                            oldValue = entry.oldValue,
                            newValue = entry.newValue,
                            timestamp = entry.timestamp,
                        ),
                    )
                }
            }
            val existingSearches = repository.getRecentSearches(SEARCH_LIMIT)
                .mapTo(HashSet()) { it.query to it.timestamp }
            contents.manifest.searches.forEach { entry ->
                if (existingSearches.add(entry.query to entry.timestamp)) {
                    repository.insertRestoredSearch(SearchHistory(query = entry.query, timestamp = entry.timestamp))
                }
            }

            RestoreResult(
                added = toAdd.size,
                alreadyOnPhone = contents.manifest.items.size - toAdd.size,
                voiceNotes = addedVoices,
                categories = newCategories,
            )
        } finally {
            withContext(NonCancellable) { staging.deleteRecursively() }
        }
    }

    private companion object {
        const val STAGING_PREFIX = "restore-"
        /** History is capped so a backup never grows without bound. */
        const val HISTORY_LIMIT = 1000
        const val SEARCH_LIMIT = 200
    }
}
