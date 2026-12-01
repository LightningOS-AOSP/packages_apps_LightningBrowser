package com.lightning.browser.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.lightning.browser.IncognitoActivity
import com.lightning.browser.MainActivity

internal object LightningWidgetIntents {

    private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    fun actionPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            this.action = Intent.ACTION_MAIN
            putExtra(MainActivity.EXTRA_WIDGET_ACTION, action)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(context, requestCode, intent, FLAGS)
    }

    fun incognitoPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, IncognitoActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return PendingIntent.getActivity(context, requestCode, intent, FLAGS)
    }

    fun openUrlPendingIntent(context: Context, urlOrDomain: String, requestCode: Int): PendingIntent {
        val fullUrl = if (urlOrDomain.startsWith("http://") || urlOrDomain.startsWith("https://")) {
            urlOrDomain
        } else {
            "https://$urlOrDomain"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(fullUrl), context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(context, requestCode, intent, FLAGS)
    }
}
