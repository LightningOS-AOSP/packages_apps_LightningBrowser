package com.lightning.browser.translate

import android.content.Context
import com.lightning.browser.BackgroundDownloadService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

sealed class DownloadProgress {
    data object Idle : DownloadProgress()
    data class Downloading(
        val pair: String,
        val progress: Float,
        val label: String,
    ) : DownloadProgress()
    data object Ready : DownloadProgress()
    data class Error(val message: String) : DownloadProgress()
}

data class LanguageInfo(
    val code: String,
    val displayName: String,
)

private data class RemoteModelFile(
    val fileType: String,
    val name: String,
    val location: String,
    val size: Long,
    val hash: String,
)

object ModelRepository {

    private const val RECORDS_URL =
        "https://firefox.settings.services.mozilla.com/v1/buckets/main/collections/translations-models/records"
    private const val ATTACHMENTS_CDN = "https://firefox-settings-attachments.cdn.mozilla.net"
    private const val MODEL_ORIGIN = "https://appassets.androidplatform.net/models"

    val supportedLanguages = listOf(
        LanguageInfo("en", "English"),
        LanguageInfo("es", "Spanish"),
        LanguageInfo("fr", "French"),
        LanguageInfo("de", "German"),
        LanguageInfo("pt", "Portuguese"),
        LanguageInfo("it", "Italian"),
        LanguageInfo("nl", "Dutch"),
        LanguageInfo("ru", "Russian"),
        LanguageInfo("uk", "Ukrainian"),
        LanguageInfo("pl", "Polish"),
        LanguageInfo("tr", "Turkish"),
        LanguageInfo("hi", "Hindi"),
        LanguageInfo("ta", "Tamil"),
        LanguageInfo("te", "Telugu"),
        LanguageInfo("kn", "Kannada"),
        LanguageInfo("ml", "Malayalam"),
        LanguageInfo("bn", "Bengali"),
        LanguageInfo("gu", "Gujarati"),
        LanguageInfo("fa", "Persian"),
        LanguageInfo("he", "Hebrew"),
        LanguageInfo("vi", "Vietnamese"),
        LanguageInfo("id", "Indonesian"),
        LanguageInfo("ms", "Malay"),
        LanguageInfo("cs", "Czech"),
        LanguageInfo("da", "Danish"),
        LanguageInfo("fi", "Finnish"),
        LanguageInfo("sv", "Swedish"),
        LanguageInfo("el", "Greek"),
        LanguageInfo("hu", "Hungarian"),
        LanguageInfo("ro", "Romanian"),
        LanguageInfo("bg", "Bulgarian"),
        LanguageInfo("hr", "Croatian"),
        LanguageInfo("sk", "Slovak"),
        LanguageInfo("sl", "Slovenian"),
        LanguageInfo("lt", "Lithuanian"),
        LanguageInfo("lv", "Latvian"),
        LanguageInfo("et", "Estonian"),
        LanguageInfo("ca", "Catalan"),
        LanguageInfo("sq", "Albanian"),
        LanguageInfo("az", "Azerbaijani"),
        LanguageInfo("be", "Belarusian"),
        LanguageInfo("bs", "Bosnian"),
    )

    private val availablePairs = setOf(
        "azen", "been", "bgen", "bnen", "bsen", "caen", "csen", "daen", "deen", "elen",
        "enaz", "enbe", "enbg", "enbn", "enca", "encs", "enda", "ende", "enel", "enes",
        "enet", "enfa", "enfi", "enfr", "engu", "enhe", "enhi", "enhr", "enhu", "enid",
        "enit", "enkn", "enlt", "enlv", "enml", "enms", "ennl", "enpl", "enpt", "enro",
        "enru", "ensk", "ensl", "ensq", "ensv", "enta", "ente", "entr", "enuk", "esen",
        "eten", "faen", "fien", "fren", "guen", "heen", "hien", "hren", "huen", "iden",
        "isen", "iten", "knen", "lten", "lven", "mlen", "msen", "mten", "nben", "nlen",
        "nnen", "plen", "pten", "roen", "ruen", "sken", "slen", "sqen", "sren", "sven",
        "taen", "teen", "tren", "uken", "vien",
    )

