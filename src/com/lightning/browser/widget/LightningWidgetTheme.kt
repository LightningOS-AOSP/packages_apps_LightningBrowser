package com.lightning.browser.widget

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.widget.RemoteViews
import com.lightning.browser.R
import com.lightning.browser.ui.BrowserStore
import com.lightning.browser.ui.theme.ThemeMode

internal data class WidgetPalette(
    val surfaceDrawable: Int,
    val tileDrawable: Int,
    val pillDrawable: Int,
    val circleDrawable: Int,
    val amberCircleDrawable: Int,
    val onSurface: Int,
    val onSurfaceVariant: Int,
    val primary: Int,
    val onPrimary: Int,
    val secondary: Int,
)

internal object LightningWidgetTheme {

    fun resolve(context: Context): WidgetPalette {
        val mode = BrowserStore.loadThemeMode(context)
        val systemDark = (Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        return when {
            mode == ThemeMode.AMOLED -> WidgetPalette(
                surfaceDrawable = R.drawable.widget_surface_amoled,
                tileDrawable = R.drawable.widget_tile_amoled,
                pillDrawable = R.drawable.widget_pill_amoled,
                circleDrawable = R.drawable.widget_circle_amoled,
                amberCircleDrawable = R.drawable.widget_amber_circle_amoled,
                onSurface = 0xFFF2EEF5.toInt(),
                onSurfaceVariant = 0xFFA09CA8.toInt(),
                primary = 0xFFFFB02E.toInt(),
                onPrimary = 0xFF381E00.toInt(),
                secondary = 0xFFD8C6FF.toInt(),
            )
            mode == ThemeMode.DARK || (mode == ThemeMode.SYSTEM && systemDark) -> WidgetPalette(
                surfaceDrawable = R.drawable.widget_surface_dark,
                tileDrawable = R.drawable.widget_tile_dark,
                pillDrawable = R.drawable.widget_pill_dark,
                circleDrawable = R.drawable.widget_circle_dark,
                amberCircleDrawable = R.drawable.widget_amber_circle,
                onSurface = 0xFFE6E0E9.toInt(),
                onSurfaceVariant = 0xFF938F99.toInt(),
                primary = 0xFFF5A623.toInt(),
                onPrimary = 0xFF412402.toInt(),
                secondary = 0xFFD0BCFF.toInt(),
            )
            else -> WidgetPalette(
                surfaceDrawable = R.drawable.widget_surface_light,
                tileDrawable = R.drawable.widget_tile_light,
                pillDrawable = R.drawable.widget_pill_light,
                circleDrawable = R.drawable.widget_circle_light,
                amberCircleDrawable = R.drawable.widget_amber_circle,
                onSurface = 0xFF1E1B16.toInt(),
                onSurfaceVariant = 0xFF5C564E.toInt(),
                primary = 0xFFA05D00.toInt(),
                onPrimary = 0xFFFFFFFF.toInt(),
                secondary = 0xFF66538A.toInt(),
            )
        }
    }

    fun applyChrome(
        views: RemoteViews,
        palette: WidgetPalette,
        hasBoltButton: Boolean = true,
        hasSearchIcon: Boolean = true,
    ) {
        views.setInt(R.id.widget_root, "setBackgroundResource", palette.surfaceDrawable)
        views.setInt(R.id.widget_search_area, "setBackgroundResource", palette.pillDrawable)
        views.setInt(R.id.widget_incognito_btn, "setBackgroundResource", palette.tileDrawable)
        views.setInt(R.id.widget_incognito_icon, "setColorFilter", palette.secondary)
        views.setInt(R.id.widget_bolt_icon, "setColorFilter", palette.onPrimary)
        if (hasBoltButton) {
            views.setInt(R.id.widget_bolt_btn, "setBackgroundResource", palette.amberCircleDrawable)
        }
        if (hasSearchIcon) {
            views.setInt(R.id.widget_search_icon, "setColorFilter", palette.onSurfaceVariant)
            views.setTextColor(R.id.widget_search_hint, palette.onSurfaceVariant)
        } else {
            views.setTextColor(R.id.widget_search_hint, palette.onSurface)
        }
    }
}
