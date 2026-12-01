package com.wainhattayta.app.ui.edit

import android.content.Context
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wainhattayta.app.R
import com.wainhattayta.app.ai.NanoState
import com.wainhattayta.app.ai.SmartTagger
import com.wainhattayta.app.ai.TagSource
import com.wainhattayta.app.data.Category
import com.wainhattayta.app.data.Duplicates
import com.wainhattayta.app.data.History
import com.wainhattayta.app.data.Item
import com.wainhattayta.app.data.ItemRepository
import com.wainhattayta.app.data.PhotoStore
import com.wainhattayta.app.data.Tags
import com.wainhattayta.app.data.VoiceNote
import com.wainhattayta.app.data.VoiceNoteStore
import com.wainhattayta.app.ui.UiText
import com.wainhattayta.app.ui.voice.SttHelper
import com.wainhattayta.app.ui.voice.VoicePlayer
import com.wainhattayta.app.ui.voice.VoiceRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

/** "You already have “Passport”": [first] is the most recently changed match. */
data class DuplicateWarning(val name: String, val first: Item, val others: Int)

sealed interface AiState {
    data object Idle : AiState
    data object Thinking : AiState
    data class Suggested(val source: TagSource) : AiState
    data object NoIdea : AiState
}

/**
 * One form for both "new item from a fresh photo" and "view / edit an existing item".
 * Text fields use Compose's TextFieldState so the AI can fill them without fighting the user.
 */
/** A voice note recorded for a not-yet-saved item; attached to the item on Save. */
data class PendingVoiceNote(val filePath: String, val durationMs: Long)