    private val _downloadProgress = MutableStateFlow<DownloadProgress>(DownloadProgress.Idle)
    val downloadProgress: StateFlow<DownloadProgress> = _downloadProgress.asStateFlow()
    private val _activeDownloadLang = MutableStateFlow<String?>(null)
    val activeDownloadLang: StateFlow<String?> = _activeDownloadLang.asStateFlow()
    private val _downloadingAll = MutableStateFlow(false)
    val downloadingAll: StateFlow<Boolean> = _downloadingAll.asStateFlow()
    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val verifiedPairs = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    var registryStamp: String = "0"
        private set

    fun modelRootDir(context: Context): File =
        File(context.filesDir, "translation_models").apply { mkdirs() }

    fun canTranslate(from: String, to: String): Boolean {
        if (from == to) return false
        val direct = "$from$to"
        if (direct in availablePairs) return true
        return from != "en" && to != "en" && "${from}en" in availablePairs && "en$to" in availablePairs
    }

    fun requiredPairs(from: String, to: String): List<String> {
        val direct = "$from$to"
        if (direct in availablePairs) return listOf(direct)
        val p1 = "${from}en"
        val p2 = "en$to"
        return if (p1 in availablePairs && p2 in availablePairs) listOf(p1, p2) else emptyList()
    }

    fun isPairDownloaded(context: Context, pair: String): Boolean {
        if (pair in verifiedPairs) return true
        val dir = File(modelRootDir(context), pair)
        if (!dir.exists()) return false
        val files = dir.listFiles()?.map { it.name }.orEmpty()
        val ok = files.any { it.startsWith("model.") } &&
            files.any { it.startsWith("vocab.") || it.startsWith("srcvocab.") } &&
            files.any { it.startsWith("lex.") }
        if (ok) verifiedPairs.add(pair)
        return ok
    }

    fun pairsForLanguage(lang: String): List<String> =
        listOfNotNull(
            "${lang}en".takeIf { it in availablePairs },
            "en${lang}".takeIf { it in availablePairs },
        )

    fun isLanguageDownloaded(context: Context, lang: String): Boolean {
        val pairs = pairsForLanguage(lang)
        if (pairs.isEmpty()) return false
        return pairs.all { isPairDownloaded(context, it) }
    }

    fun getLanguageStorageSize(context: Context, lang: String): Long {
        val root = modelRootDir(context)
        return pairsForLanguage(lang).sumOf { pair ->
            val dir = File(root, pair)
            if (dir.exists()) dir.listFiles()?.sumOf { it.length() } ?: 0L else 0L
        }
    }

    fun getTotalStorageSize(context: Context): Long {
        val root = modelRootDir(context)
        return if (root.exists()) {
            root.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        } else {
            0L
        }
    }

    fun deleteLanguage(context: Context, lang: String) {
        val root = modelRootDir(context)
        pairsForLanguage(lang).forEach { pair ->
            verifiedPairs.remove(pair)
            File(root, pair).deleteRecursively()
        }
        writeRegistryJson(context)
    }

    fun deleteAllLanguages(context: Context) {
        verifiedPairs.clear()
        val root = modelRootDir(context)
        root.listFiles()?.forEach { file ->
            if (file.isDirectory) file.deleteRecursively()
            else if (file.name != "registry.json") file.delete()
        }
        writeRegistryJson(context)
    }

    fun startDownloadLanguage(context: Context, lang: String) {
        if (_activeDownloadLang.value != null || _downloadingAll.value) return
        val appContext = context.applicationContext
        _activeDownloadLang.value = lang
        downloadScope.launch {
            try {
                downloadLanguage(appContext, lang)
            } finally {
                _activeDownloadLang.value = null
            }
        }
    }

    fun startDownloadAll(context: Context, langs: List<String>) {
        if (_activeDownloadLang.value != null || _downloadingAll.value) return
        val appContext = context.applicationContext
        _downloadingAll.value = true
        downloadScope.launch {
            try {
                downloadAllLanguages(appContext, langs)
            } finally {
                _downloadingAll.value = false
            }
        }
    }

