package com.lightning.browser.translate

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object BergamotEngine {

    private const val ENGINE_URL = "https://appassets.androidplatform.net/assets/translator/engine.html"
    private const val IDLE_TIMEOUT_MS = 300_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val initMutex = Mutex()
    private val pendingRequests = ConcurrentHashMap<String, CompletableDeferred<JSONArray>>()
    private val requestTabs = ConcurrentHashMap<String, String>()

    private var engineWebView: WebView? = null
    private var replyProxy: JavaScriptReplyProxy? = null
    private var readyDeferred: CompletableDeferred<Unit>? = null
    private var idleJob: Job? = null

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun ensureEngine(context: Context): JavaScriptReplyProxy =
        withContext(Dispatchers.Main) {
            initMutex.withLock {
                val existing = engineWebView
                val existingProxy = replyProxy
                if (existing != null && existingProxy != null) {
                    existing.onResume()
                    return@withLock existingProxy
                }

                val appContext = context.applicationContext
                val assetLoader = WebViewAssetLoader.Builder()
                    .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(appContext))
                    .addPathHandler(
                        "/models/",
                        WebViewAssetLoader.InternalStoragePathHandler(
                            appContext,
                            ModelRepository.modelRootDir(appContext),
                        ),
                    )
                    .build()

                val ready = CompletableDeferred<Unit>()
                readyDeferred = ready

                val wv = WebView(appContext).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView,
                            request: WebResourceRequest,
                        ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)
                    }
                }

                if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                    WebViewCompat.addWebMessageListener(
                        wv,
                        "__lightningBridge",
                        setOf("https://appassets.androidplatform.net"),
                    ) { _, message, _, _, proxy ->
                        replyProxy = proxy
                        val raw = message.data ?: return@addWebMessageListener
                        handleEngineMessage(raw)
                    }
                }

                engineWebView = wv
                wv.onResume()
                wv.loadUrl(ENGINE_URL)
                ready.await()
                replyProxy ?: throw IllegalStateException("Translator bridge unavailable")
            }
        }

    private fun handleEngineMessage(raw: String) {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return
        when (json.optString("type")) {
            "ready" -> readyDeferred?.complete(Unit)
            "translated" -> {
                val reqId = json.optString("requestId")
                requestTabs.remove(reqId)
                val items = json.optJSONArray("items") ?: JSONArray()
                pendingRequests.remove(reqId)?.complete(items)
            }
            "error" -> {
                val reqId = json.optString("requestId")
                requestTabs.remove(reqId)
                val msg = json.optString("message", "Translation error")
                pendingRequests.remove(reqId)?.completeExceptionally(IllegalStateException(msg))
            }
        }
    }

    fun warmup(context: Context) {
        if (engineWebView != null && replyProxy != null) return
        scope.launch {
            runCatching { ensureEngine(context) }
        }
    }

    fun cancelTab(tabId: String) {
        val toCancel = requestTabs.entries.filter { it.value == tabId }.map { it.key }
        toCancel.forEach { reqId ->
            requestTabs.remove(reqId)
            pendingRequests.remove(reqId)?.completeExceptionally(IllegalStateException("removed by filter"))
        }
        runCatching {
            replyProxy?.postMessage(
                JSONObject()
                    .put("type", "cancelTab")
                    .put("tabId", tabId)
                    .toString(),
            )
        }
    }

    suspend fun translateBatch(
        context: Context,
        tabId: String,
        from: String,
        to: String,
        items: JSONArray,
    ): JSONArray = withContext(Dispatchers.Main) {
        idleJob?.cancel()
        val proxy = ensureEngine(context)
        val requestId = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<JSONArray>()
        requestTabs[requestId] = tabId
        pendingRequests[requestId] = deferred

        val payload = JSONObject()
            .put("type", "translate")
            .put("requestId", requestId)
            .put("tabId", tabId)
            .put("from", from)
            .put("to", to)
            .put("registryStamp", ModelRepository.registryStamp)
            .put("items", items)

        proxy.postMessage(payload.toString())
        try {
            deferred.await()
        } finally {
            scheduleIdleCleanup()
        }
    }

    private fun scheduleIdleCleanup() {
        idleJob?.cancel()
        idleJob = scope.launch {
            delay(IDLE_TIMEOUT_MS)
            if (pendingRequests.isEmpty()) {
                destroyEngine()
            } else {
                scheduleIdleCleanup()
            }
        }
    }

    fun releaseIfIdleOrLowMemory() {
        scope.launch {
            destroyEngine()
        }
    }

    private fun destroyEngine() {
        idleJob?.cancel()
        idleJob = null
        runCatching {
            replyProxy?.postMessage(JSONObject().put("type", "cleanup").toString())
        }
        pendingRequests.values.forEach {
            it.completeExceptionally(IllegalStateException("Engine released"))
        }
        pendingRequests.clear()
        requestTabs.clear()
        engineWebView?.let { wv ->
            runCatching {
                wv.stopLoading()
                wv.destroy()
            }
        }
        engineWebView = null
        replyProxy = null
        readyDeferred = null
    }
}
