package com.wainhattayta.app.ui.home

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wainhattayta.app.R
import com.wainhattayta.app.data.Category
import com.wainhattayta.app.data.CheckInStore
import com.wainhattayta.app.data.CheckIns
import com.wainhattayta.app.data.Item
import com.wainhattayta.app.data.ItemRepository
import com.wainhattayta.app.data.ItemSort
import com.wainhattayta.app.data.ItemSortStore
import com.wainhattayta.app.data.Places
import com.wainhattayta.app.data.sortItems
import com.wainhattayta.app.data.backup.BackupReminder
import com.wainhattayta.app.data.backup.BackupReminders
import com.wainhattayta.app.data.backup.BackupStatusStore
import com.wainhattayta.app.search.ItemSearch
import com.wainhattayta.app.ui.UiText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    val query: String = "",
    val lentOnly: Boolean = false,
    val favoritesOnly: Boolean = false,
    /** Lent-out items in scope (the chosen place, or everywhere). */
    val lentCount: Int = 0,
    /** Favorite items in scope (the chosen place, or everywhere). */
    val favoriteCount: Int = 0,
    /** The category being browsed, or null for all categories. */
    val selectedCategoryId: Long? = null,
    /** All categories (seeded defaults first). */
    val categories: List<Category> = emptyList(),
    /** All items in scope (the chosen place, or everywhere). */
    val scopeCount: Int = 0,
    /** Everything stored, regardless of filters; 0 = show the first-run empty state. */
    val totalCount: Int = 0,
    /** Browsing one place: how it's written (latest spelling). Null = all places. */
    val place: String? = null,
    /** Items to show in the grid: search results, or everything. */
    val items: List<Item> = emptyList(),
    /** Non-null when a "back up your stash" card should show. */
    val backupReminder: BackupReminder? = null,
    /** Items due for a "Still there?" check (0 = no card). */
    val checkInCount: Int = 0,
    /** Batch mode: the selected items among [items]. Empty = not in batch mode. */
    val selected: List<Item> = emptyList(),
    /** Items just deleted, waiting for the Undo window to close. */
    val pendingDeletion: PendingDeletion? = null,
    /** Grid order when not searching (search results stay ordered by relevance). */
    val sort: ItemSort = ItemSort.DEFAULT,
) {
    val isSearching: Boolean get() = query.isNotBlank()
    /** The single best answer to "where is my …?" */
    val bestMatch: Item? get() = if (isSearching) items.firstOrNull() else null

    val isSelecting: Boolean get() = selected.isNotEmpty()
    val selectedIds: Set<Long> get() = selected.mapTo(mutableSetOf()) { it.id }
    val anySelectedLent: Boolean get() = selected.any { it.isLent }
}

