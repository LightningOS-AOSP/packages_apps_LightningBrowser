package com.lightning.browser.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.lightning.browser.MainActivity
import com.lightning.browser.R

class SearchBarWidgetProvider : AppWidgetProvider() {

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
        val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
        val compact = minWidth in 1..209

        val views = RemoteViews(context.packageName, R.layout.widget_search_pill)
        LightningWidgetTheme.applyChrome(views, palette)
        views.setInt(R.id.widget_incognito_btn, "setBackgroundResource", palette.circleDrawable)
        views.setInt(R.id.widget_search_icon_btn, "setBackgroundResource", palette.circleDrawable)
        views.setInt(R.id.widget_search_btn_icon, "setColorFilter", palette.onSurface)

        views.setViewVisibility(R.id.widget_search_area, if (compact) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.widget_search_icon_btn, if (compact) View.VISIBLE else View.GONE)

        val searchPending = LightningWidgetIntents.actionPendingIntent(context, MainActivity.WIDGET_ACTION_SEARCH, 102)
        views.setOnClickPendingIntent(
            R.id.widget_bolt_btn,
            LightningWidgetIntents.actionPendingIntent(context, MainActivity.WIDGET_ACTION_HOME, 101),
        )
        views.setOnClickPendingIntent(R.id.widget_search_area, searchPending)
        views.setOnClickPendingIntent(R.id.widget_search_icon_btn, searchPending)
        views.setOnClickPendingIntent(
            R.id.widget_incognito_btn,
            LightningWidgetIntents.incognitoPendingIntent(context, 103),
        )

        appWidgetManager.updateAppWidget(appWidgetId, views)
    }
}
