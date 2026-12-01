package com.wainhattayta.app.data

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs on a real (emulated) device, against a real database: the repository
 * records activity history (add / edit / move / delete / still-there) while
 * favorites and returns stay silent. Covers spec scenario 5 (a move keeps
 * its history) at the level the unit tests can't reach.
 *
 * History rows written in the same millisecond have no defined order, so the
 * assertions compare action sets, not sequences.
 */
@RunWith(AndroidJUnit4::class)
class HistoryRecordingTest {

    private lateinit var context: Context
    private lateinit var db: WainHattaytaDatabase
    private lateinit var repository: ItemRepository

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.databaseBuilder<WainHattaytaDatabase>(
            context = context,
            name = context.getDatabasePath("history-test.db").absolutePath,
        )
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        repository = ItemRepository(
            dao = db.itemDao(),
            photos = PhotoStore(context),
            categoryDao = db.categoryDao(),
            voiceNoteDao = db.voiceNoteDao(),
            historyDao = db.historyDao(),
            searchHistoryDao = db.searchHistoryDao(),
        )
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase("history-test.db")
    }

    @Test fun saveRecordsAddThenEdit() = runBlocking {
        val id = repository.saveReturningId(Item(name = "شاحن الموبايل", place = "غرفة النوم"))
        repository.save(repository.get(id)!!.copy(place = "المطبخ"))
        val actions = repository.getHistory(10).map { it.actionType }.toSet()
        assertEquals(setOf(History.ADD, History.EDIT), actions)
    }

    @Test fun moveRecordsOldAndNewPlace() = runBlocking {
        val id = repository.saveReturningId(Item(name = "مفتاح البيت", place = "المدخل"))
        repository.moveTo(listOf(repository.get(id)!!), "غرفة النوم › الدولاب")
        val move = repository.getHistory(10).first { it.actionType == History.MOVE }
        assertEquals("المدخل", move.oldValue)
        assertEquals("غرفة النوم › الدولاب", move.newValue)
    }

    @Test fun deleteKeepsANameSnapshot() = runBlocking {
        val id = repository.saveReturningId(Item(name = "كتاب قديم", place = "الرف"))
        repository.delete(repository.get(id)!!)
        val entries = repository.getHistory(10)
        assertTrue(entries.any { it.actionType == History.DELETE && it.itemName == "كتاب قديم" && it.itemId == null })
    }

    @Test fun favoriteAndReturnStaySilent() = runBlocking {
        val id = repository.saveReturningId(Item(name = "سماعة", place = "الطاولة", lentTo = "أحمد"))
        val item = repository.get(id)!!
        repository.setFavorite(item, true)
        repository.markReturned(listOf(item))
        assertEquals(listOf(History.ADD), repository.getHistory(10).map { it.actionType })
    }

    @Test fun confirmStillThereRecordsACheck() = runBlocking {
        val id = repository.saveReturningId(Item(name = "جواز السفر", place = "الدرج"))
        repository.confirmStillThere(repository.get(id)!!)
        val actions = repository.getHistory(10).map { it.actionType }.toSet()
        assertEquals(setOf(History.ADD, History.CHECK), actions)
    }
}
