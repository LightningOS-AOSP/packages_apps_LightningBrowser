package com.lightning.browser.translate

import android.content.Context
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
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
    private val lastDetectedLangs = ConcurrentHashMap<String, String>()
    private val tabHosts = ConcurrentHashMap<String, String>()
    private val autoTranslateHosts = ConcurrentHashMap<String, Pair<String, String>>()
    private val _tabStates = MutableStateFlow<Map<String, TabTranslationState>>(emptyMap())

    private fun hostOf(url: String?): String? =
        if (url.isNullOrBlank()) null
        else runCatching { Uri.parse(url).host?.lowercase()?.takeIf { it.isNotBlank() } }.getOrNull()
    val tabStates: StateFlow<Map<String, TabTranslationState>> = _tabStates.asStateFlow()

    @Volatile
    private var cachedDomScript: String? = null

    private const val DETECT_SNIPPET = """
(function() {
    var docLang = (document.documentElement && document.documentElement.lang) || '';
    if (!docLang && document.querySelector) {
        var meta = document.querySelector('meta[http-equiv="content-language"]') || 
                   document.querySelector('meta[name="language"]') ||
                   document.querySelector('meta[property="og:locale"]');
        if (meta) docLang = meta.getAttribute('content') || '';
    }
    var sample = '';
    var elements = document.querySelectorAll ? 
        document.querySelectorAll('article p, main p, [role="main"] p, p, h1, h2, h3, article, section') : [];
    var chunks = [];
    var totalLen = 0;
    for (var i = 0; i < elements.length && totalLen < 1500; i++) {
        var txt = (elements[i].innerText || elements[i].textContent || '').replace(/\s+/g, ' ').trim();
        if (txt.length >= 20) {
            chunks.push(txt);
            totalLen += txt.length;
        }
    }
    if (chunks.length > 0) {
        sample = chunks.join(' ');
    } else if (document.body) {
        sample = (document.body.innerText || document.body.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 1500);
    }
    return JSON.stringify({ docLang: docLang, sample: sample.slice(0, 1500) });
})()
"""

    private class LightningTranslationBridge(
        private val context: Context,
        private val tabId: String,
    ) {
        @JavascriptInterface
        fun postMessage(raw: String) {
            scope.launch(Dispatchers.Main) {
                handleTabMessage(context.applicationContext, tabId, raw)
            }
        }
    }

    private fun domScript(context: Context): String =
        cachedDomScript ?: context.assets.open("translator/dom_translator.js")
            .bufferedReader().use { it.readText() }
            .also { cachedDomScript = it }

    fun attachTabWebView(tabId: String, webView: WebView) {
        if (tabWebViews[tabId] === webView) return
        tabWebViews[tabId] = webView
        webView.addJavascriptInterface(
            LightningTranslationBridge(webView.context.applicationContext, tabId),
            "__lightningNativeBridge",
        )
    }

    fun onPageStarted(tabId: String, url: String? = null) {
        tabWebViews[tabId]?.evaluateJavascript("window.__lightningTranslator && window.__lightningTranslator.stop();", null)
        hostOf(url)?.let { tabHosts[tabId] = it }
        lastDetectedLangs.remove(tabId)
        updateState(tabId, TabTranslationState.Idle)
    }

    private fun unquoteJsString(raw: String?): String {
        if (raw == null || raw == "null" || raw.isBlank()) return ""
        return if (raw.startsWith("\"") && raw.endsWith("\"") && raw.length >= 2) {
            runCatching { org.json.JSONTokener(raw).nextValue().toString() }.getOrDefault(raw)
        } else {
            raw
        }
    }

    fun detectPageLanguage(context: Context, tabId: String, url: String? = null) {
        val host = hostOf(url ?: tabWebViews[tabId]?.url)?.also { tabHosts[tabId] = it } ?: tabHosts[tabId]
        val current = _tabStates.value[tabId]
        if (current is TabTranslationState.Translating ||
            current is TabTranslationState.Downloading ||
            current is TabTranslationState.Translated
        ) return
        val savedPair = host?.let { autoTranslateHosts[it] }
        if (savedPair != null) {
            lastDetectedLangs[tabId] = savedPair.first
            startTranslation(context.applicationContext, tabId, savedPair.first, savedPair.second)
            return
        }
        val webView = tabWebViews[tabId] ?: return
        executeLanguageDetection(context.applicationContext, tabId, webView, isRetry = false)
    }

    private fun executeLanguageDetection(
        context: Context,
        tabId: String,
        webView: WebView,
        isRetry: Boolean,
    ) {
        webView.evaluateJavascript(DETECT_SNIPPET) { rawResult ->
            val jsonString = unquoteJsString(rawResult)
            val json = runCatching { JSONObject(jsonString) }.getOrNull() ?: return@evaluateJavascript
            val docLang = json.optString("docLang")
            val sample = json.optString("sample")

            if (sample.length < 35 && !isRetry) {
                scope.launch {
                    delay(800L)
                    val wv = tabWebViews[tabId] ?: return@launch
                    executeLanguageDetection(context, tabId, wv, isRetry = true)
                }
                return@evaluateJavascript
            }

            val detected = LanguageDetector.detect(docLang, sample)
            val target = defaultTargetLanguage()
            if (detected != target && ModelRepository.canTranslate(detected, target)) {
                lastDetectedLangs[tabId] = detected
                val cur = _tabStates.value[tabId]
                if (cur == null || cur is TabTranslationState.Idle) {
                    updateState(tabId, TabTranslationState.Prompt(detected, target))
                }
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
        val knownSource = sourceLangOverride
            ?: (_tabStates.value[tabId] as? TabTranslationState.Prompt)?.from
            ?: lastDetectedLangs[tabId]
        updateState(tabId, TabTranslationState.Translating(knownSource ?: "", targetLang))
        BergamotEngine.warmup(appContext)
        if (knownSource != null && knownSource != targetLang && ModelRepository.canTranslate(knownSource, targetLang)) {
            startTranslation(appContext, tabId, knownSource, targetLang)
            return
        }

        webView.evaluateJavascript(DETECT_SNIPPET) { rawResult ->
            val jsonString = unquoteJsString(rawResult)
            val json = runCatching { JSONObject(jsonString) }.getOrNull()
            val docLang = json?.optString("docLang").orEmpty()
            val sample = json?.optString("sample").orEmpty()
            val detected = LanguageDetector.detect(docLang, sample)
            if (detected == targetLang) {
                updateState(tabId, TabTranslationState.ChooseLanguage(detected))
            } else {
                lastDetectedLangs[tabId] = detected
                updateState(tabId, TabTranslationState.Translating(detected, targetLang))
                startTranslation(appContext, tabId, detected, targetLang)
            }
        }
    }

    fun toggleOriginal(tabId: String) {
        val current = _tabStates.value[tabId] as? TabTranslationState.Translated ?: return
        val wv = tabWebViews[tabId]
        if (current.showingOriginal) {
            updateState(tabId, current.copy(showingOriginal = false, bannerHidden = false))
            val startCmd = "window.__lightningTranslator && window.__lightningTranslator.start(${JSONObject.quote(tabId)}, ${JSONObject.quote(current.from)}, ${JSONObject.quote(current.to)});"
            wv?.evaluateJavascript(startCmd, null)
        } else {
            updateState(tabId, current.copy(showingOriginal = true, bannerHidden = false))
            wv?.evaluateJavascript("window.__lightningTranslator && window.__lightningTranslator.showOriginal();", null)
        }
    }

    fun dismissBanner(tabId: String) {
        when (val current = _tabStates.value[tabId]) {
            is TabTranslationState.Translated ->
                updateState(tabId, current.copy(bannerHidden = true))
            is TabTranslationState.Translating -> stopTab(tabId)
            is TabTranslationState.Prompt,
            is TabTranslationState.ChooseLanguage,
            is TabTranslationState.Error ->
                updateState(tabId, TabTranslationState.Idle)
            else -> Unit
        }
    }

    fun stopTab(tabId: String) {
        val host = tabHosts[tabId] ?: hostOf(tabWebViews[tabId]?.url)
        host?.let { autoTranslateHosts.remove(it) }
        tabWebViews[tabId]?.evaluateJavascript("window.__lightningTranslator && window.__lightningTranslator.showOriginal();", null)
        updateState(tabId, TabTranslationState.Idle)
    }

    private fun handleTabMessage(context: Context, tabId: String, raw: String) {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val type = json.optString("type")
        if (type == "restored") {
            val from = json.optString("from")
            val to = json.optString("to")
            if (from.isNotBlank() && to.isNotBlank() && _tabStates.value[tabId] !is TabTranslationState.Idle) {
                updateState(tabId, TabTranslationState.Translated(from, to, showingOriginal = false, bannerHidden = true))
            }
            return
        }
        if (type != "batch") return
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
                if (_tabStates.value[tabId] is TabTranslationState.Idle) return@launch
                val wv = tabWebViews[tabId]
                val applyCmd = "window.__lightningTranslator && window.__lightningTranslator.apply(${translated});"
                wv?.evaluateJavascript(applyCmd, null)
                val cur = _tabStates.value[tabId]
                if (cur is TabTranslationState.Translating) {
                    updateState(tabId, TabTranslationState.Translated(from, to, showingOriginal = false, bannerHidden = true))
                }
            }.onFailure { err ->
                val msg = err.message.orEmpty()
                if (msg == "removed by filter" || msg == "Engine released" || _tabStates.value[tabId] is TabTranslationState.Idle) {
                    return@onFailure
                }
                updateState(tabId, TabTranslationState.Error(msg.ifBlank { "Translation failed" }))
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

        val host = tabHosts[tabId] ?: hostOf(tabWebViews[tabId]?.url)?.also { tabHosts[tabId] = it }
        host?.let { autoTranslateHosts[it] = from to to }
        updateState(tabId, TabTranslationState.Translating(from, to))
        BergamotEngine.warmup(context.applicationContext)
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
                if (_tabStates.value[tabId] is TabTranslationState.Idle) return@onSuccess
                val host = tabHosts[tabId] ?: hostOf(tabWebViews[tabId]?.url)?.also { tabHosts[tabId] = it }
        host?.let { autoTranslateHosts[it] = from to to }
        updateState(tabId, TabTranslationState.Translating(from, to))
                val wv = tabWebViews[tabId]
                val script = domScript(context)
                val startCmd = "window.__lightningTranslator && window.__lightningTranslator.start(${JSONObject.quote(tabId)}, ${JSONObject.quote(from)}, ${JSONObject.quote(to)});"
                wv?.evaluateJavascript("$script\n$startCmd", null)
            }.onFailure { err ->
                updateState(tabId, TabTranslationState.Error(err.message ?: "Model download failed"))
            }
        }
    }

    private fun updateState(tabId: String, state: TabTranslationState) {
        _tabStates.value = _tabStates.value + (tabId to state)
    }
}
