package com.lightning.browser.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.lightning.browser.MainActivity
import com.lightning.browser.R

class QuickBoltWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (appWidgetId in appWidgetIds) {
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            updateWidget(context, appWidgetManager, appWidgetId, options)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        updateWidget(context, appWidgetManager, appWidgetId, newOptions)
    }

    private fun updateWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        options: Bundle,
    ) {
        val palette = LightningWidgetTheme.resolve(context)
        val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 120)
        val compact = minWidth in 1..149

        val views = RemoteViews(context.packageName, R.layout.widget_quick_bolt)
        LightningWidgetTheme.applyChrome(
            views = views,
            palette = palette,
            hasBoltButton = true,
            hasSearchIcon = false,
        )
        views.setViewVisibility(R.id.widget_search_hint, if (compact) View.GONE else View.VISIBLE)

        views.setOnClickPendingIntent(
            R.id.widget_search_area,
            LightningWidgetIntents.actionPendingIntent(context, MainActivity.WIDGET_ACTION_SEARCH, 301),
        )
        views.setOnClickPendingIntent(
            R.id.widget_incognito_btn,
            LightningWidgetIntents.incognitoPendingIntent(context, 302),
        )

        appWidgetManager.updateAppWidget(appWidgetId, views)
    }
}
