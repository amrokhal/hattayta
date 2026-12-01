package com.wainhattayta.app.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.wainhattayta.app.MainActivity
import com.wainhattayta.app.R
import com.wainhattayta.app.ui.voice.SttHelper
import com.wainhattayta.app.ui.withArabicLocale

/**
 * Home-screen widget: a search box (tap → the app, search field focused),
 * a microphone (tap → the app listening right away; shown only if the phone
 * can recognise speech at all), and an add button (tap → camera capture).
 * The widget shows Arabic even on a phone set to another language, like the app.
 */
class WainHattaytaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, buildViews(context)) }
    }

    private fun buildViews(context: Context): RemoteViews {
        // Arabic strings regardless of the phone's language.
        val ar = context.withArabicLocale()
        return RemoteViews(context.packageName, R.layout.widget_wain).apply {
            setTextViewText(R.id.widget_title, ar.getString(R.string.app_name))
            setTextViewText(R.id.widget_search_hint, ar.getString(R.string.home_search_placeholder))
            setTextViewText(R.id.widget_add, ar.getString(R.string.home_capture))
            setOnClickPendingIntent(R.id.widget_search, pendingIntent(context, MainActivity.ACTION_WIDGET_SEARCH))
            setOnClickPendingIntent(R.id.widget_mic, pendingIntent(context, MainActivity.ACTION_WIDGET_VOICE))
            setOnClickPendingIntent(R.id.widget_add, pendingIntent(context, MainActivity.ACTION_CAPTURE))
            // No speech recognizer on this phone → hide the mic instead of a dead button.
            setViewVisibility(R.id.widget_mic, if (SttHelper.isAvailable(context)) View.VISIBLE else View.GONE)
        }
    }

    private fun pendingIntent(context: Context, action: String): PendingIntent {
        // A fresh activity each tap, like the "سجّل حاجة" app shortcut: the action
        // is always honoured, even if the app is already open.
        val intent = Intent(context, MainActivity::class.java)
            .setAction(action)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(
            context,
            action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