    suspend fun downloadLanguage(context: Context, lang: String): Result<Unit> {
        val pairs = pairsForLanguage(lang)
        if (pairs.isEmpty()) {
            val msg = "No offline models available for ${displayName(lang)}"
            _downloadProgress.value = DownloadProgress.Error(msg)
            return Result.failure(IllegalArgumentException(msg))
        }
        return withContext(Dispatchers.IO) {
            downloadPairs(context, pairs)
        }
    }

    suspend fun downloadAllLanguages(context: Context, langs: List<String>): Result<Unit> {
        val pairs = langs.flatMap { pairsForLanguage(it) }.distinct()
        if (pairs.isEmpty()) {
            _downloadProgress.value = DownloadProgress.Ready
            return Result.success(Unit)
        }
        return withContext(Dispatchers.IO) {
            downloadPairs(context, pairs)
        }
    }

    suspend fun estimateMissingDownloadBytes(context: Context, langs: List<String>): Long =
        withContext(Dispatchers.IO) {
            val missing = langs.flatMap { pairsForLanguage(it) }
                .distinct()
                .filter { !isPairDownloaded(context, it) }
                .toSet()
            if (missing.isEmpty()) return@withContext 0L
            val exact = runCatching {
                val conn = (URL(RECORDS_URL).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 15_000
                }
                val body = try {
                    if (conn.responseCode !in 200..299) return@runCatching -1L
                    conn.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    conn.disconnect()
                }
                val data = JSONObject(body).optJSONArray("data") ?: return@runCatching -1L
                val seen = HashSet<String>()
                var sum = 0L
                for (i in 0 until data.length()) {
                    val item = data.optJSONObject(i) ?: continue
                    val pair = item.optString("fromLang") + item.optString("toLang")
                    if (pair !in missing) continue
                    val fileType = item.optString("fileType")
                    if (fileType !in setOf("model", "vocab", "srcvocab", "trgvocab", "lex")) continue
                    if (!seen.add("$pair:$fileType")) continue
                    val att = item.optJSONObject("attachment") ?: continue
                    sum += att.optLong("size", 0L)
                }
                sum.takeIf { it > 0L } ?: -1L
            }.getOrDefault(-1L)
            if (exact > 0L) exact else missing.size * 20L * 1024L * 1024L
        }

    suspend fun ensureModels(context: Context, from: String, to: String): Result<Unit> {
        val pairs = requiredPairs(from, to)
        if (pairs.isEmpty()) {
            val msg = "Unsupported language pair: $from to $to"
            _downloadProgress.value = DownloadProgress.Error(msg)
            return Result.failure(IllegalArgumentException(msg))
        }
        if (pairs.all { it in verifiedPairs }) {
            return Result.success(Unit)
        }
        return withContext(Dispatchers.IO) {
            downloadPairs(context, pairs)
        }
    }

