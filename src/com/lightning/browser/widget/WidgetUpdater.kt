package com.lightning.browser.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

object WidgetUpdater {

    private val providers = listOf(
        SearchBarWidgetProvider::class.java,
        CommandDeckWidgetProvider::class.java,
        QuickBoltWidgetProvider::class.java,
    )

    fun updateAll(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return
        for (provider in providers) {
            val ids = manager.getAppWidgetIds(ComponentName(appContext, provider))
            if (ids.isNotEmpty()) {
                val intent = Intent(appContext, provider).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                appContext.sendBroadcast(intent)
            }
        }
    }
}
