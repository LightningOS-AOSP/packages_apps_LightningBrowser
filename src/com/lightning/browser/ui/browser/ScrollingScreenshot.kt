package com.lightning.browser.ui.browser

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.Window
import android.webkit.WebView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject

object ScrollingScreenshot {

    private const val MAX_BITMAP_HEIGHT_PX = 32_768
    private const val SCROLL_SETTLE_DELAY_MS = 220L

    private const val JS_SCROLL_METRICS = """
        (function() {
            var doc = document.documentElement;
            var body = document.body;
            var scrollH = Math.max(doc ? doc.scrollHeight : 0, body ? body.scrollHeight : 0);
            var clientH = (doc && doc.clientHeight) ? doc.clientHeight : window.innerHeight;
            var curY = window.scrollY || (doc ? doc.scrollTop : 0) || (body ? body.scrollTop : 0) || 0;
            return JSON.stringify({ scrollH: scrollH, clientH: clientH, curY: curY });
        })();
    """

    private const val JS_HIDE_FIXED = """
        (function() {
            var els = document.querySelectorAll('*');
            for (var i = 0; i < els.length; i++) {
                var style = window.getComputedStyle(els[i]);
                if (style.position === 'fixed' || style.position === 'sticky') {
                    els[i].dataset.lbPrevVis = els[i].style.visibility || '';
                    els[i].style.visibility = 'hidden';
                }
            }
        })();
    """

    private const val JS_RESTORE_FIXED = """
        (function() {
            var els = document.querySelectorAll('[data-lb-prev-vis]');
            for (var i = 0; i < els.length; i++) {
                els[i].style.visibility = els[i].dataset.lbPrevVis;
                delete els[i].dataset.lbPrevVis;
            }
        })();
    """

    private data class ScrollMetrics(val scrollH: Double, val clientH: Double, val curY: Double)

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    private suspend fun queryScrollMetrics(webView: WebView): ScrollMetrics? {
        return suspendCancellableCoroutine { cont ->
            webView.evaluateJavascript(JS_SCROLL_METRICS) { raw ->
                val parsed = runCatching {
                    val cleaned = raw?.trim()?.removeSurrounding("\"")
                        ?.replace("\\\"", "\"")
                        ?.replace("\\\\", "\\")
                        ?: return@runCatching null
                    val obj = JSONObject(cleaned)
                    ScrollMetrics(
                        scrollH = obj.optDouble("scrollH", 0.0),
                        clientH = obj.optDouble("clientH", 0.0),
                        curY = obj.optDouble("curY", 0.0),
                    )
                }.getOrNull()
                if (cont.isActive) cont.resume(parsed)
            }
        }
    }

    private suspend fun awaitNextFrame(webView: WebView) {
        suspendCancellableCoroutine { cont ->
            webView.postInvalidateOnAnimation()
            webView.postOnAnimation {
                if (cont.isActive) cont.resume(Unit)
            }
        }
    }

    private suspend fun captureViewport(
        webView: WebView,
        window: Window?,
        width: Int,
        viewHeight: Int,
    ): Bitmap {
        val frame = Bitmap.createBitmap(width, viewHeight, Bitmap.Config.ARGB_8888)
        if (window != null) {
            val loc = IntArray(2)
            webView.getLocationInWindow(loc)
            val rect = Rect(loc[0], loc[1], loc[0] + width, loc[1] + viewHeight)
            val ok = suspendCancellableCoroutine { cont ->
                runCatching {
                    PixelCopy.request(
                        window,
                        rect,
                        frame,
                        { result ->
                            if (cont.isActive) cont.resume(result == PixelCopy.SUCCESS)
                        },
                        Handler(Looper.getMainLooper()),
                    )
                }.onFailure {
                    if (cont.isActive) cont.resume(false)
                }
            }
            if (ok) return frame
        }
        val frameCanvas = Canvas(frame)
        webView.draw(frameCanvas)
        return frame
    }

