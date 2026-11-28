package com.lightning.browser.privacy

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebStorage
import com.lightning.browser.data.ProtectedDomainDatabase
import java.util.concurrent.atomic.AtomicInteger

object PurgeManager {

    /**
     * Reads active cookies and preserves WebStorage for all protected domains,
     * clears cookies and WebStorage for unprotected sites, and writes back the protected
     * cookies with compliant RFC attributes (Secure, Domain, Path) so user sessions and
     * Google logins remain fully intact.
     */
    fun purgeData(
        context: Context,
        additionalUrls: Collection<String> = emptyList(),
        onComplete: (preservedCount: Int) -> Unit = {},
    ) {
        val db = ProtectedDomainDatabase.getInstance(context)
        val rawProtectedDomains = db.getAll().map { it.domain }.toSet()

        // Link connected identity ecosystems: google.com <-> youtube.com
        val protectedDomains = mutableSetOf<String>().apply {
            addAll(rawProtectedDomains)
            if (rawProtectedDomains.any { it == "google.com" || it.endsWith(".google.com") }) {
                add("google.com")
                add("youtube.com")
            }
            if (rawProtectedDomains.any { it == "youtube.com" || it.endsWith(".youtube.com") }) {
                add("google.com")
                add("youtube.com")
            }
        }

        val cookieManager = CookieManager.getInstance()

        // 1. Gather all URLs to inspect for protected cookies
        val targetUrls = mutableSetOf<String>()
        for (domain in protectedDomains) {
            targetUrls.add("https://$domain")
            targetUrls.add("https://www.$domain")
            targetUrls.add("https://accounts.$domain")
            targetUrls.add("https://myaccount.$domain")
            targetUrls.add("https://m.$domain")
            targetUrls.add("https://mobile.$domain")
            targetUrls.add("https://apis.$domain")
            targetUrls.add("https://mail.$domain")
            targetUrls.add("http://$domain")
            targetUrls.add("http://www.$domain")
        }

        // Add any active tab URLs that belong to protected domains
        for (rawUrl in additionalUrls) {
            val host = runCatching { Uri.parse(rawUrl).host }.getOrNull()?.lowercase().orEmpty()
            if (host.isNotEmpty() && protectedDomains.any { host == it || host.endsWith(".$it") }) {
                targetUrls.add(rawUrl)
            }
        }

        // 2. Read active cookies for all target URLs
        data class CookieEntry(val url: String, val hostDomain: String, val raw: String)
        val collectedCookies = mutableListOf<CookieEntry>()

        for (url in targetUrls) {
            val host = runCatching { Uri.parse(url).host }.getOrNull()
                ?.removePrefix("www.")
                ?.lowercase()
                .orEmpty()
            if (host.isEmpty()) continue

            val cookieHeader = runCatching { cookieManager.getCookie(url) }.getOrNull()
            if (!cookieHeader.isNullOrBlank()) {
                val parts = cookieHeader.split(';')
                for (part in parts) {
                    val trimmed = part.trim()
                    if (trimmed.isNotEmpty()) {
                        collectedCookies.add(CookieEntry(url = url, hostDomain = host, raw = trimmed))
                    }
                }
            }
        }

        // 3. Clear WebStorage ONLY for unprotected origins
        runCatching {
            val webStorage = WebStorage.getInstance()
            webStorage.getOrigins { origins ->
                if (origins != null) {
                    for (origin in origins.keys) {
                        val originStr = origin.toString()
                        val host = runCatching { Uri.parse(originStr).host }
                            .getOrNull()
                            ?.removePrefix("www.")
                            ?.lowercase()
                            .orEmpty()
                        val isProtected = protectedDomains.any { prot ->
                            host == prot || host.endsWith(".$prot")
                        }
                        if (!isProtected) {
                            webStorage.deleteOrigin(originStr)
                        }
                    }
                }
            }
        }

        // 4. Clear all cookies and restore protected ones
        runCatching {
            cookieManager.removeAllCookies {
                // Prepare all cookie write operations
                data class CookieWrite(val targetUrl: String, val value: String)
                val writes = mutableListOf<CookieWrite>()

                for (entry in collectedCookies) {
                    val cookie = entry.raw
                    val name = cookie.substringBefore('=').trim()

                    val rootDomain = protectedDomains.firstOrNull {
                        entry.hostDomain == it || entry.hostDomain.endsWith(".$it")
                    } ?: entry.hostDomain

                    if (name.startsWith("__Host-", ignoreCase = true)) {
                        // __Host- MUST have Path=/, MUST be Secure, and MUST NOT have Domain
                        writes.add(CookieWrite(entry.url, "$cookie; Path=/; Secure"))
                    } else if (name.startsWith("__Secure-", ignoreCase = true)) {
                        // __Secure- MUST have Secure attribute
                        writes.add(CookieWrite(entry.url, "$cookie; Domain=.$rootDomain; Path=/; Secure"))
                        writes.add(CookieWrite("https://$rootDomain", "$cookie; Domain=.$rootDomain; Path=/; Secure"))
                        writes.add(CookieWrite("https://www.$rootDomain", "$cookie; Domain=.$rootDomain; Path=/; Secure"))
                    } else {
                        // Standard cookies: write domain-wide so all subdomains share them
                        writes.add(CookieWrite(entry.url, "$cookie; Domain=.$rootDomain; Path=/; Secure"))
                        writes.add(CookieWrite("https://$rootDomain", "$cookie; Domain=.$rootDomain; Path=/; Secure"))
                        writes.add(CookieWrite("https://www.$rootDomain", "$cookie; Domain=.$rootDomain; Path=/; Secure"))
                        writes.add(CookieWrite(entry.url, "$cookie; Domain=.$rootDomain; Path=/"))
                        writes.add(CookieWrite("https://$rootDomain", "$cookie; Domain=.$rootDomain; Path=/"))
                        writes.add(CookieWrite("https://www.$rootDomain", "$cookie; Domain=.$rootDomain; Path=/"))
                    }
                }

                if (writes.isEmpty()) {
                    cookieManager.flush()
                    onComplete(protectedDomains.size)
                    return@removeAllCookies
                }

                val remaining = AtomicInteger(writes.size)
                for (write in writes) {
                    cookieManager.setCookie(write.targetUrl, write.value) {
                        if (remaining.decrementAndGet() == 0) {
                            cookieManager.flush()
                            // Small delay to ensure Chromium cookie store commits to disk before WebView reloads
                            Handler(Looper.getMainLooper()).postDelayed({
                                onComplete(protectedDomains.size)
                            }, 250L)
                        }
                    }
                }
            }
        }
    }
}
