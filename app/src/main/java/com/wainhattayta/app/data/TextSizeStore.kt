package com.wainhattayta.app.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** In-app text size: scales every sp-sized text on top of the system font size. */
enum class TextSize(val scale: Float) {
    SMALL(0.9f),
    MEDIUM(1f),
    LARGE(1.15f);

    companion object {
        val DEFAULT = MEDIUM
    }
}

/** Remembers the chosen text size on this device (same settings file as other app preferences). */
class TextSizeStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _size = MutableStateFlow(read())
    val size: StateFlow<TextSize> = _size.asStateFlow()

    fun set(size: TextSize) {
        prefs.edit { putString(KEY, size.name) }
        _size.value = size
    }

    private fun read(): TextSize =
        prefs.getString(KEY, null)?.let { saved -> TextSize.entries.firstOrNull { it.name == saved } }
            ?: TextSize.DEFAULT

    private companion object {
        const val PREFS = "wainhattayta_settings"
        const val KEY = "text_size"
    }
}
