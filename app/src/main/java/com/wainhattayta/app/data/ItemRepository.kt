package com.wainhattayta.app.data

import com.wainhattayta.app.search.ArabicText
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class ItemRepository(
    private val dao: ItemDao,
    private val photos: PhotoStore,
    private val categoryDao: CategoryDao,
    private val voiceNoteDao: VoiceNoteDao,
    private val historyDao: HistoryDao,
    private val searchHistoryDao: SearchHistoryDao,
) {
    fun observeAll(): Flow<List<Item>> = dao.observeAll()

    fun observeFavorites(): Flow<List<Item>> = dao.observeFavorites()

    fun observeByCategory(categoryId: Long): Flow<List<Item>> =
        dao.observeByCategory(categoryId)

    fun observeCount(): Flow<Int> = dao.observeCount()

    fun observeRecentPlaces(limit: Int = 8): Flow<List<String>> =
        // Over-fetch so case-only duplicates ("Garage"/"garage") can't push real places out.
        dao.observeRecentPlaces(limit * RECENT_PLACES_OVERFETCH).map { Places.recent(it, limit) }

    suspend fun get(id: Long): Item? = dao.get(id)

    suspend fun save(item: Item) {
        saveInternal(item, record = true)
    }

    /** Like [save], but returns the row id (needed to attach voice notes to a new item). */
    suspend fun saveReturningId(item: Item): Long = saveInternal(item, record = true)

    private suspend fun saveInternal(item: Item, record: Boolean): Long {
        val isNew = item.id == 0L
        val id = dao.upsert(
            item.copy(
                normalizedName = ArabicText.normalize(item.name),
                updatedAt = System.currentTimeMillis(),
            ),
        )
        if (record) {
            recordHistory(
                itemId = if (isNew) id else item.id,
                itemName = item.name,
                action = if (isNew) History.ADD else History.EDIT,
            )
        }
        return id
    }

    suspend fun delete(item: Item) {
        dao.delete(item.id)
        photos.delete(item.photoPath)
        photos.delete(item.placePhotoPath)
        recordHistory(null, item.name, History.DELETE)
    }

    /** Batch delete: rows in one statement, then their photos. */
    suspend fun deleteAll(items: List<Item>) {
        if (items.isEmpty()) return
        dao.deleteAll(items.map { it.id })
        items.forEach {
            photos.delete(it.photoPath)
            photos.delete(it.placePhotoPath)
            recordHistory(null, it.name, History.DELETE)
        }
    }

    /** Batch "Move to…": returns how many items actually changed place. */
    suspend fun moveTo(items: List<Item>, place: String): Int {
        val targets = Places.moveTargets(items, place)
        if (targets.isEmpty()) return 0
        val changed = dao.setPlace(targets.map { it.id }, place.trim(), System.currentTimeMillis())
        targets.forEach {
            recordHistory(it.id, it.name, History.MOVE, oldValue = it.place, newValue = place.trim())
        }
        return changed
    }

    /** Renames (or merges) a place: every item there gets [newName]. Returns how many changed. */
    suspend fun renamePlace(fromKey: String, newName: String): Int =
        moveTo(dao.getAll().filter { Places.contains(fromKey, it) }, newName)

    /** "Still there?" → yes. Doesn't change the item, so it keeps its place in "Recently changed". */
    suspend fun confirmStillThere(item: Item) {
        dao.setCheckedAt(item.id, System.currentTimeMillis())
        recordHistory(item.id, item.name, History.CHECK)
    }

    /** Clears "lent to" on each item that has it. Returns how many changed. */
    suspend fun markReturned(items: List<Item>): Int {
        val lent = items.filter { it.isLent }
        lent.forEach { saveInternal(it.copy(lentTo = null), record = false) }
        return lent.size
    }

    /** Marks or unmarks an item as a favorite. */
    suspend fun setFavorite(item: Item, favorite: Boolean) {
        saveInternal(item.copy(favorite = favorite), record = false)
    }

    // -- Categories ---------------------------------------------------------

    fun observeCategories(): Flow<List<Category>> = categoryDao.observeAll()

    suspend fun saveCategory(category: Category): Long = categoryDao.upsert(category)

    suspend fun deleteCategory(category: Category) = categoryDao.delete(category.id)

    /** Seeds the built-in categories on first launch; a no-op afterwards. */
    suspend fun ensureDefaultCategories() {
        if (categoryDao.getAll().isNotEmpty()) return
        DEFAULT_CATEGORIES.forEach { categoryDao.upsert(it) }
    }

    // -- Voice notes (metadata; audio files live in VoiceNoteStore) --------

    fun observeVoiceNotes(itemId: Long): Flow<List<VoiceNote>> =
        voiceNoteDao.observeForItem(itemId)

    fun observeAllVoiceNotes(): Flow<List<VoiceNote>> = voiceNoteDao.observeAll()

    suspend fun addVoiceNote(note: VoiceNote): Long = voiceNoteDao.upsert(note)

    suspend fun deleteVoiceNote(note: VoiceNote) = voiceNoteDao.delete(note.id)

    // -- History ------------------------------------------------------------

    fun observeHistory(limit: Int = 100): Flow<List<History>> =
        historyDao.observeRecent(limit)

    fun observeItemHistory(itemId: Long): Flow<List<History>> =
        historyDao.observeForItem(itemId)

    suspend fun recordHistory(
        itemId: Long?,
        itemName: String,
        action: String,
        oldValue: String? = null,
        newValue: String? = null,
    ) {
        historyDao.insert(
            History(
                itemId = itemId,
                itemName = itemName,
                actionType = action,
                oldValue = oldValue,
                newValue = newValue,
                timestamp = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun clearHistory() = historyDao.clearAll()

    // -- Restore ------------------------------------------------------------

    suspend fun getAllItems(): List<Item> = dao.getAll()
    suspend fun getAllCategories(): List<Category> = categoryDao.getAll()
    suspend fun getVoiceNotesFor(itemId: Long): List<VoiceNote> = voiceNoteDao.getForItem(itemId)
    suspend fun getHistory(limit: Int): List<History> = historyDao.observeRecent(limit).first()
    suspend fun getRecentSearches(limit: Int): List<SearchHistory> = searchHistoryDao.observeRecent(limit).first()

    /** Raw insert for restores: no history entry (the backup's own history rows are restored separately). */
    suspend fun insertRestored(item: Item): Long = dao.upsert(item)
    suspend fun insertRestoredVoiceNote(note: VoiceNote): Long = voiceNoteDao.upsert(note)
    suspend fun insertRestoredHistory(entry: History) = historyDao.insert(entry)
    suspend fun insertRestoredSearch(entry: SearchHistory) = searchHistoryDao.insert(entry)

    /** Finds a category by name (normalized), or creates it. Returns the id. */
    suspend fun ensureCategory(name: String, icon: String): Long {
        val normalized = ArabicText.normalize(name)
        categoryDao.getAll().firstOrNull { ArabicText.normalize(it.name) == normalized }?.let { return it.id }
        return categoryDao.upsert(Category(name = name.trim(), icon = icon))
    }

    // -- Search history -----------------------------------------------------

    fun observeRecentSearches(limit: Int = 10): Flow<List<SearchHistory>> =
        searchHistoryDao.observeRecent(limit)

    suspend fun recordSearch(query: String, matchedItemId: Long? = null) {
        searchHistoryDao.insert(
            SearchHistory(
                query = query,
                timestamp = System.currentTimeMillis(),
                matchedItemId = matchedItemId,
            ),
        )
    }

    suspend fun clearSearchHistory() = searchHistoryDao.clearAll()

    private companion object {
        const val RECENT_PLACES_OVERFETCH = 5

        val DEFAULT_CATEGORIES = listOf(
            Category(name = "مستندات", icon = "📄"),
            Category(name = "مفاتيح", icon = "🔑"),
            Category(name = "إلكترونيات", icon = "📱"),
            Category(name = "ملابس", icon = "👕"),
            Category(name = "أدوات", icon = "🔧"),
            Category(name = "أخرى", icon = "📦"),
        )
    }
}
