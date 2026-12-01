package com.wainhattayta.app.ui

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Arabic date, e.g. "15 مايو 2026، 3:20 م": Arabic month names with Western
 * digits (ar-u-nu-latn), in the phone's timezone.
 */
fun formatArabicDate(epochMillis: Long): String {
    val locale = Locale.forLanguageTag("ar-u-nu-latn")
    val formatter = DateTimeFormatter.ofPattern("d MMMM yyyy، h:mm a", locale)
    return Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(formatter)
}
