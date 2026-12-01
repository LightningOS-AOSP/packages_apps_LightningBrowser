package com.lightning.browser.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.lightning.browser.MainActivity
import com.lightning.browser.R
import com.lightning.browser.ui.BrowserStore

private data class DeckSlotIds(
    val containerId: Int,
    val iconId: Int,
    val monogramId: Int,
    val labelId: Int,
)

private sealed interface DeckItem {
    val label: String

    data class Site(override val label: String, val domain: String) : DeckItem
    data class Action(override val label: String, val action: String, val iconRes: Int) : DeckItem
}

class CommandDeckWidgetProvider : AppWidgetProvider() {

    private val slotIds = listOf(
        DeckSlotIds(R.id.widget_slot_0, R.id.widget_slot_0_icon, R.id.widget_slot_0_monogram, R.id.widget_slot_0_label),
        DeckSlotIds(R.id.widget_slot_1, R.id.widget_slot_1_icon, R.id.widget_slot_1_monogram, R.id.widget_slot_1_label),
        DeckSlotIds(R.id.widget_slot_2, R.id.widget_slot_2_icon, R.id.widget_slot_2_monogram, R.id.widget_slot_2_label),
        DeckSlotIds(R.id.widget_slot_3, R.id.widget_slot_3_icon, R.id.widget_slot_3_monogram, R.id.widget_slot_3_label),
    )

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
        val items = resolveDeckItems(context)
        val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
        val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
        val compactWidth = minWidth in 1..209
        val hideDeckRow = minHeight in 1..94

        val views = RemoteViews(context.packageName, R.layout.widget_command_deck)
        LightningWidgetTheme.applyChrome(views, palette)
        views.setViewVisibility(R.id.widget_search_hint, if (compactWidth) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.widget_deck_row, if (hideDeckRow) View.GONE else View.VISIBLE)

        views.setOnClickPendingIntent(
            R.id.widget_bolt_btn,
            LightningWidgetIntents.actionPendingIntent(context, MainActivity.WIDGET_ACTION_HOME, 201),
        )
        views.setOnClickPendingIntent(
            R.id.widget_search_area,
            LightningWidgetIntents.actionPendingIntent(context, MainActivity.WIDGET_ACTION_SEARCH, 202),
        )
        views.setOnClickPendingIntent(
            R.id.widget_incognito_btn,
            LightningWidgetIntents.incognitoPendingIntent(context, 203),
        )

        slotIds.forEachIndexed { index, ids ->
            val item = items[index]
            views.setInt(ids.containerId, "setBackgroundResource", palette.tileDrawable)
            views.setTextViewText(ids.labelId, item.label)
            views.setTextColor(ids.labelId, palette.onSurface)

            when (item) {
                is DeckItem.Site -> {
                    views.setViewVisibility(ids.iconId, View.GONE)
                    views.setViewVisibility(ids.monogramId, View.VISIBLE)
                    val letter = item.label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "W"
                    views.setTextViewText(ids.monogramId, letter)
                    views.setTextColor(ids.monogramId, palette.primary)
                    views.setOnClickPendingIntent(
                        ids.containerId,
                        LightningWidgetIntents.openUrlPendingIntent(context, item.domain, 210 + index),
                    )
                }
                is DeckItem.Action -> {
                    views.setViewVisibility(ids.monogramId, View.GONE)
                    views.setViewVisibility(ids.iconId, View.VISIBLE)
                    views.setImageViewResource(ids.iconId, item.iconRes)
                    views.setInt(ids.iconId, "setColorFilter", palette.primary)
                    views.setOnClickPendingIntent(
                        ids.containerId,
                        LightningWidgetIntents.actionPendingIntent(context, item.action, 220 + index),
                    )
                }
            }
        }

        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    private fun resolveDeckItems(context: Context): List<DeckItem> {
        val result = mutableListOf<DeckItem>()
        val seenDomains = mutableSetOf<String>()

        BrowserStore.loadPinnedSites(context).forEach { pinned ->
            if (result.size < 4 && seenDomains.add(pinned.domain.lowercase())) {
                result += DeckItem.Site(pinned.title.ifBlank { pinned.domain }, pinned.domain)
            }
        }
        BrowserStore.loadBookmarks(context).forEach { bm ->
            if (result.size < 4 && seenDomains.add(bm.domain.lowercase())) {
                result += DeckItem.Site(bm.title.ifBlank { bm.domain }, bm.domain)
            }
        }

        val fallbacks = listOf(
            DeckItem.Action(context.getString(R.string.widget_bookmarks), MainActivity.WIDGET_ACTION_BOOKMARKS, R.drawable.ic_widget_bookmarks),
            DeckItem.Action(context.getString(R.string.widget_downloads), MainActivity.WIDGET_ACTION_DOWNLOADS, R.drawable.ic_widget_downloads),
            DeckItem.Action(context.getString(R.string.widget_history), MainActivity.WIDGET_ACTION_HISTORY, R.drawable.ic_widget_history),
            DeckItem.Action(context.getString(R.string.widget_saved_pages), MainActivity.WIDGET_ACTION_SAVED_PAGES, R.drawable.ic_widget_saved_pages),
        )
        for (fallback in fallbacks) {
            if (result.size >= 4) break
            result += fallback
        }
        return result
    }
}