class EditItemViewModel(
    private val repository: ItemRepository,
    private val tagger: SmartTagger,
    private val photos: PhotoStore,
    private val voiceNotes: VoiceNoteStore,
    private val appContext: Context,
    private val appScope: CoroutineScope,
    private val itemId: Long?,
    newPhotoPath: String?,
) : ViewModel() {

    val name = TextFieldState()
    val place = TextFieldState()
    val lentTo = TextFieldState()
    val note = TextFieldState()

    /** The "Add a keyword" field; its text becomes a tag on Enter/+ or on Save. */
    val newTag = TextFieldState()

    var tags by mutableStateOf(emptyList<String>())
        private set
    var photoPath by mutableStateOf(newPhotoPath)
        private set

    /** Optional second photo: where the item is. */
    var placePhotoPath by mutableStateOf<String?>(null)
        private set
    var aiState by mutableStateOf<AiState>(AiState.Idle)
        private set
    var showErrors by mutableStateOf(false)
        private set

    /** Non-null while asking "You already have …: open it, or save anyway?". */
    var duplicate by mutableStateOf<DuplicateWarning?>(null)
        private set
    private var duplicateConfirmed = false

    /** The one-time "download Gemini Nano?" dialog. */
    var showNanoPrompt by mutableStateOf(false)
        private set
    val nanoState: StateFlow<NanoState> = tagger.nanoState

    val isNew: Boolean get() = itemId == null

    // --- Voice notes ------------------------------------------------------

    private val recorder = VoiceRecorder(appContext)
    private val player = VoicePlayer()

    /** Notes already saved for this item (empty for a new item). */
    val savedVoiceNotes: StateFlow<List<VoiceNote>> =
        if (itemId != null) {
            repository.observeVoiceNotes(itemId)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
        } else {
            MutableStateFlow(emptyList())
        }

    /** Notes recorded before the item was saved; attached on Save. */
    private val pendingNotes = mutableStateListOf<PendingVoiceNote>()
    val pendingVoiceNotes: List<PendingVoiceNote> get() = pendingNotes

    var isRecording by mutableStateOf(false)
        private set
    var recordingSeconds by mutableStateOf(0)
        private set
    var isListeningName by mutableStateOf(false)
        private set
    /** One-off voice message (record/STT problems); the screen clears it after showing. */
    var voiceMessage by mutableStateOf<UiText?>(null)
        private set

    val playingPath: StateFlow<String?> = player.playingPath
    val isPlaying: StateFlow<Boolean> = player.isPlaying

    private var recordingFile: File? = null
    private var recordingJob: Job? = null

    fun startVoiceRecording() {
        if (isRecording) return
        val file = voiceNotes.newVoiceFile()
        if (!recorder.start(file)) {
            voiceMessage = UiText.of(R.string.voice_record_failed)
            file.delete()
            return
        }
        recordingFile = file
        isRecording = true
        recordingSeconds = 0
        recordingJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                recordingSeconds++
            }
        }
    }

    fun stopVoiceRecording() {
        if (!isRecording) return
        recordingJob?.cancel()
        recordingJob = null
        isRecording = false
        val file = recordingFile ?: return
        recordingFile = null
        val duration = recorder.stop()
        if (duration < 500) {
            viewModelScope.launch { voiceNotes.delete(file.absolutePath) }
            voiceMessage = UiText.of(R.string.voice_too_short)
            return
        }
        val id = itemId
        if (id != null) {
            viewModelScope.launch {
                repository.addVoiceNote(
                    VoiceNote(itemId = id, filePath = file.absolutePath, durationMs = duration),
                )
            }
        } else {
            pendingNotes.add(PendingVoiceNote(file.absolutePath, duration))
        }
    }

    fun cancelVoiceRecording() {
        recordingJob?.cancel()
        recordingJob = null
        isRecording = false
        recordingFile = null
        recorder.cancel()
    }

    fun deleteVoiceNote(note: VoiceNote) {
        viewModelScope.launch {
            repository.deleteVoiceNote(note)
            voiceNotes.delete(note.filePath)
        }
    }

    fun deletePendingNote(note: PendingVoiceNote) {
        pendingNotes.remove(note)
        viewModelScope.launch { voiceNotes.delete(note.filePath) }
    }

    fun togglePlay(path: String) = player.toggle(path)

    fun showMicNeeded() {
        voiceMessage = UiText.of(R.string.voice_mic_needed)
    }

    fun voiceMessageShown() {
        voiceMessage = null
    }

    /**
     * Live Arabic voice input for the name field. The on-device engine is
     * preferred; when it is missing (or only works online) the user gets the
     * honest message and keeps typing. Nothing is uploaded by this app.
     */
    fun startNameVoiceInput() {
        if (isListeningName) return
        if (!SttHelper.isAvailable(appContext)) {
            voiceMessage = UiText.of(R.string.voice_stt_unavailable)
            return
        }
        isListeningName = true
        SttHelper.listenOnce(
            appContext,
            onResult = { text ->
                isListeningName = false
                if (name.text.isBlank()) name.setTextAndPlaceCursorAtEnd(text)
                else name.setTextAndPlaceCursorAtEnd("${name.text} $text")
            },
            onError = {
                isListeningName = false
                voiceMessage = UiText.of(R.string.voice_stt_unavailable)
            },
        )
    }

    // --- End of voice notes ------------------------------------------------

    val recentPlaces: StateFlow<List<String>> = repository.observeRecentPlaces()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Seeded by the repository (مستندات، مفاتيح، إلكترونيات…). */
    val categories: StateFlow<List<Category>> = repository.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    var selectedCategoryId by mutableStateOf<Long?>(null)
        private set

    fun selectCategory(id: Long?) {
        selectedCategoryId = id
    }

    /** The loaded item, for dates and move history on the edit screen. */
    val loadedItem: Item? get() = original

    private val historyItemId = MutableStateFlow<Long?>(null)

    /** Move/add/edit history of the loaded item, newest first. */
    val itemHistory: StateFlow<List<History>> = historyItemId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repository.observeItemHistory(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var original: Item? = null
    private var saved = false

    init {
        if (itemId != null) {
            viewModelScope.launch { load(itemId) }
        } else if (newPhotoPath != null) {
            // This photo is tagged with whatever is on the phone now (labels if Nano is
            // missing), so asking never delays the first suggestion.
            viewModelScope.launch { suggestFromPhoto(newPhotoPath) }
            viewModelScope.launch { if (tagger.needsNanoPrompt()) showNanoPrompt = true }
        }
    }

    private suspend fun load(id: Long) {
        val item = repository.get(id) ?: return
        original = item
        historyItemId.value = id
        photoPath = item.photoPath
        placePhotoPath = item.placePhotoPath
        name.setTextAndPlaceCursorAtEnd(item.name)
        place.setTextAndPlaceCursorAtEnd(item.place)
        lentTo.setTextAndPlaceCursorAtEnd(item.lentTo.orEmpty())
        note.setTextAndPlaceCursorAtEnd(item.note)
        tags = item.tagList
        selectedCategoryId = item.categoryId
    }

    /** Runs while the user is already typing "where", so it never slows capture down. */
    private suspend fun suggestFromPhoto(path: String) {
        aiState = AiState.Thinking
        val suggestion = tagger.suggest(path)
        if (suggestion == null) {
            aiState = AiState.NoIdea
            return
        }
        // Don't overwrite anything the user typed while we were thinking.
        if (name.text.isBlank()) name.setTextAndPlaceCursorAtEnd(suggestion.name)
        tags = Tags.clean(tags + suggestion.tags)
        aiState = AiState.Suggested(suggestion.source)
    }

    fun usePlace(value: String) = place.setTextAndPlaceCursorAtEnd(value)

    /** The saved place photo; anything else in [placePhotoPath] is new and not saved yet. */
    private val savedPlacePhoto: String? get() = original?.placePhotoPath

    /** A place photo was just taken (first one, or a retake). */
    fun setPlacePhoto(path: String) {
        discardUnsavedPlacePhoto()
        placePhotoPath = path
    }

    /** The file is only deleted on Save, so leaving without saving keeps the old photo. */
    fun removePlacePhoto() {
        discardUnsavedPlacePhoto()
        placePhotoPath = null
    }

    private fun discardUnsavedPlacePhoto() {
        val current = placePhotoPath
        if (current != null && current != savedPlacePhoto) appScope.launch { photos.delete(current) }
    }

    fun removeTag(tag: String) {
        tags = tags - tag
    }

    /**
     * Adds whatever is in [newTag]. Commas split it into several keywords, so
     * "passport, travel" adds two, while "power tool" stays one.
     */
    fun addTag() {
        val typed = newTag.text.toString()
        if (typed.isBlank()) return
        tags = Tags.clean(tags + typed.split(Tags.SEPARATOR))
        newTag.clearText()
    }

    fun markReturned() = lentTo.setTextAndPlaceCursorAtEnd("")

    fun acceptNano() {
        tagger.acceptNano()
        showNanoPrompt = false
    }

    fun declineNano() {
        tagger.declineNano()
        showNanoPrompt = false
    }

    /** Tapped outside the dialog: no answer, so it's asked again with the next photo. */
    fun dismissNanoPrompt() {
        showNanoPrompt = false
    }

    /** "Get smarter suggestions" link: lets someone who said no change their mind. */
    fun offerNano() {
        showNanoPrompt = true
    }

    val canSave: Boolean get() = name.text.isNotBlank() && place.text.isNotBlank()

    fun save(onSaved: () -> Unit) {
        // A keyword typed but not yet added would otherwise be silently lost.
        addTag()
        if (!canSave) {
            showErrors = true
            return
        }
        viewModelScope.launch {
            val newName = name.text.toString().trim()
            if (!duplicateConfirmed && Duplicates.shouldCheck(original?.name, newName)) {
                val matches = Duplicates.of(repository.observeAll().first(), newName, exceptId = original?.id)
                if (matches.isNotEmpty()) {
                    duplicate = DuplicateWarning(newName, matches.first(), others = matches.size - 1)
                    return@launch
                }
            }
            val base = original ?: Item(name = "", place = "", photoPath = photoPath)
            val id = repository.saveReturningId(
                base.copy(
                    name = name.text.toString().trim(),
                    place = place.text.toString().trim(),
                    categoryId = selectedCategoryId,
                    lentTo = lentTo.text.toString().trim().ifBlank { null },
                    note = note.text.toString().trim(),
                    tags = Tags.join(tags),
                    placePhotoPath = placePhotoPath,
                ),
            )
            // Voice notes recorded before the item existed get attached now.
            pendingNotes.toList().forEach { pending ->
                repository.addVoiceNote(
                    VoiceNote(itemId = id, filePath = pending.filePath, durationMs = pending.durationMs),
                )
            }
            pendingNotes.clear()
            // Replaced or removed: the old place photo is no longer referenced.
            savedPlacePhoto?.takeIf { it != placePhotoPath }?.let { photos.delete(it) }
            saved = true
            onSaved()
        }
    }

    /** "Save anyway": a second one on purpose (e.g. spare keys in two places). */
    fun saveAnyway(onSaved: () -> Unit) {
        duplicateConfirmed = true
        duplicate = null
        save(onSaved)
    }

    fun dismissDuplicate() {
        duplicate = null
    }

    fun delete(onDeleted: () -> Unit) {
        val item = original ?: return
        viewModelScope.launch {
            repository.delete(item)
            onDeleted()
        }
    }

    /** New photos and voice notes that were never saved shouldn't linger on disk. */
    override fun onCleared() {
        if (isRecording) {
            recordingJob?.cancel()
            recorder.cancel()
        }
        player.stop()
        if (saved) return
        // viewModelScope is already cancelled here, so clean up on the app scope.
        if (isNew) {
            val path = photoPath
            appScope.launch { photos.delete(path) }
        }
        pendingNotes.forEach { appScope.launch { voiceNotes.delete(it.filePath) } }
        discardUnsavedPlacePhoto()
    }
}
