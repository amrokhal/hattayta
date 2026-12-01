package com.wainhattayta.app.data

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers

/**
 * The app database, version 1.
 *
 * This is a fresh app: there are no existing installs to migrate, so the
 * schema starts at version 1 with all tables (items, categories, voice
 * notes, history, search history). When a later release changes the schema,
 * bump [version], add a migration, and turn [exportSchema] back on so the
 * schema JSON is committed for migration tests.
 */
@Database(
    entities = [
        Item::class,
        Category::class,
        VoiceNote::class,
        History::class,
        SearchHistory::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class WainHattaytaDatabase : RoomDatabase() {

    abstract fun itemDao(): ItemDao
    abstract fun categoryDao(): CategoryDao
    abstract fun voiceNoteDao(): VoiceNoteDao
    abstract fun historyDao(): HistoryDao
    abstract fun searchHistoryDao(): SearchHistoryDao

    companion object {
        fun create(context: Context): WainHattaytaDatabase =
            Room.databaseBuilder<WainHattaytaDatabase>(
                context = context.applicationContext,
                name = context.getDatabasePath("wainhattayta.db").absolutePath,
            )
                // Bundled SQLite: same, recent SQLite version on every device.
                .setDriver(BundledSQLiteDriver())
                .setQueryCoroutineContext(Dispatchers.IO)
                .build()
    }
}