    fun capture(
        context: Context,
        webView: WebView,
        scope: CoroutineScope,
        pageTitle: String,
        onComplete: (savedFileName: String?) -> Unit,
    ) {
        val width = webView.width
        val viewHeight = webView.height
        if (width <= 0 || viewHeight <= 0) {
            onComplete(null)
            return
        }

        val window = context.findActivity()?.window ?: webView.context.findActivity()?.window
        val config = webView.tag as? WebConfig

        scope.launch {
            val savedScrollX = webView.scrollX
            val savedScrollY = webView.scrollY
            config?.isCapturingScreenshot = true

            val slices = mutableListOf<Pair<Int, Bitmap>>()
            var capturedHeight = 0
            try {
                val initialMetrics = queryScrollMetrics(webView)
                val cssToPx = if (initialMetrics != null && initialMetrics.clientH > 0.0) {
                    viewHeight.toDouble() / initialMetrics.clientH
                } else {
                    @Suppress("DEPRECATION")
                    webView.scale.toDouble().coerceAtLeast(1.0)
                }
                val totalHeightPx = if (initialMetrics != null && initialMetrics.scrollH > 0.0) {
                    (initialMetrics.scrollH * cssToPx).roundToInt()
                } else {
                    @Suppress("DEPRECATION")
                    (webView.contentHeight * webView.scale).roundToInt()
                }.coerceAtLeast(viewHeight).coerceAtMost(MAX_BITMAP_HEIGHT_PX)

                val maxScrollPx = (totalHeightPx - viewHeight).coerceAtLeast(0)
                var currentY = 0
                var sliceIndex = 0
                var prevActualScrollPx = -1

                while (currentY < totalHeightPx) {
                    val targetScrollPx = currentY.coerceAtMost(maxScrollPx)
                    webView.scrollTo(0, targetScrollPx)

                    if (sliceIndex == 1) {
                        webView.evaluateJavascript(JS_HIDE_FIXED, null)
                    }
                    delay(SCROLL_SETTLE_DELAY_MS)
                    awaitNextFrame(webView)

                    val metrics = queryScrollMetrics(webView)
                    val actualScrollPx = if (metrics != null) {
                        (metrics.curY * cssToPx).roundToInt().coerceIn(0, maxScrollPx)
                    } else {
                        targetScrollPx
                    }

                    if (sliceIndex > 0 && actualScrollPx <= prevActualScrollPx) {
                        break
                    }
                    prevActualScrollPx = actualScrollPx

                    val remaining = (totalHeightPx - currentY).coerceAtMost(
                        (actualScrollPx + viewHeight) - currentY,
                    )
                    if (remaining <= 0) break

                    val offsetInFrame = (currentY - actualScrollPx).coerceIn(0, viewHeight)
                    val copyHeight = remaining.coerceAtMost(viewHeight - offsetInFrame)
                    if (copyHeight <= 0) break

                    val frame = captureViewport(webView, window, width, viewHeight)
                    val cropped = if (offsetInFrame == 0 && copyHeight == viewHeight) {
                        frame
                    } else {
                        Bitmap.createBitmap(frame, 0, offsetInFrame, width, copyHeight).also {
                            frame.recycle()
                        }
                    }
                    slices.add(currentY to cropped)
                    capturedHeight = currentY + copyHeight
                    currentY = capturedHeight
                    sliceIndex++
                }
            } finally {
                config?.isCapturingScreenshot = false
                runCatching {
                    webView.evaluateJavascript(JS_RESTORE_FIXED, null)
                    webView.scrollTo(savedScrollX, savedScrollY)
                }
            }

            if (slices.isEmpty() || capturedHeight <= 0) {
                slices.forEach { it.second.recycle() }
                onComplete(null)
                return@launch
            }

            val finalBitmap = runCatching {
                val stitched = Bitmap.createBitmap(width, capturedHeight, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(stitched)
                for ((yPos, bmp) in slices) {
                    canvas.drawBitmap(bmp, 0f, yPos.toFloat(), null)
                    bmp.recycle()
                }
                stitched
            }.getOrElse {
                slices.forEach { it.second.recycle() }
                null
            }

            if (finalBitmap == null) {
                onComplete(null)
                return@launch
            }

            val savedName = withContext(Dispatchers.IO) {
                saveBitmapToPictures(context, finalBitmap, pageTitle)
            }
            finalBitmap.recycle()
            onComplete(savedName)
        }
    }

    private fun saveBitmapToPictures(
        context: Context,
        bitmap: Bitmap,
        pageTitle: String,
    ): String? {
        val safeTitle = pageTitle
            .replace(Regex("[^a-zA-Z0-9._ ]"), "_")
            .trim()
            .take(32)
            .ifBlank { "page" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "Lightning_${safeTitle}_$stamp.png"

        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/LightningBrowser",
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val uri = resolver.insert(
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
            values,
        ) ?: return null

        return runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw IllegalStateException("PNG compression failed")
                }
            } ?: throw IllegalStateException("Cannot open output stream")

            val doneValues = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(uri, doneValues, null, null)
            fileName
        }.getOrElse {
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }
}