    private fun downloadPairs(context: Context, pairs: List<String>): Result<Unit> {
        val bgKey = "translate_models"
        var bgAcquired = false
        return try {
            val missing = pairs.filter { !isPairDownloaded(context, it) }
            if (missing.isNotEmpty()) {
                val firstPair = missing.first()
                val firstLabel = "${displayName(firstPair.substring(0, 2))} \u2192 ${displayName(firstPair.substring(2, 4))}"
                val bgTitle = if (missing.size > 2) "Offline translation models" else "Offline model ($firstLabel)"
                BackgroundDownloadService.acquire(context, bgKey, bgTitle)
                bgAcquired = true
                _downloadProgress.value = DownloadProgress.Downloading(
                    pair = firstPair,
                    progress = 0f,
                    label = firstLabel,
                )

                val pairFiles = missing.map { pair ->
                    val pFrom = pair.substring(0, 2)
                    val pTo = pair.substring(2, 4)
                    val label = "${displayName(pFrom)} \u2192 ${displayName(pTo)}"
                    val remoteFiles = fetchRemoteModelFiles(pFrom, pTo)
                    if (remoteFiles.isEmpty()) {
                        throw IllegalStateException("No model files found for $label")
                    }
                    Triple(pair, label, remoteFiles)
                }

                val totalBytes = pairFiles
                    .sumOf { (_, _, files) -> files.sumOf { it.size.coerceAtLeast(1L) } }
                    .coerceAtLeast(1L)
                var completedBytes = 0L

                for ((pair, label, remoteFiles) in pairFiles) {
                    val pairDir = File(modelRootDir(context), pair).apply { mkdirs() }
                    for (rf in remoteFiles) {
                        val fileExpected = rf.size.coerceAtLeast(1L)
                        downloadFile(
                            url = "$ATTACHMENTS_CDN/${rf.location}",
                            target = File(pairDir, rf.name),
                            expectedSize = fileExpected,
                            onChunk = { fileFrac ->
                                val downloaded = completedBytes + (fileFrac * fileExpected).toLong()
                                val p = (downloaded.toFloat() / totalBytes).coerceIn(0f, 0.99f)
                                _downloadProgress.value = DownloadProgress.Downloading(
                                    pair = pair,
                                    progress = p,
                                    label = label,
                                )
                                BackgroundDownloadService.updateProgress(context, bgKey, bgTitle, (p * 100).toInt())
                            },
                        )
                        completedBytes += fileExpected
                        val p = (completedBytes.toFloat() / totalBytes).coerceIn(0f, 0.99f)
                        _downloadProgress.value = DownloadProgress.Downloading(
                            pair = pair,
                            progress = p,
                            label = label,
                        )
                        BackgroundDownloadService.updateProgress(context, bgKey, bgTitle, (p * 100).toInt())
                    }
                }
            }
            if (missing.isNotEmpty() || !File(modelRootDir(context), "registry.json").exists()) {
                writeRegistryJson(context)
            }
            if (missing.isNotEmpty()) {
                val bgTitle = if (missing.size > 2) {
                    "Offline translation models"
                } else {
                    val firstPair = missing.first()
                    val firstLabel = "${displayName(firstPair.substring(0, 2))} \u2192 ${displayName(firstPair.substring(2, 4))}"
                    "Offline model ($firstLabel)"
                }
                BackgroundDownloadService.showCompleted(context, bgKey, bgTitle)
            }
            _downloadProgress.value = DownloadProgress.Ready
            Result.success(Unit)
        } catch (t: Throwable) {
            val msg = t.message ?: "Model download failed"
            _downloadProgress.value = DownloadProgress.Error(msg)
            Result.failure(t)
        } finally {
            if (bgAcquired) BackgroundDownloadService.release(context, bgKey)
        }
    }

    fun displayName(code: String): String =
        supportedLanguages.firstOrNull { it.code == code }?.displayName ?: code.uppercase()

