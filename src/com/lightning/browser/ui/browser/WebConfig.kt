/*
 * Copyright (C) 2026 The LightningOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.lightning.browser.ui.browser

import android.graphics.Bitmap
import android.net.Uri
import androidx.webkit.ScriptHandler
import com.lightning.browser.ui.BrowserStore
import com.lightning.browser.ui.tabs.BrowserTab
import java.io.File

class WebConfig(
    var tab: BrowserTab,
    var adBlocking: Boolean,
    var dnsEndpoint: String?,
    var bypassTrusted: Boolean,
) {
    var userAgent: String? = null
    var defaultUserAgent: String? = null
    var desktopMode: Boolean = tab.desktopMode
    var isActive: Boolean = true
    var readingTimeEnabled: Boolean = false
    var isCapturingScreenshot: Boolean = false
    var scrollingScreenshotEnabled: Boolean = true
    var screenshotTrigger: BrowserStore.ScreenshotTrigger = BrowserStore.ScreenshotTrigger.THREE_FINGER_DOWN
    var onScrollingScreenshot: () -> Unit = {}
    var fullscreen: FullscreenVideo? = null
    var youtubeAdScript: ScriptHandler? = null
    var onProgress: (Int) -> Unit = {}
    var onNavChange: (Boolean, Boolean) -> Unit = { _, _ -> }
    var onScrolled: (Int, Int) -> Unit = { _, _ -> }
    var onUrlChange: (String) -> Unit = {}
    var onDuplicateCheckCandidate: (String) -> Unit = {}
    var onPageMeta: (String, String, String) -> Unit = { _, _, _ -> }
    var onReadingTime: (ReadingTime?) -> Unit = {}
    var onDownload: (String, String?, String?, String?) -> Unit = { _, _, _, _ -> }
    var onDownloadStart: (String) -> Unit = {}
    var onDownloadComplete: (String) -> Unit = {}
    var onDuplicateBlob: (String, String, String, File) -> Unit = { _, _, _, _ -> }
    var onBlobDataConfirm: (String, String, String) -> Unit = { _, _, _ -> }
    var onBlocked: () -> Unit = {}
    var onDnsResolved: () -> Unit = {}
    var onHttpError: (url: String, statusCode: Int) -> Unit = { _, _ -> }
    var onPrintRequest: () -> Unit = {}
    var onRequestSiteNotification: (String, android.webkit.WebView) -> Unit = { _, _ -> }
    var onMailtoPrompt: (Uri) -> Unit = {}
    var onOpenMedia: (url: String, title: String) -> Unit = { _, _ -> }
    var onVideoStateChanged: (playing: Boolean, width: Int, height: Int) -> Unit = { _, _, _ -> }
    var onWebViewTouch: () -> Unit = {}
    var onWebViewSwipe: () -> Unit = {}
    var onFavicon: (Bitmap?) -> Unit = {}
    var lastUserTouchAt: Long = 0L
    var suppressScrollHideUntil: Long = 0L
}
