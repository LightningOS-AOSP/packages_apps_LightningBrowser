package com.lightning.browser

import android.app.ActivityManager
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Rational
import android.webkit.CookieManager
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.lightning.browser.ui.BrowserStore
import com.lightning.browser.ui.browser.BrowserDownloads
import com.lightning.browser.ui.root.LightningBrowserRoot

data class IncomingPdfRequest(
    val uri: Uri,
    val title: String,
    val token: Long,
)

class MainActivity : ComponentActivity() {

    private val incomingUrl = mutableStateOf<Pair<String, Long>?>(null)
    private val incomingPdf = mutableStateOf<IncomingPdfRequest?>(null)
    private val widgetAction = mutableStateOf<Pair<String, Long>?>(null)
    private val inPictureInPicture = mutableStateOf(false)

    private var hasActiveVideo = false
    private var videoWidth = 16
    private var videoHeight = 9
    private var prepareVideoForPip: (() -> Unit)? = null
    private var restoreVideoFromPip: (() -> Unit)? = null
    private var togglePipPlayPause: (() -> Unit)? = null
    private var resumeVideoInPip: (() -> Unit)? = null

    private val pipReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_PIP_TOGGLE_PLAY) {
                togglePipPlayPause?.invoke()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(pipReceiver, IntentFilter(ACTION_PIP_TOGGLE_PLAY), RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(pipReceiver, IntentFilter(ACTION_PIP_TOGGLE_PLAY))
        }
        CookieManager.getInstance().setAcceptCookie(true)
        WebView.startSafeBrowsing(this, null)
        if (savedInstanceState == null &&
            BrowserStore.loadHistoryAutoClean(this) == BrowserStore.HistoryAutoClean.ON_CLOSE
        ) {
            BrowserStore.clearHistory(this)
        }
        BrowserDownloads.cleanupOldPreviewCache(this)
        handleIntent(intent)
        setContent {
            LightningBrowserRoot(
                initialUrl = incomingUrl.value,
                initialPdf = incomingPdf.value,
                widgetAction = widgetAction.value,
                inPictureInPicture = inPictureInPicture.value,
                onVideoStateChanged = { playing, w, h ->
                    hasActiveVideo = playing
                    if (w > 0 && h > 0) {
                        videoWidth = w
                        videoHeight = h
                    }
                    updateAutoPipParams()
                },
                onRegisterPipCallbacks = { onPrepare, onRestore, onTogglePlay, onResumeInPip ->
                    prepareVideoForPip = onPrepare
                    restoreVideoFromPip = onRestore
                    togglePipPlayPause = onTogglePlay
                    resumeVideoInPip = onResumeInPip
                },
            )
        }
    }

    private fun buildPipParams(autoEnter: Boolean = false): PictureInPictureParams {
        val ratio = if (videoWidth > 0 && videoHeight > 0) {
            val clamped = (videoWidth.toFloat() / videoHeight.toFloat()).coerceIn(0.45f, 2.35f)
            Rational((clamped * 100).toInt(), 100)
        } else {
            Rational(16, 9)
        }
        val toggleIntent = PendingIntent.getBroadcast(
            this,
            0,
            Intent(ACTION_PIP_TOGGLE_PLAY).setPackage(packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val iconRes = if (hasActiveVideo) R.drawable.ic_pip_pause else R.drawable.ic_pip_play
        val label = if (hasActiveVideo) "Pause" else "Play"
        val action = RemoteAction(Icon.createWithResource(this, iconRes), label, label, toggleIntent)
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(ratio)
            .setActions(listOf(action))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnter)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun updateAutoPipParams() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                setPictureInPictureParams(buildPipParams(autoEnter = hasActiveVideo))
            }
        }
    }

    fun requestPictureInPicture() {
        prepareVideoForPip?.invoke()
        runCatching {
            enterPictureInPictureMode(buildPipParams(autoEnter = false))
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (hasActiveVideo && !isInPictureInPictureMode) {
            prepareVideoForPip?.invoke()
            runCatching {
                enterPictureInPictureMode(buildPipParams(autoEnter = false))
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPictureInPicture.value = isInPictureInPictureMode
        if (isInPictureInPictureMode) {
            prepareVideoForPip?.invoke()
            window.decorView.postDelayed({ resumeVideoInPip?.invoke() }, 180L)
        } else {
            restoreVideoFromPip?.invoke()
        }
    }

    override fun onResume() {
        super.onResume()
        cleanupOrphanedPrivateDownloads()
    }

    override fun onPause() {
        super.onPause()
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { CookieManager.getInstance().flush() }
        }
    }

    override fun onStop() {
        super.onStop()
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { CookieManager.getInstance().flush() }
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(pipReceiver) }
        if (isFinishing &&
            BrowserStore.loadHistoryAutoClean(this) == BrowserStore.HistoryAutoClean.ON_CLOSE
        ) {
            BrowserStore.clearHistory(this)
        }
        super.onDestroy()
    }

    private fun cleanupOrphanedPrivateDownloads() {
        if (!BrowserStore.loadDeletePrivateDownloads(this)) return
        val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val incognitoAlive = am?.runningAppProcesses?.any {
            it.processName == "${packageName}:incognito"
        } == true
        if (!incognitoAlive) {
            BrowserStore.popAllPrivateDownloads(this).forEach { rec ->
                BrowserDownloads.deleteByFileName(this, rec.fileName, rec.relativePath)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val wAction = intent?.getStringExtra(EXTRA_WIDGET_ACTION)
        if (!wAction.isNullOrBlank()) {
            widgetAction.value = wAction to System.nanoTime()
        }
        val data = intent?.data ?: return
        val sanitized = data.toString().trim { it.code <= 0x20 }.filterNot { it in "\t\n\r" }
        val normalized = Uri.parse(sanitized).normalizeScheme()
        val scheme = normalized.scheme?.lowercase().orEmpty()
        val mime = intent.type ?: runCatching { contentResolver.getType(data) }.getOrNull()
        val isPdf = mime.equals("application/pdf", ignoreCase = true) ||
            data.lastPathSegment?.endsWith(".pdf", ignoreCase = true) == true

        if (isPdf && (scheme == "content" || scheme == "file")) {
            val title = resolveDisplayName(data)
            incomingPdf.value = IncomingPdfRequest(
                uri = data,
                title = title,
                token = System.nanoTime(),
            )
        } else if (scheme == "http" || scheme == "https") {
            incomingUrl.value = sanitized to System.nanoTime()
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        if (uri.scheme == "content") {
            runCatching {
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            val name = cursor.getString(idx)
                            if (!name.isNullOrBlank()) return name
                        }
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "document.pdf"
    }

    companion object {
        private const val ACTION_PIP_TOGGLE_PLAY = "com.lightning.browser.PIP_TOGGLE_PLAY"
        const val EXTRA_WIDGET_ACTION = "com.lightning.browser.EXTRA_WIDGET_ACTION"
        const val WIDGET_ACTION_SEARCH = "search"
        const val WIDGET_ACTION_HOME = "home"
        const val WIDGET_ACTION_BOOKMARKS = "bookmarks"
        const val WIDGET_ACTION_DOWNLOADS = "downloads"
        const val WIDGET_ACTION_HISTORY = "history"
        const val WIDGET_ACTION_SAVED_PAGES = "saved_pages"
    }
}