    private fun fetchRemoteModelFiles(from: String, to: String): List<RemoteModelFile> {
        val url = "$RECORDS_URL?fromLang=$from&toLang=$to"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 15_000
        }
        val body = try {
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code fetching model metadata")
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
        val data = JSONObject(body).optJSONArray("data") ?: JSONArray()
        val byType = linkedMapOf<String, RemoteModelFile>()
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            val fileType = item.optString("fileType")
            if (fileType !in setOf("model", "vocab", "srcvocab", "trgvocab", "lex")) continue
            val att = item.optJSONObject("attachment") ?: continue
            val location = att.optString("location")
            val name = item.optString("name").ifBlank { att.optString("filename") }
            if (location.isBlank() || name.isBlank()) continue
            byType.putIfAbsent(
                fileType,
                RemoteModelFile(
                    fileType = fileType,
                    name = name,
                    location = location,
                    size = att.optLong("size", 0L),
                    hash = att.optString("hash"),
                ),
            )
        }
        return byType.values.toList()
    }

    private fun downloadFile(
        url: String,
        target: File,
        expectedSize: Long,
        onChunk: (Float) -> Unit,
    ) {
        val tempFile = File(target.parentFile, "${target.name}.tmp")
        if (tempFile.exists()) tempFile.delete()

        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 45_000
            instanceFollowRedirects = true
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code downloading ${target.name}")
            }
            val totalBytes = conn.contentLengthLong.takeIf { it > 0 } ?: expectedSize
            var readBytes = 0L
            conn.inputStream.use { input ->
                FileOutputStream(tempFile).use { out ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        readBytes += n
                        onChunk((readBytes.toFloat() / totalBytes).coerceIn(0f, 0.98f))
                    }
                }
            }
            if (!tempFile.renameTo(target)) {
                tempFile.copyTo(target, overwrite = true)
                tempFile.delete()
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun writeRegistryJson(context: Context) {
        val rootDir = modelRootDir(context)
        val registry = JSONObject()
        availablePairs.forEach { pair ->
            val pairDir = File(rootDir, pair)
            val files = pairDir.listFiles().orEmpty()
            val modelFile = files.firstOrNull { it.name.startsWith("model.") }
            val vocabFile = files.firstOrNull { it.name.startsWith("vocab.") }
            val srcVocabFile = files.firstOrNull { it.name.startsWith("srcvocab.") }
            val trgVocabFile = files.firstOrNull { it.name.startsWith("trgvocab.") }
            val lexFile = files.firstOrNull { it.name.startsWith("lex.") }
            if (modelFile != null && lexFile != null && (vocabFile != null || (srcVocabFile != null && trgVocabFile != null))) {
                val entry = JSONObject()
                    .put("model", fileMeta("$MODEL_ORIGIN/$pair/${modelFile.name}", modelFile))
                    .put("lex", fileMeta("$MODEL_ORIGIN/$pair/${lexFile.name}", lexFile))
                if (vocabFile != null) {
                    entry.put("vocab", fileMeta("$MODEL_ORIGIN/$pair/${vocabFile.name}", vocabFile))
                } else if (srcVocabFile != null && trgVocabFile != null) {
                    entry.put("srcvocab", fileMeta("$MODEL_ORIGIN/$pair/${srcVocabFile.name}", srcVocabFile))
                    entry.put("trgvocab", fileMeta("$MODEL_ORIGIN/$pair/${trgVocabFile.name}", trgVocabFile))
                }
                registry.put(pair, entry)
            }
        }
        File(rootDir, "registry.json").writeText(registry.toString())
        registryStamp = System.currentTimeMillis().toString()
    }

    private fun fileMeta(url: String, file: File): JSONObject =
        JSONObject()
            .put("name", url)
            .put("size", file.length())
            .put("expectedSha256Hash", sha256(file))

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}

object LanguageDetector {