class HomeViewModel(
    private val repository: ItemRepository,
    private val backupStatus: BackupStatusStore,
    private val sortStore: ItemSortStore,
    private val checkInStore: CheckInStore,
    /** Outlives this screen, so a pending delete still completes if the screen goes away. */
    private val appScope: CoroutineScope,
    /** Place chosen on the Places screen (kept by the navigation, so it survives process death). */
    initialPlace: String? = null,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    /** Compose's state-based text field state; the UI binds to it directly. */
    val queryState = TextFieldState()
    private val lentOnly = MutableStateFlow(false)
    private val favoritesOnly = MutableStateFlow(false)
    private val selectedCategoryId = MutableStateFlow<Long?>(null)
    private val placeFilter = MutableStateFlow(initialPlace?.takeIf { it.isNotBlank() })
    private val selection = MutableStateFlow(Selection())
    private val pendingDeletion = MutableStateFlow<PendingDeletion?>(null)
    // Deleted for good, but the database may not have caught up yet; IDs are never
    // reused (AUTOINCREMENT), so hiding them for the rest of the screen is safe.
    private val deletedIds = MutableStateFlow<Set<Long>>(emptySet())
    private var nextDeletionToken = 0L

    /** One-off result for the snackbar (e.g. "3 items marked as returned"). */
    var message by mutableStateOf<UiText?>(null)
        private set

    /** The two filters are mutually exclusive: picking one clears the other. Category composes with either. */
    private data class HomeFilters(val lentOnly: Boolean, val favoritesOnly: Boolean, val categoryId: Long?)

    private data class Controls(
        val place: String?,
        val filter: HomeFilters,
        val selection: Selection,
        val pending: PendingDeletion?,
        val deleted: Set<Long>,
    ) {
        val hidden: Set<Long> get() = pending?.ids.orEmpty() + deleted
    }

    private val controls = combine(
        placeFilter,
        combine(lentOnly, favoritesOnly, selectedCategoryId, ::HomeFilters),
        selection,
        pendingDeletion,
        deletedIds,
        ::Controls,
    )

    val uiState: StateFlow<HomeUiState> = combine(
        repository.observeAll(),
        snapshotFlow { queryState.text.toString() },
        controls,
        // combine() takes at most 5 flows, so the two reminder settings travel together.
        combine(backupStatus.status, checkInStore.snoozedUntil, ::Pair),
        combine(sortStore.sort, repository.observeAllVoiceNotes(), repository.observeCategories(), ::Triple),
    ) { stored, query, controls, (status, checkInsSnoozedUntil), (sort, voiceNotes, categories) ->
        // Items waiting for Undo are already gone as far as the user can see.
        val hidden = controls.hidden
        val all = if (hidden.isEmpty()) stored else stored.filter { it.id !in hidden }
        // Browsing one place: everything below (chips, search, sorting, batch mode) stays inside it.
        val placeKey = controls.place?.let(Places::key)
        val scope = if (placeKey == null) all else all.filter { Places.contains(placeKey, it) }
        val categoryId = controls.filter.categoryId
        val inCategory = if (categoryId == null) scope else scope.filter { it.categoryId == categoryId }
        val pool = when {
            controls.filter.lentOnly -> inCategory.filter { it.isLent }
            controls.filter.favoritesOnly -> inCategory.filter { it.favorite }
            else -> inCategory
        }
        // Searching: best match first. Otherwise: the order the user picked.
        // Voice-note transcripts (when they exist) are searchable like a note.
        val transcripts = voiceNotes
            .filter { it.transcript != null }
            .groupBy({ it.itemId }, { it.transcript!! })
        val visible = if (query.isBlank()) sortItems(pool, sort) else ItemSearch.search(query, pool, transcripts)
        HomeUiState(
            isLoading = false,
            query = query,
            lentOnly = controls.filter.lentOnly,
            favoritesOnly = controls.filter.favoritesOnly,
            lentCount = scope.count { it.isLent },
            favoriteCount = scope.count { it.favorite },
            selectedCategoryId = categoryId,
            categories = categories,
            scopeCount = scope.size,
            totalCount = all.size,
            // Show the place the way it was last written; keep the picked name if nothing is left there.
            place = controls.place?.let { picked -> scope.maxByOrNull { it.updatedAt }?.place?.trim() ?: picked },
            items = visible,
            backupReminder = BackupReminders.reminder(all, status, now()),
            checkInCount = CheckIns.cardCount(all, checkInsSnoozedUntil, now()),
            selected = controls.selection.visibleIn(visible),
            pendingDeletion = controls.pending,
            sort = sort,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun setLentOnly(value: Boolean) {
        lentOnly.value = value
        favoritesOnly.value = false
    }

    fun setFavoritesOnly(value: Boolean) {
        favoritesOnly.value = value
        lentOnly.value = false
    }

    fun setCategory(id: Long?) {
        selectedCategoryId.value = id
    }

    fun toggleFavorite(item: Item) {
        viewModelScope.launch { repository.setFavorite(item, !item.favorite) }
    }

    fun clearQuery() = queryState.clearText()

    /** Fills the search field from a voice result ("وين الشاحن؟"). */
    fun setQuery(text: String) = queryState.setTextAndPlaceCursorAtEnd(text)

    /** Voice input isn't available offline on this phone (honest, no silent upload). */
    fun showVoiceUnavailable() {
        message = UiText.of(R.string.voice_stt_unavailable)
    }

    fun showMicNeeded() {
        message = UiText.of(R.string.voice_mic_needed)
    }

    /** Browse one place (as picked on the Places screen), or null for all places. */
    fun setPlaceFilter(place: String?) {
        val next = place?.takeIf { it.isNotBlank() }
        if (next?.let(Places::key) == placeFilter.value?.let(Places::key)) return
        placeFilter.value = next
        clearSelection() // a selection made in another place would be invisible
    }

    fun setSort(sort: ItemSort) = sortStore.set(sort)

    /** "Later" on the "Still there?" card. */
    fun snoozeCheckIns() = checkInStore.snooze(CheckIns.snoozedUntil(now()))

    /** "Later" on the backup card. */
    fun snoozeBackupReminder() = backupStatus.snooze(BackupReminders.snoozedUntil(now()))

    fun messageShown() {
        message = null
    }

    // --- Batch mode

    fun onItemLongPress(id: Long) = selection.update { it.longPress(id, uiState.value.items) }

    /** Returns true if the tap was used for selection (so the item shouldn't open). */
    fun onItemClick(id: Long): Boolean {
        if (!uiState.value.isSelecting) return false
        selection.update { it.toggle(id, uiState.value.items) }
        return true
    }

    fun selectAll() = selection.update { it.selectAll(uiState.value.items) }

    fun clearSelection() {
        selection.value = Selection()
    }

    /** Hides the selected items now; they're really deleted when the Undo window closes. */
    fun deleteSelected() {
        val items = uiState.value.selected
        if (items.isEmpty()) return
        // A previous delete still waiting for Undo is final once the next one starts.
        pendingDeletion.value?.let { commit(it) }
        pendingDeletion.value = PendingDeletion(token = ++nextDeletionToken, items = items)
        clearSelection()
    }

    fun undoDelete(token: Long) {
        pendingDeletion.update { if (it?.token == token) null else it }
    }

    /** The Undo snackbar was dismissed or timed out. */
    fun confirmDelete(token: Long) {
        val pending = pendingDeletion.value?.takeIf { it.token == token } ?: return
        commit(pending)
    }

    private fun commit(pending: PendingDeletion) {
        deletedIds.update { it + pending.ids } // stay hidden: no flicker while the DB catches up
        pendingDeletion.update { if (it?.token == pending.token) null else it }
        appScope.launch { repository.deleteAll(pending.items) }
    }

    /** One-tap places for the "Move to…" dialog. */
    val recentPlaces: StateFlow<List<String>> = repository.observeRecentPlaces()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Batch "Move to…". Items moved out of the place being browsed simply leave the grid. */
    fun moveSelected(place: String) {
        val target = place.trim()
        val items = uiState.value.selected
        if (target.isEmpty() || items.isEmpty()) return
        clearSelection()
        viewModelScope.launch {
            val moved = repository.moveTo(items, target)
            message = if (moved > 0) {
                UiText.plural(R.plurals.selection_moved, moved, target)
            } else {
                UiText.of(R.string.selection_already_there, target)
            }
        }
    }

    fun markSelectedReturned() {
        val items = uiState.value.selected
        clearSelection()
        viewModelScope.launch {
            val changed = repository.markReturned(items)
            if (changed > 0) message = UiText.plural(R.plurals.selection_marked_returned, changed)
        }
    }

    override fun onCleared() {
        // Screen gone while Undo was still possible (e.g. Back out of the app): finish the delete.
        pendingDeletion.value?.let { pending -> appScope.launch { repository.deleteAll(pending.items) } }
    }
}
