package com.wainhattayta.app.ui

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * The interface is Arabic by design (see the spec): every screen, widget and
 * notification renders in Arabic regardless of the phone's language, while
 * item names themselves may be Arabic or English. Wrap the base context of
 * an activity (or any component that inflates UI) with this.
 */
fun Context.withArabicLocale(): Context {
    val locale = Locale("ar")
    Locale.setDefault(locale)
    val config = Configuration(resources.configuration)
    config.setLocale(locale)
    config.setLayoutDirection(locale)
    return createConfigurationContext(config)
}
