package com.lightning.browser.translate

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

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
        val dir = File(modelRootDir(context), pair)
        if (!dir.exists()) return false
        val files = dir.listFiles()?.map { it.name }.orEmpty()
        return files.any { it.startsWith("model.") } &&
            files.any { it.startsWith("vocab.") || it.startsWith("srcvocab.") } &&
            files.any { it.startsWith("lex.") }
    }

    suspend fun ensureModels(context: Context, from: String, to: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val pairs = requiredPairs(from, to)
            if (pairs.isEmpty()) {
                val msg = "Unsupported language pair: $from to $to"
                _downloadProgress.value = DownloadProgress.Error(msg)
                return@withContext Result.failure(IllegalArgumentException(msg))
            }

            try {
                val missing = pairs.filter { !isPairDownloaded(context, it) }
                if (missing.isNotEmpty()) {
                    for ((pairIdx, pair) in missing.withIndex()) {
                        val pFrom = pair.substring(0, 2)
                        val pTo = pair.substring(2, 4)
                        val label = "${displayName(pFrom)} \u2192 ${displayName(pTo)}"
                        val remoteFiles = fetchRemoteModelFiles(pFrom, pTo)
                        if (remoteFiles.isEmpty()) {
                            throw IllegalStateException("No model files found for $label")
                        }
                        val pairDir = File(modelRootDir(context), pair).apply { mkdirs() }
                        val totalFiles = remoteFiles.size
                        remoteFiles.forEachIndexed { fileIdx, rf ->
                            val baseProgress = (pairIdx.toFloat() + fileIdx.toFloat() / totalFiles) / missing.size
                            _downloadProgress.value = DownloadProgress.Downloading(
                                pair = pair,
                                progress = baseProgress,
                                label = label,
                            )
                            downloadFile(
                                url = "$ATTACHMENTS_CDN/${rf.location}",
                                target = File(pairDir, rf.name),
                                expectedSize = rf.size.coerceAtLeast(1L),
                                onChunk = { fileFrac ->
                                    val p = (pairIdx + (fileIdx + fileFrac) / totalFiles) / missing.size
                                    _downloadProgress.value = DownloadProgress.Downloading(
                                        pair = pair,
                                        progress = p.coerceIn(0f, 0.99f),
                                        label = label,
                                    )
                                },
                            )
                        }
                    }
                }
                writeRegistryJson(context)
                _downloadProgress.value = DownloadProgress.Ready
                Result.success(Unit)
            } catch (t: Throwable) {
                val msg = t.message ?: "Model download failed"
                _downloadProgress.value = DownloadProgress.Error(msg)
                Result.failure(t)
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

    fun detect(docLang: String, sample: String): String {
        val normalizedDoc = docLang.trim().lowercase()
            .substringBefore('-')
            .substringBefore('_')
        if (normalizedDoc.length == 2 && normalizedDoc != "un" && normalizedDoc != "zz") {
            return normalizedDoc
        }
        if (sample.isBlank()) return "en"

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
        var latin = 0

        for (ch in sample) {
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
                in 0x0041..0x024F -> latin++
            }
        }

        val scriptCounts = listOf(
            "ru" to cyrillic,
            "hi" to devanagari,
            "ta" to tamil,
            "te" to telugu,
            "kn" to kannada,
            "ml" to malayalam,
            "bn" to bengali,
            "gu" to gujarati,
            "fa" to arabic,
            "he" to hebrew,
            "el" to greek,
        )
        val topScript = scriptCounts.maxByOrNull { it.second }
        if (topScript != null && topScript.second > latin && topScript.second >= 6) {
            if (topScript.first == "ru" && (sample.contains('і') || sample.contains('ї') || sample.contains('є'))) {
                return "uk"
            }
            return topScript.first
        }

        val lower = " ${sample.lowercase()} "
        val stopwordHints = listOf(
            "es" to listOf(" el ", " la ", " los ", " las ", " que ", " para ", " con ", " por ", " una ", " del "),
            "fr" to listOf(" le ", " la ", " les ", " des ", " est ", " une ", " dans ", " pour ", " avec ", " sur "),
            "de" to listOf(" der ", " die ", " das ", " und ", " ist ", " ein ", " eine ", " nicht ", " mit ", " für "),
            "pt" to listOf(" não ", " para ", " com ", " uma ", " dos ", " das ", " que ", " por ", " como ", " mais "),
            "it" to listOf(" che ", " per ", " con ", " una ", " sono ", " della ", " delle ", " nel ", " gli ", " più "),
            "nl" to listOf(" het ", " een ", " van ", " voor ", " met ", " dat ", " zijn ", " niet ", " maar ", " naar "),
            "pl" to listOf(" się ", " jest ", " nie ", " dla ", " oraz ", " przez ", " przy ", " tym ", " jak ", " czy "),
            "tr" to listOf(" bir ", " için ", " olan ", " ile ", " değil ", " çok ", " daha ", " gibi ", " ama ", " bu "),
            "vi" to listOf(" của ", " và ", " trong ", " cho ", " không ", " với ", " một ", " những ", " được ", " người "),
            "id" to listOf(" yang ", " dan ", " untuk ", " dengan ", " tidak ", " dari ", " dalam ", " ini ", " itu ", " pada "),
        )
        var bestLang = "en"
        var bestScore = 1
        for ((lang, words) in stopwordHints) {
            val score = words.count { lower.contains(it) }
            if (score > bestScore) {
                bestScore = score
                bestLang = lang
            }
        }
        return bestLang
    }
}
