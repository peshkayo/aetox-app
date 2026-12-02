package com.detox.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent

class DetoxWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        DetoxWidgetUpdater.updateAll(context)
    }

    override fun onEnabled(context: Context) {
        DetoxWidgetUpdater.updateAll(context)
    }
}
