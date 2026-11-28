package com.lightning.browser.translate

import android.content.Context
import android.webkit.WebView
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

sealed class TabTranslationState {
    data object Idle : TabTranslationState()
    data class Prompt(val from: String, val to: String) : TabTranslationState()
    data class ChooseLanguage(val from: String) : TabTranslationState()
    data class Downloading(val pair: String, val progress: Float, val label: String) : TabTranslationState()
    data class Translating(val from: String, val to: String) : TabTranslationState()
    data class Translated(
        val from: String,
        val to: String,
        val showingOriginal: Boolean = false,
        val bannerHidden: Boolean = false,
    ) : TabTranslationState()
    data class Error(val message: String) : TabTranslationState()
}

object TranslationManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val tabWebViews = ConcurrentHashMap<String, WebView>()
    private val tabProxies = ConcurrentHashMap<String, JavaScriptReplyProxy>()
    private val pendingMode = ConcurrentHashMap<String, String>()
    private val pendingTargetLangs = ConcurrentHashMap<String, String>()
    private val _tabStates = MutableStateFlow<Map<String, TabTranslationState>>(emptyMap())
    val tabStates: StateFlow<Map<String, TabTranslationState>> = _tabStates.asStateFlow()

    @Volatile
    private var cachedDomScript: String? = null

    private fun domScript(context: Context): String =
        cachedDomScript ?: context.assets.open("translator/dom_translator.js")
            .bufferedReader().use { it.readText() }
            .also { cachedDomScript = it }

    fun attachTabWebView(tabId: String, webView: WebView) {
        if (tabWebViews[tabId] === webView) return
        tabWebViews[tabId] = webView
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            runCatching {
                WebViewCompat.addWebMessageListener(
                    webView,
                    "__lightningBridge",
                    setOf("*"),
                ) { _, message, _, _, proxy ->
                    tabProxies[tabId] = proxy
                    val raw = message.data ?: return@addWebMessageListener
                    handleTabMessage(webView.context.applicationContext, tabId, raw)
                }
            }
        }
    }

    fun onPageStarted(tabId: String) {
        tabProxies[tabId]?.let { proxy ->
            runCatching { proxy.postMessage(JSONObject().put("type", "stop").toString()) }
        }
        pendingMode.remove(tabId)
        pendingTargetLangs.remove(tabId)
        updateState(tabId, TabTranslationState.Idle)
    }

    fun detectPageLanguage(context: Context, tabId: String) {
        val current = _tabStates.value[tabId]
        if (current is TabTranslationState.Translating ||
            current is TabTranslationState.Downloading ||
            current is TabTranslationState.Translated
        ) return
        val webView = tabWebViews[tabId] ?: return
        val appContext = context.applicationContext
        val script = domScript(appContext)
        pendingMode[tabId] = "prompt"
        webView.evaluateJavascript(script) {
            val proxy = tabProxies[tabId]
            if (proxy != null) {
                proxy.postMessage(JSONObject().put("type", "detect").put("tabId", tabId).toString())
            } else {
                webView.evaluateJavascript(
                    "window.__lightningTranslator && window.__lightningTranslator.detect(${JSONObject.quote(tabId)});",
                    null,
                )
            }
        }
    }

    fun defaultTargetLanguage(): String =
        Locale.getDefault().language.lowercase().takeIf { lang ->
            ModelRepository.supportedLanguages.any { it.code == lang }
        } ?: "en"

    fun translateTab(
        context: Context,
        tabId: String,
        targetLang: String = defaultTargetLanguage(),
        sourceLangOverride: String? = null,
    ) {
        val webView = tabWebViews[tabId] ?: return
        val appContext = context.applicationContext
        val script = domScript(appContext)
        webView.evaluateJavascript(script) {
            if (sourceLangOverride != null) {
                startTranslation(appContext, tabId, sourceLangOverride, targetLang)
            } else {
                pendingMode[tabId] = "translate"
                pendingTargetLangs[tabId] = targetLang
                val proxy = tabProxies[tabId]
                if (proxy != null) {
                    proxy.postMessage(JSONObject().put("type", "detect").put("tabId", tabId).toString())
                } else {
                    webView.evaluateJavascript(
                        "window.__lightningTranslator && window.__lightningTranslator.detect(${JSONObject.quote(tabId)});",
                        null,
                    )
                }
            }
        }
    }

    fun toggleOriginal(tabId: String) {
        val current = _tabStates.value[tabId] as? TabTranslationState.Translated ?: return
        val proxy = tabProxies[tabId] ?: return
        if (current.showingOriginal) {
            updateState(tabId, current.copy(showingOriginal = false, bannerHidden = false))
            proxy.postMessage(
                JSONObject()
                    .put("type", "start")
                    .put("tabId", tabId)
                    .put("from", current.from)
                    .put("to", current.to)
                    .toString(),
            )
        } else {
            updateState(tabId, current.copy(showingOriginal = true, bannerHidden = false))
            proxy.postMessage(JSONObject().put("type", "restore").toString())
        }
    }

    fun dismissBanner(tabId: String) {
        when (val current = _tabStates.value[tabId]) {
            is TabTranslationState.Translated ->
                updateState(tabId, current.copy(bannerHidden = true))
            is TabTranslationState.Prompt,
            is TabTranslationState.ChooseLanguage,
            is TabTranslationState.Error ->
                updateState(tabId, TabTranslationState.Idle)
            else -> Unit
        }
    }

    fun stopTab(tabId: String) {
        tabProxies[tabId]?.let { proxy ->
            runCatching { proxy.postMessage(JSONObject().put("type", "restore").toString()) }
        }
        updateState(tabId, TabTranslationState.Idle)
    }

    private fun handleTabMessage(context: Context, tabId: String, raw: String) {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return
        when (json.optString("type")) {
            "detect" -> {
                val docLang = json.optString("docLang")
                val sample = json.optString("sample")
                val detected = LanguageDetector.detect(docLang, sample)
                val mode = pendingMode.remove(tabId) ?: "prompt"
                val target = pendingTargetLangs.remove(tabId) ?: defaultTargetLanguage()
                if (mode == "prompt") {
                    if (detected != target && ModelRepository.canTranslate(detected, target)) {
                        val cur = _tabStates.value[tabId]
                        if (cur == null || cur is TabTranslationState.Idle) {
                            updateState(tabId, TabTranslationState.Prompt(detected, target))
                        }
                    }
                } else {
                    if (detected == target) {
                        updateState(tabId, TabTranslationState.ChooseLanguage(detected))
                    } else {
                        startTranslation(context, tabId, detected, target)
                    }
                }
            }
            "batch" -> {
                val from = json.optString("from")
                val to = json.optString("to")
                val items = json.optJSONArray("items") ?: return
                if (items.length() == 0) return
                scope.launch {
                    runCatching {
                        val translated = BergamotEngine.translateBatch(
                            context = context,
                            tabId = tabId,
                            from = from,
                            to = to,
                            items = items,
                        )
                        tabProxies[tabId]?.postMessage(
                            JSONObject()
                                .put("type", "apply")
                                .put("items", translated)
                                .toString(),
                        )
                        val cur = _tabStates.value[tabId]
                        if (cur is TabTranslationState.Translating) {
                            updateState(tabId, TabTranslationState.Translated(from, to, showingOriginal = false))
                        }
                    }.onFailure { err ->
                        updateState(tabId, TabTranslationState.Error(err.message ?: "Translation failed"))
                    }
                }
            }
        }
    }

    private fun startTranslation(
        context: Context,
        tabId: String,
        from: String,
        to: String,
    ) {
        if (!ModelRepository.canTranslate(from, to)) {
            updateState(
                tabId,
                TabTranslationState.Error(
                    "No offline model for ${ModelRepository.displayName(from)} \u2192 ${ModelRepository.displayName(to)}",
                ),
            )
            return
        }

        scope.launch {
            val collector = launch {
                ModelRepository.downloadProgress.collect { dp ->
                    if (dp is DownloadProgress.Downloading) {
                        updateState(tabId, TabTranslationState.Downloading(dp.pair, dp.progress, dp.label))
                    }
                }
            }
            val result = ModelRepository.ensureModels(context, from, to)
            collector.cancel()

            result.onSuccess {
                updateState(tabId, TabTranslationState.Translating(from, to))
                val proxy = tabProxies[tabId]
                val startMsg = JSONObject()
                    .put("type", "start")
                    .put("tabId", tabId)
                    .put("from", from)
                    .put("to", to)
                    .toString()
                if (proxy != null) {
                    proxy.postMessage(startMsg)
                } else {
                    tabWebViews[tabId]?.evaluateJavascript(
                        "window.__lightningTranslator && window.__lightningTranslator.start(${JSONObject.quote(tabId)}, ${JSONObject.quote(from)}, ${JSONObject.quote(to)});",
                        null,
                    )
                }
            }.onFailure { err ->
                updateState(tabId, TabTranslationState.Error(err.message ?: "Model download failed"))
            }
        }
    }

    private fun updateState(tabId: String, state: TabTranslationState) {
        _tabStates.value = _tabStates.value + (tabId to state)
    }
}