    private val latinStopwords = mapOf(
        "en" to setOf("the", "and", "is", "in", "to", "of", "that", "it", "with", "as", "for", "was", "on", "are", "by", "this", "have", "from", "at", "which", "be", "has", "not", "an", "they", "we"),
        "es" to setOf("el", "la", "de", "en", "que", "los", "del", "las", "por", "con", "para", "una", "un", "es", "se", "no", "al", "como", "más", "mas", "pero", "sus", "sobre", "este", "entre"),
        "fr" to setOf("le", "la", "de", "en", "et", "du", "des", "pour", "avec", "une", "un", "dans", "les", "est", "que", "sur", "pas", "au", "ce", "qui", "par", "ont", "sont", "plus", "ces"),
        "de" to setOf("der", "die", "das", "und", "in", "den", "von", "zu", "dem", "mit", "sich", "des", "auf", "für", "fuer", "ist", "im", "nicht", "ein", "eine", "als", "auch", "es", "an", "zur"),
        "pt" to setOf("de", "em", "para", "com", "um", "uma", "os", "as", "não", "nao", "do", "da", "dos", "das", "que", "por", "como", "mais", "se", "no", "na", "nos", "nas", "pelo", "pela"),
        "it" to setOf("il", "la", "che", "di", "in", "un", "una", "per", "non", "sono", "del", "dei", "con", "nel", "ed", "le", "si", "da", "più", "piu", "ha", "questo", "nella", "degli", "anche"),
        "nl" to setOf("de", "het", "en", "van", "ik", "te", "dat", "die", "in", "een", "hij", "niet", "op", "is", "met", "voor", "zijn", "was", "maar", "om", "ook", "naar", "aan", "over"),
        "pl" to setOf("na", "do", "że", "ze", "to", "się", "sie", "nie", "jak", "ale", "jest", "po", "tak", "za", "co", "od", "dla", "przez", "oraz", "przy", "tym", "czy", "tylko", "jego"),
        "tr" to setOf("ve", "bir", "bu", "da", "de", "için", "icin", "ile", "ne", "çok", "cok", "daha", "gibi", "ama", "kadar", "ancak", "yok", "ben", "her", "olan", "olarak", "sonra", "en"),
        "vi" to setOf("và", "va", "của", "cua", "là", "la", "có", "co", "trong", "để", "de", "một", "mot", "các", "cac", "cho", "được", "duoc", "những", "nhung", "người", "nguoi", "với", "voi", "không", "khong"),
        "id" to setOf("dan", "di", "yang", "untuk", "ini", "dari", "dalam", "tidak", "dengan", "ke", "pada", "adalah", "itu", "ada", "mereka", "akan", "kita", "bisa", "juga", "oleh", "telah"),
        "ro" to setOf("de", "și", "si", "în", "in", "la", "cu", "pe", "din", "un", "să", "sa", "nu", "este", "care", "ca", "mai", "pentru", "prin", "fost", "acest", "sunt", "au"),
        "cs" to setOf("se", "na", "že", "ze", "do", "to", "je", "ve", "jak", "pro", "ale", "si", "za", "po", "jsem", "jsou", "nebo", "byl", "od", "když", "kdyz", "tak", "být"),
        "da" to setOf("og", "at", "en", "til", "er", "af", "på", "pa", "for", "med", "den", "der", "så", "sa", "som", "de", "ikke", "et", "om", "men", "var", "fra", "sig"),
        "fi" to setOf("ja", "on", "ei", "se", "että", "etta", "kuin", "hän", "han", "mutta", "niin", "kun", "oli", "myös", "myos", "jos", "vain", "tai", "ovat", "joka", "he", "sen", "kanssa"),
        "sv" to setOf("och", "att", "det", "som", "en", "på", "pa", "är", "ar", "av", "för", "for", "med", "till", "den", "har", "de", "inte", "om", "ett", "men", "var", "från", "fran", "sig"),
        "hu" to setOf("az", "és", "es", "hogy", "nem", "egy", "van", "meg", "is", "mint", "volt", "kell", "el", "ha", "már", "mar", "csak", "mert", "vagy", "ki", "úgy", "ugy", "lesz"),
        "ca" to setOf("de", "la", "el", "en", "que", "per", "del", "les", "un", "una", "dels", "es", "no", "amb", "com", "més", "mes", "al", "pel", "als", "però", "pero", "fins"),
        "hr" to setOf("na", "da", "se", "za", "su", "od", "pa", "iz", "kako", "što", "sto", "ali", "ne", "kao", "sve", "do", "po", "bilo", "samo", "može", "moze", "ovo", "kod"),
        "sk" to setOf("sa", "na", "že", "ze", "do", "to", "je", "vo", "ako", "pre", "ale", "si", "za", "po", "sú", "su", "bol", "len", "keď", "ked", "ako", "už", "uz", "pri"),
        "sl" to setOf("in", "da", "pa", "se", "na", "ki", "je", "za", "so", "po", "kot", "iz", "do", "od", "ne", "bi", "ter", "tudi", "lahko", "bo", "pri", "kot"),
        "lt" to setOf("ir", "tai", "kad", "su", "iš", "is", "į", "i", "kaip", "dėl", "del", "ne", "apie", "jis", "ji", "nuo", "tai", "kur", "ar", "po"),
        "lv" to setOf("un", "ir", "ar", "par", "ka", "no", "uz", "kā", "ka", "lai", "vai", "arī", "ari", "to", "pie", "tas", "tā", "ta", "bija"),
        "et" to setOf("ja", "on", "ei", "et", "see", "ka", "kui", "mis", "ta", "aga", "oma", "nii", "siis", "nagu", "või", "voi", "kes", "juba", "ära", "ara"),
        "sq" to setOf("dhe", "të", "te", "në", "ne", "një", "nje", "me", "për", "per", "se", "ka", "nga", "më", "me", "jo", "si", "ky", "kjo", "ai", "ajo"),
    )

