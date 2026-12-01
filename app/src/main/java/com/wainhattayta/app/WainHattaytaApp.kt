package com.wainhattayta.app

import android.app.Application
import android.content.Context
import com.wainhattayta.app.ai.GeminiNanoTagger
import com.wainhattayta.app.ai.MlKitLabelTagger
import com.wainhattayta.app.ai.NanoConsentStore
import com.wainhattayta.app.ai.SmartTagger
import com.wainhattayta.app.data.ItemRepository
import com.wainhattayta.app.data.CheckInStore
import com.wainhattayta.app.data.ItemSortStore
import com.wainhattayta.app.data.TextSizeStore
import com.wainhattayta.app.data.VoiceNoteStore
import com.wainhattayta.app.lock.AppLockStore
import com.wainhattayta.app.data.PhotoStore
import com.wainhattayta.app.data.WainHattaytaDatabase
import com.wainhattayta.app.data.backup.BackupManager
import com.wainhattayta.app.data.backup.BackupStatusStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WainHattaytaApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/** Manual DI: small app, no framework needed. Swap for Hilt/Metro/Koin as it grows. */
class AppContainer(context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val photos = PhotoStore(context)
    val voiceNotes = VoiceNoteStore(context)
    private val database = WainHattaytaDatabase.create(context)
    val repository = ItemRepository(
        database.itemDao(),
        photos,
        database.categoryDao(),
        database.voiceNoteDao(),
        database.historyDao(),
        database.searchHistoryDao(),
    ).also { repository ->
        appScope.launch { repository.ensureDefaultCategories() }
    }
    val itemSort = ItemSortStore(context)
    val textSize = TextSizeStore(context)
    val checkIns = CheckInStore(context)
    val appLock = AppLockStore(context)
    val backupStatus = BackupStatusStore(context)
    val backup = BackupManager(context, repository, photos, voiceNotes, backupStatus)

    val tagger = SmartTagger(
        nano = GeminiNanoTagger(),
        labels = MlKitLabelTagger(),
        consent = NanoConsentStore(context),
        appScope = appScope,
    ).also { tagger ->
        appScope.launch { tagger.prepare() }
    }
}

val Context.wainContainer: AppContainer
    get() = (applicationContext as WainHattaytaApp).container