    fun detect(docLang: String, sample: String): String {
        val normalizedDoc = docLang.trim().lowercase()
            .substringBefore('-')
            .substringBefore('_')

        // 1. Script-based detection (require significant share of page letters so single foreign words/links don't false-trigger)
        // If the page declares a Latin-script language (en, fr, de, etc.), skip non-Latin script detection
        // entirely — snippets of Tamil/Hindi in footers/nav on English pages must NOT trigger detection.
        val declaredLatin = normalizedDoc in setOf(
            "en", "fr", "de", "es", "it", "pt", "nl", "sv", "da", "no", "fi", "pl", "cs",
            "sk", "hu", "ro", "hr", "sl", "lt", "lv", "et", "sq", "ca", "af", "id", "ms",
        )

        var totalLetters = 0
        var cyrillic = 0
        var devanagari = 0
        var tamil = 0
        var telugu = 0
        var kannada = 0
        var malayalam = 0
        var bengali = 0
        var gujarati = 0
        var arabic = 0
        var hebrew = 0
        var greek = 0

        if (!declaredLatin) {
            for (ch in sample) {
                if (ch.isLetter()) totalLetters++
                when (ch.code) {
                    in 0x0400..0x04FF -> cyrillic++
                    in 0x0900..0x097F -> devanagari++
                    in 0x0B80..0x0BFF -> tamil++
                    in 0x0C00..0x0C7F -> telugu++
                    in 0x0C80..0x0CFF -> kannada++
                    in 0x0D00..0x0D7F -> malayalam++
                    in 0x0980..0x09FF -> bengali++
                    in 0x0A80..0x0AFF -> gujarati++
                    in 0x0600..0x06FF -> arabic++
                    in 0x0590..0x05FF -> hebrew++
                    in 0x0370..0x03FF -> greek++
                }
            }
        } else {
            // Still count total letters for Latin stopword analysis below
            for (ch in sample) { if (ch.isLetter()) totalLetters++ }
        }

        // For pages without a declared Latin language, require ≥40 script chars AND ≥30% of letters
        fun isDominantScript(count: Int): Boolean =
            count >= 40 && totalLetters > 0 && (count * 100 >= totalLetters * 30)

        if (isDominantScript(cyrillic)) {
            if (sample.contains('і') || sample.contains('ї') || sample.contains('є') || sample.contains('ґ')) return "uk"
            if (sample.contains('ў')) return "be"
            if (sample.contains(" на ") || sample.contains(" за ") || sample.contains(" от ") || sample.contains(" да ")) return "bg"
            return "ru"
        }
        if (isDominantScript(devanagari)) return "hi"
        if (isDominantScript(tamil)) return "ta"
        if (isDominantScript(telugu)) return "te"
        if (isDominantScript(kannada)) return "kn"
        if (isDominantScript(malayalam)) return "ml"
        if (isDominantScript(bengali)) return "bn"
        if (isDominantScript(gujarati)) return "gu"
        if (isDominantScript(arabic)) return "fa"
        if (isDominantScript(hebrew)) return "he"
        if (isDominantScript(greek)) return "el"

        // 2. Tokenize words for Latin stopword analysis
        val words = sample.lowercase().split(Regex("[^\\p{L}]+")).filter { it.length >= 2 }
        if (words.size >= 12) {
            val enStopwords = latinStopwords["en"].orEmpty()
            val enScore = words.count { it in enStopwords }

            var bestLang = ""
            var bestScore = 0
            for ((lang, stopSet) in latinStopwords) {
                if (lang == "en") continue
                val score = words.count { it in stopSet }
                if (score > bestScore) {
                    bestScore = score
                    bestLang = lang
                }
            }

            // Strong non-English match - takes priority even if template declared <html lang="en">
            val minNonEnScore = if (normalizedDoc == "en") 6 else 4
            val minRatio = if (normalizedDoc == "en") 2.0 else 1.5
            if (bestScore >= minNonEnScore && bestScore > enScore * minRatio) {
                return bestLang
            }
            // Definite English match
            if (enScore >= 3 && enScore >= (bestScore * 1.5)) {
                return "en"
            }
        }

        // 3. Fallback to document declaration if valid
        if (normalizedDoc.length == 2 && normalizedDoc != "un" && normalizedDoc != "zz") {
            if (ModelRepository.supportedLanguages.any { it.code == normalizedDoc }) {
                return normalizedDoc
            }
        }

        return "en"
    }
}
